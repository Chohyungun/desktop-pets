package io.github.chohyungun.desktoppets

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Point
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.WindowInsets
import android.view.WindowManager
import android.provider.Settings as SystemSettings

/** 동물 창을 띄우고 관리한다. 알림에서 숨기거나 끌 수 있다. */
class PetService : Service(), SharedPreferences.OnSharedPreferenceChangeListener {
    private lateinit var settings: Settings
    private lateinit var wm: WindowManager
    private lateinit var menu: PetMenu
    private lateinit var font: Typeface
    private val pets = LinkedHashMap<Pet, PetWindow>()
    private val main = Handler(Looper.getMainLooper())
    private var hidden = false
    private var screenOn = true

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            screenOn = when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> false
                Intent.ACTION_USER_PRESENT -> true
                else -> !getSystemService(KeyguardManager::class.java).isKeyguardLocked
            }
            applyVisibility()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        settings = Settings(this)
        wm = getSystemService(WindowManager::class.java)
        font = Typeface.createFromAsset(assets, "Jua-Regular.ttf")
        menu = PetMenu(ContextThemeWrapper(this, R.style.Theme_Pets), wm, font)
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.channel), NotificationManager.IMPORTANCE_LOW))
        registerReceiver(screen, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        })
        settings.prefs.registerOnSharedPreferenceChangeListener(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        showNotification()
        when (intent?.action) {
            STOP -> { stopSelf(); return START_NOT_STICKY }
            TOGGLE -> { hidden = !hidden; applyVisibility(); showNotification() }
            else -> { hidden = false; sync(); applyVisibility(); showNotification() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        settings.prefs.unregisterOnSharedPreferenceChangeListener(this)
        unregisterReceiver(screen)
        main.removeCallbacksAndMessages(null)
        menu.close()
        pets.values.forEach { it.close() }
        pets.clear()
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences?, key: String?) = sync()

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        menu.close()
        // 회전 직후에는 화면 크기가 아직 바뀌지 않은 기기가 있어 한 번 더 맞춘다
        sync()
        main.postDelayed({ sync() }, 500)
    }

    /** 설정에 맞춰 창을 늘리거나 줄인다 */
    private fun sync() {
        if (!SystemSettings.canDrawOverlays(this) || !settings.anyOn()) { stopSelf(); return }
        running = true
        val area = walkingArea()
        val size = settings.size / 100f
        for (pet in Pet.entries) {
            val on = settings.isOn(pet)
            val window = pets[pet]
            if (on && window == null) {
                pets[pet] = PetWindow(this, pet, wm, font, ::openMenu, ::restart).also {
                    it.open(area, size)
                    if (hidden || !screenOn) it.setVisible(false)
                }
            } else if (!on && window != null) {
                window.close()
                pets.remove(pet)
            } else window?.update(area, size)
        }
    }

    private fun restart(window: PetWindow) {
        window.close()
        pets.remove(window.pet)
        main.postDelayed({ if (running) sync() }, 1000)
    }

    private fun applyVisibility() {
        if (hidden || !screenOn) menu.close()
        pets.values.forEach { it.setVisible(!hidden && screenOn) }
    }

    /** 내비게이션 바와 카메라 구멍을 뺀 화면 영역 */
    @SuppressLint("InternalInsetResource", "DiscouragedApi")
    @Suppress("DEPRECATION")
    private fun walkingArea(): Rect {
        val dp = resources.displayMetrics.density
        val area: Rect
        if (Build.VERSION.SDK_INT >= 30) {
            val metrics = wm.maximumWindowMetrics
            val inset = metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars() or WindowInsets.Type.displayCutout())
            area = Rect(metrics.bounds)
            area.left += inset.left
            area.top += inset.top
            area.right -= inset.right
            area.bottom -= inset.bottom
        } else {
            val real = Point()
            val used = Point()
            wm.defaultDisplay.getRealSize(real)
            wm.defaultDisplay.getSize(used)
            area = Rect(0, 0, real.x, real.y)
            if (used.x < real.x) area.right = used.x
            val bar = resources.getIdentifier("navigation_bar_height", "dimen", "android")
            if (used.y < real.y && bar != 0) area.bottom -= resources.getDimensionPixelSize(bar)
        }
        area.bottom -= (settings.height * dp).toInt()
        return area
    }

    private fun openMenu(window: PetWindow) = window.isNapping { napping ->
        val item = { text: String, run: () -> Unit -> listOf(PetMenu.Item(text, run = run)) }
        val rows = mutableListOf<List<PetMenu.Item>>()
        if (window.pet.isCat) {
            rows += item("털실 던지기") { window.call("ball") }
            rows += item("그르릉") { window.call("purr") }
            rows += item("기지개") { window.call("yawn") }
            rows += item("스크래칭") { window.call("shake") }
        } else {
            rows += item("공 던지기") { window.call("ball") }
            rows += item("씰룩씰룩") { window.call("shake") }
        }
        rows += item(if (napping) "깨우기" else "재우기") { window.call("nap") }
        rows += listOf(
            PetMenu.Item("작게", keepOpen = true) { settings.size -= 10 },
            PetMenu.Item("크게", keepOpen = true) { settings.size += 10 },
        )
        rows += item("들여보내기") { settings.setOn(window.pet, false) }
        rows += item("설정") {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        rows += item("끄기") { stopSelf() }
        menu.open(rows, window.bounds, walkingArea())
    }

    private fun showNotification() {
        fun service(action: String, code: Int) = PendingIntent.getService(
            this, code, Intent(this, PetService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE,
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val icon = Icon.createWithResource(this, R.drawable.ic_paw)
        val notice = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_paw)
            .setColor(getColor(R.color.accent))
            .setContentTitle(getString(if (hidden) R.string.notice_hidden else R.string.notice))
            .setContentIntent(open)
            .setOngoing(true)
            .setShowWhen(false)
            .addAction(Notification.Action.Builder(icon, getString(if (hidden) R.string.show else R.string.hide), service(TOGGLE, 1)).build())
            .addAction(Notification.Action.Builder(icon, getString(R.string.quit), service(STOP, 2)).build())
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, notice)
    }

    companion object {
        private const val CHANNEL = "walk"
        const val STOP = "stop"
        const val TOGGLE = "toggle"

        @Volatile var running = false
            private set
    }
}
