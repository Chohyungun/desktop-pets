package io.github.chohyungun.desktoppets

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.graphics.Typeface
import android.hardware.input.InputManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * 동물 한 마리. 움직임은 창 안의 웹 페이지가 계산하고, 이 클래스는 페이지가 알려 주는 위치로 창을 옮긴다.
 * 창을 동물 크기만큼만 띄우기 때문에 나머지 화면은 평소처럼 누를 수 있다.
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
class PetWindow(
    private val context: Context,
    val pet: Pet,
    private val wm: WindowManager,
    private val font: Typeface,
    private val onMenu: (PetWindow) -> Unit,
    private val onCrash: (PetWindow) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private val dp = context.resources.displayMetrics.density
    private val web = WebView(context)
    private val params = overlayParams(1, 1, true)
    private val bubble = BubbleView(context, dp, font)
    private val bubbleParams = overlayParams(1, 1, false)
    private val ball = BallView(context, pet.isCat)
    private val ballParams = overlayParams(1, 1, false)
    private val passAlpha =
        if (Build.VERSION.SDK_INT >= 31) context.getSystemService(InputManager::class.java).maximumObscuringOpacityForTouch else 1f
    private var area = Rect()
    private var size = .5f
    private var loaded = false
    private var closed = false
    private var visible = true

    /** 화면에서 동물이 차지하는 자리(픽셀) */
    val bounds get() = Rect(params.x, params.y, params.x + params.width, params.y + params.height)

    private class Frame(val x: Double, val y: Double, val say: String, val sayX: Double, val sayY: Double, val ballX: Double, val ballY: Double, val ballTurn: Double)

    @Volatile private var frame: Frame? = null
    private val waiting = AtomicBoolean()
    private val place = Runnable {
        waiting.set(false)
        frame?.let(::move)
    }

    private inner class Bridge {
        @JavascriptInterface
        fun frame(x: Double, y: Double, say: String, sayX: Double, sayY: Double, ballX: Double, ballY: Double, ballTurn: Double) {
            if (!x.isFinite() || !y.isFinite() || !sayX.isFinite() || !sayY.isFinite() || !ballX.isFinite() || !ballY.isFinite()) return
            frame = Frame(x, y, say, sayX, sayY, ballX, ballY, ballTurn)
            // 이미 줄을 서 있으면 다시 세우지 않는다. 느린 기기에서 차례가 계속 밀려 창이 멈추는 것을 막는다.
            if (waiting.compareAndSet(false, true)) main.post(place)
        }

        /** 헤엄쳐 다니는 동안에는 밑에 있는 앱을 그대로 누를 수 있게 한다 */
        @JavascriptInterface
        fun pass(on: Boolean) {
            main.post { setPassing(on) }
        }

        /** 내려앉을 수 있는 버튼들의 [가운데 x, 위쪽 y, 폭] */
        @JavascriptInterface
        fun spots(): String = Spots.read().joinToString(",", "[", "]") { "[${it.exactCenterX() / dp},${it.top / dp},${it.width() / dp}]" }
    }

    init {
        params.title = "pet-${pet.key}"
        web.setBackgroundColor(0)
        web.isVerticalScrollBarEnabled = false
        web.isHorizontalScrollBarEnabled = false
        web.overScrollMode = View.OVER_SCROLL_NEVER
        web.settings.javaScriptEnabled = true
        web.settings.textZoom = 100
        web.addJavascriptInterface(Bridge(), "android")
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                loaded = true
                applyArea()
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                onCrash(this@PetWindow)
                return true
            }
        }
        web.setOnTouchListener(Touch())
    }

    fun open(area: Rect, size: Float) {
        this.area = area
        this.size = size
        measure()
        // 화면 밖에 두면 시스템이 창을 그리지 않아 시작하지 못하는 기기가 있다. 첫 그림이 나올 때까지는 투명하다.
        params.x = area.centerX() - params.width / 2
        params.y = area.bottom - params.height
        wm.addView(web, params)
        bubbleParams.alpha = passAlpha
        ballParams.alpha = passAlpha
        bubble.visibility = View.GONE
        ball.visibility = View.GONE
        wm.addView(bubble, bubbleParams)
        wm.addView(ball, ballParams)
        web.loadUrl("file:///android_asset/${pet.page}#pet${pet.coat}")
    }

    fun update(area: Rect, size: Float) {
        if (area == this.area && size == this.size) return
        this.area = area
        this.size = size
        measure()
        wm.updateViewLayout(web, params)
        applyArea()
    }

    /** 화면이 돌아가면 새 바닥으로 떨어진다. quarters는 90도씩 돌아간 횟수다. */
    fun turn(quarters: Int, area: Rect) {
        this.area = area
        if (loaded) run("corgi.turn($quarters,${screenList()})")
    }

    // 그림 원본 기준으로 폭 580, 높이 500이면 모든 자세가 들어간다
    private fun measure() {
        val s = .34f * size * dp
        params.width = ceil(580 * s).toInt()
        params.height = ceil(500 * s + 5 * dp).toInt()
        ballParams.width = (34 * s).roundToInt()
        ballParams.height = ballParams.width
    }

    private fun applyArea() {
        if (!loaded) return
        run("corgi.size($size)")
        run("corgi.setup(0,${screenList()})")
    }

    private fun screenList() = "[{x:${area.left / dp},y:${area.top / dp},w:${area.width() / dp},h:${area.height() / dp}}]"

    private fun run(js: String, then: ((String) -> Unit)? = null) {
        if (!closed) web.evaluateJavascript(js, then)
    }

    private fun move(f: Frame) {
        if (closed || !visible) return
        val x = (f.x * dp - params.width / 2f).roundToInt()
        val y = ((f.y + 5) * dp - params.height).roundToInt()
        if (x != params.x || y != params.y) {
            params.x = x
            params.y = y
            wm.updateViewLayout(web, params)
        }
        moveBubble(f)
        moveBall(f)
    }

    // 안드로이드 12부터는 불투명한 창이 덮은 자리의 터치가 막혀서, 허용되는 만큼 살짝 비치게 한다
    private fun setPassing(on: Boolean) {
        if (closed) return
        val flag = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        params.flags = if (on) params.flags or flag else params.flags and flag.inv()
        params.alpha = if (on) passAlpha else 1f
        wm.updateViewLayout(web, params)
    }

    private fun moveBubble(f: Frame) {
        if (f.say.isEmpty()) {
            if (bubble.visibility != View.GONE) bubble.visibility = View.GONE
            return
        }
        val old = Rect(bubbleParams.x, bubbleParams.y, bubbleParams.width, bubbleParams.height)
        if (bubble.message != f.say) bubble.say(f.say)
        bubbleParams.width = bubble.boxWidth
        bubbleParams.height = bubble.boxHeight
        bubbleParams.x = (f.sayX * dp - bubble.boxWidth / 2f).roundToInt()
            .coerceIn(area.left, maxOf(area.left, area.right - bubble.boxWidth))
        bubbleParams.y = (f.sayY * dp - bubble.boxHeight).roundToInt().coerceAtLeast(area.top)
        if (old != Rect(bubbleParams.x, bubbleParams.y, bubbleParams.width, bubbleParams.height)) wm.updateViewLayout(bubble, bubbleParams)
        bubble.visibility = View.VISIBLE
    }

    private fun moveBall(f: Frame) {
        if (f.ballX < 0) {
            if (ball.visibility != View.GONE) ball.visibility = View.GONE
            return
        }
        ballParams.x = (f.ballX * dp - ballParams.width / 2f).roundToInt()
        ballParams.y = (f.ballY * dp - ballParams.height / 2f).roundToInt()
        ball.rotation = Math.toDegrees(f.ballTurn).toFloat()
        wm.updateViewLayout(ball, ballParams)
        ball.visibility = View.VISIBLE
    }

    /** 숨기거나 화면이 꺼지면 페이지도 멈춘다 */
    fun setVisible(on: Boolean) {
        if (on == visible) return
        visible = on
        web.visibility = if (on) View.VISIBLE else View.GONE
        if (on) web.onResume() else {
            web.onPause()
            bubble.visibility = View.GONE
            ball.visibility = View.GONE
        }
    }

    fun call(name: String) = run("corgi.$name()")
    /** 낮잠 중인지, 헤엄치는 중인지 */
    fun ask(then: (napping: Boolean, swimming: Boolean) -> Unit) =
        run("corgi.napping()+','+corgi.swimming()") { val (a, b) = it.trim('"').split(','); then(a == "true", b == "true") }

    fun close() {
        if (closed) return
        closed = true
        main.removeCallbacks(place)
        for (v in listOf(web, bubble, ball)) runCatching { wm.removeViewImmediate(v) }
        web.destroy()
    }

    /** 누르면 쓰다듬기, 끌면 옮기기, 길게 누르면 메뉴 */
    private inner class Touch : View.OnTouchListener {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var dragging = false
        private var menuShown = false
        private val longPress = Runnable {
            menuShown = true
            web.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            send("menu", downX, downY)
            onMenu(this@PetWindow)
        }

        private fun send(kind: String, x: Float, y: Float) = run("corgi.ptr('$kind',${x / dp},${y / dp})")

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            // 손가락에 가려지지 않게 조금 위로 든다
            val y = e.rawY - 46 * dp
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    downY = e.rawY
                    dragging = false
                    menuShown = false
                    send("down", e.rawX, e.rawY)
                    main.postDelayed(longPress, ViewConfiguration.getLongPressTimeout().toLong())
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!dragging && hypot(e.rawX - downX, e.rawY - downY) > slop) {
                        dragging = true
                        main.removeCallbacks(longPress)
                    }
                    if (dragging) send("move", e.rawX, y)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    main.removeCallbacks(longPress)
                    // 기기가 느려 타이머가 늦어도 길게 누른 것으로 본다
                    val held = e.eventTime - e.downTime >= ViewConfiguration.getLongPressTimeout()
                    if (held && !dragging && !menuShown && e.actionMasked == MotionEvent.ACTION_UP) longPress.run()
                    else send(if (e.actionMasked == MotionEvent.ACTION_UP) "up" else "cancel", e.rawX, y)
                }
            }
            return true
        }
    }
}
