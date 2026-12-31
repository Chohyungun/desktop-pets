package io.github.chohyungun.desktoppets

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/** 화면에 보이는 버튼의 위치만 읽는다. 글자나 입력 내용은 읽지 않고, 대신 누르지도 않는다. */
class SpotService : AccessibilityService() {
    private val reader = ::read

    override fun onServiceConnected() {
        if (Build.VERSION.SDK_INT >= 33) setCacheEnabled(false)
        Spots.turnOff = { disableSelf() }
        Spots.reader = reader
    }

    override fun onUnbind(intent: Intent?): Boolean {
        // 다시 연결된 뒤에 이전 연결이 늦게 끊기기도 한다
        if (Spots.reader === reader) {
            Spots.reader = null
            Spots.turnOff = null
        }
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    private fun read(): List<Rect> {
        // 동물 창도 목록에 들어 있어서, 지금 쓰고 있는 앱의 창만 고른다
        val root = windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused }?.root ?: return emptyList()
        val dp = resources.displayMetrics.density
        val found = mutableListOf<Rect>()
        val queue = ArrayDeque(listOf(root))
        var seen = 0
        while (queue.isNotEmpty() && seen++ < MAX_NODES) {
            val node: AccessibilityNodeInfo = queue.removeFirst()
            if (Build.VERSION.SDK_INT < 33 && !node.refresh()) continue
            if (!node.isVisibleToUser) continue
            val box = Rect().also(node::getBoundsInScreen)
            if (node.isClickable && box.width() in (34 * dp).toInt()..(210 * dp).toInt() && box.height() in (24 * dp).toInt()..(150 * dp).toInt()) {
                found += box
                continue
            }
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::addLast)
        }
        return found
    }

    private companion object {
        const val MAX_NODES = 400
    }
}
