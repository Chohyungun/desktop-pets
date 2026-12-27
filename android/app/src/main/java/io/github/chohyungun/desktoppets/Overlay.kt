package io.github.chohyungun.desktoppets

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import kotlin.math.ceil

/** 다른 앱 위에 뜨는 창의 공통 설정. 좌표는 화면 왼쪽 위가 기준이고 단위는 픽셀이다. */
fun overlayParams(w: Int, h: Int, touchable: Boolean) = WindowManager.LayoutParams(
    w, h,
    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
        WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
        (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
    PixelFormat.TRANSLUCENT,
).apply {
    @SuppressLint("RtlHardcoded")
    gravity = Gravity.TOP or Gravity.LEFT
    if (Build.VERSION.SDK_INT >= 30) {
        fitInsetsTypes = 0
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    } else if (Build.VERSION.SDK_INT >= 28) {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }
}

/** 말풍선 */
@SuppressLint("ViewConstructor")
class BubbleView(context: Context, private val dp: Float, font: Typeface) : View(context) {
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = font
        textSize = 11.5f * dp
        color = 0xFF4A3424.toInt()
        textAlign = Paint.Align.CENTER
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFDF6.toInt()
        setShadowLayer(2.5f * dp, 0f, 1f * dp, 0x44000000)
    }
    private val path = Path()
    var message = ""
        private set
    var boxWidth = 0
        private set
    val boxHeight = ceil(33 * dp).toInt()

    fun say(s: String) {
        message = s
        boxWidth = ceil(text.measureText(s) + 24 * dp).toInt()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val c = width / 2f
        val r = RectF(4 * dp, 3 * dp, width - 4 * dp, 25 * dp)
        path.reset()
        path.addRoundRect(r, 11 * dp, 11 * dp, Path.Direction.CW)
        path.moveTo(c - 4 * dp, r.bottom - dp)
        path.lineTo(c, r.bottom + 5 * dp)
        path.lineTo(c + 4 * dp, r.bottom - dp)
        path.close()
        canvas.drawPath(path, fill)
        canvas.drawText(message, c, r.centerY() - (text.ascent() + text.descent()) / 2, text)
    }
}

/** 코기의 공, 고양이의 털실 */
@SuppressLint("ViewConstructor")
class BallView(context: Context, private val yarn: Boolean) : View(context) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(if (yarn) "#E2696B" else "#D9E650") }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor(if (yarn) "#F3A09C" else "#FFFFFF")
    }
    private val clip = Path()

    override fun onDraw(canvas: Canvas) {
        val r = width / 2f
        clip.reset()
        clip.addCircle(r, r, r, Path.Direction.CW)
        canvas.drawCircle(r, r, r, fill)
        canvas.clipPath(clip)
        line.strokeWidth = r * if (yarn) .13f else .16f
        if (yarn) {
            for (k in floatArrayOf(-.75f, -.35f, .05f, .45f, .85f)) canvas.drawCircle(r + k * r, r * .7f, r * 1.05f, line)
        } else {
            canvas.drawCircle(-r * .1f, r, r * .95f, line)
            canvas.drawCircle(r * 2.1f, r, r * .95f, line)
        }
    }
}
