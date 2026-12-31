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
    override fun onServiceConnected() {
        if (Build.VERSION.SDK_INT >= 33) setCacheEnabled(false)
        Spots.turnOff = { disableSelf() }
        Spots.reader = ::read
    }

    override fun onUnbind(intent: Intent?): Boolean {
        Spots.reader = null
        Spots.turnOff = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    private fun read(): List<Rect> {
        val root = windows
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .sortedByDescending { it.layer }
            .firstNotNullOfOrNull { it.root } ?: return emptyList()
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
