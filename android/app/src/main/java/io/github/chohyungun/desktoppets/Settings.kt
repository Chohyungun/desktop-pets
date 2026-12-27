package io.github.chohyungun.desktoppets

import android.content.Context
import android.content.SharedPreferences

enum class Pet(val key: String, val page: String, val coat: Int, val isCat: Boolean, val label: Int) {
    CORGI("corgi", "corgi.html", 0, false, R.string.corgi),
    BLACK("black", "corgi.html", 1, false, R.string.black),
    CAT("cat", "cat.html", 0, true, R.string.cat),
}

class Settings(context: Context) {
    val prefs: SharedPreferences = context.getSharedPreferences("pets", Context.MODE_PRIVATE)

    fun isOn(pet: Pet) = prefs.getBoolean(pet.key, pet == Pet.CORGI)
    fun setOn(pet: Pet, on: Boolean) = prefs.edit().putBoolean(pet.key, on).apply()
    fun anyOn() = Pet.entries.any { isOn(it) }

    /** 컴퓨터 버전 크기를 100으로 본 비율 */
    var size: Int
        get() = prefs.getInt("size", 50)
        set(value) = prefs.edit().putInt("size", value.coerceIn(MIN_SIZE, MAX_SIZE)).apply()

    /** 화면 아래에서 띄우는 높이(dp) */
    var height: Int
        get() = prefs.getInt("height", 0)
        set(value) = prefs.edit().putInt("height", value.coerceIn(0, 160)).apply()

    companion object {
        const val MIN_SIZE = 30
        const val MAX_SIZE = 100
    }
}
