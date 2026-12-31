package io.github.chohyungun.desktoppets

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import android.provider.Settings as SystemSettings

/** 동물과 크기를 고르는 화면 */
@Suppress("UseSwitchCompatOrMaterialCode")
class MainActivity : Activity(), SharedPreferences.OnSharedPreferenceChangeListener {
    private lateinit var settings: Settings
    private lateinit var switches: Map<Pet, Switch>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = Settings(this)
        setContentView(R.layout.main)
        findViewById<TextView>(R.id.title).typeface = Typeface.createFromAsset(assets, "Jua-Regular.ttf")

        switches = mapOf(Pet.CORGI to findViewById(R.id.corgi), Pet.BLACK to findViewById(R.id.black), Pet.CAT to findViewById(R.id.cat))
        for ((pet, view) in switches) {
            view.isChecked = settings.isOn(pet)
            view.setOnCheckedChangeListener { _, on -> if (settings.isOn(pet) != on) settings.setOn(pet, on) }
        }
        findViewById<SeekBar>(R.id.size).onChange { settings.size = it + Settings.MIN_SIZE }
        findViewById<SeekBar>(R.id.height).onChange { settings.height = it }

        findViewById<Button>(R.id.allow).setOnClickListener {
            startActivity(Intent(SystemSettings.ACTION_MANAGE_OVERLAY_PERMISSION, packageUri()))
        }
        findViewById<Button>(R.id.restricted).setOnClickListener {
            startActivity(Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri()))
        }
        findViewById<Button>(R.id.toggle).setOnClickListener { toggle() }
        findViewById<View>(R.id.spots_card).visibility = if (resources.getBoolean(R.bool.has_spots)) View.VISIBLE else View.GONE
        findViewById<Switch>(R.id.spots).setOnClickListener {
            if (Spots.isOn) Spots.turnOff?.invoke()
            else {
                Toast.makeText(this, R.string.spots_guide, Toast.LENGTH_LONG).show()
                startActivity(Intent(SystemSettings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            it.postDelayed(::refresh, 300)
        }
    }

    private fun packageUri() = Uri.fromParts("package", packageName, null)

    private fun SeekBar.onChange(save: (Int) -> Unit) = setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) { if (fromUser) save(value) }
        override fun onStartTrackingTouch(bar: SeekBar) = Unit
        override fun onStopTrackingTouch(bar: SeekBar) = Unit
    })

    override fun onResume() {
        super.onResume()
        settings.prefs.registerOnSharedPreferenceChangeListener(this)
        refresh()
    }

    override fun onPause() {
        settings.prefs.unregisterOnSharedPreferenceChangeListener(this)
        super.onPause()
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences?, key: String?) = refresh()

    private fun toggle() {
        val service = Intent(this, PetService::class.java)
        if (PetService.running) stopService(service)
        else if (!settings.anyOn()) Toast.makeText(this, R.string.pick_one, Toast.LENGTH_SHORT).show()
        else {
            startForegroundService(service)
            // 알림을 거절해도 동물은 나온다. 알림에서 숨기고 끄는 기능만 쓸 수 없다.
            if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
        window.decorView.postDelayed(::refresh, 200)
    }

    private fun refresh() {
        val allowed = SystemSettings.canDrawOverlays(this)
        findViewById<View>(R.id.permission).visibility = if (allowed) View.GONE else View.VISIBLE
        val restricted = if (Build.VERSION.SDK_INT >= 35) View.VISIBLE else View.GONE
        findViewById<View>(R.id.restricted_text).visibility = restricted
        findViewById<View>(R.id.restricted).visibility = restricted
        findViewById<Button>(R.id.toggle).apply {
            visibility = if (allowed) View.VISIBLE else View.GONE
            setText(if (PetService.running) R.string.stop else R.string.start)
        }
        for ((pet, view) in switches) view.isChecked = settings.isOn(pet)
        findViewById<Switch>(R.id.spots).isChecked = Spots.isOn
        findViewById<TextView>(R.id.size_label).text = getString(R.string.size, settings.size)
        findViewById<SeekBar>(R.id.size).progress = settings.size - Settings.MIN_SIZE
        findViewById<SeekBar>(R.id.height).progress = settings.height
    }
}
