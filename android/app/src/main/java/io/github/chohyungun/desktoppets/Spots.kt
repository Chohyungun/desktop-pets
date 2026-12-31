package io.github.chohyungun.desktoppets

import android.graphics.Rect

/**
 * 동물이 내려앉을 수 있는 버튼의 자리. 버튼판에만 있는 서비스가 켜져 있을 때 채워진다.
 * 기본판에는 서비스가 없어서 늘 비어 있다.
 */
object Spots {
    @Volatile var reader: (() -> List<Rect>)? = null
    @Volatile var turnOff: (() -> Unit)? = null

    val isOn get() = reader != null
    fun read(): List<Rect> = runCatching { reader?.invoke() }.getOrNull().orEmpty()
}
