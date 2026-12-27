package io.github.chohyungun.desktoppets

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/** 동물을 길게 눌렀을 때 옆에 뜨는 메뉴 */
@SuppressLint("ClickableViewAccessibility")
class PetMenu(private val context: Context, private val wm: WindowManager, private val font: Typeface) {
    private val dp = context.resources.displayMetrics.density
    private var view: View? = null

    /** keepOpen이 참이면 누른 뒤에도 메뉴를 닫지 않는다 */
    class Item(val text: String, val keepOpen: Boolean = false, val run: () -> Unit)

    private fun cell(item: Item) = TextView(context).apply {
        text = item.text
        typeface = font
        setTextColor(context.getColor(R.color.ink))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        gravity = Gravity.CENTER_VERTICAL
        minHeight = (44 * dp).toInt()
        setPadding((18 * dp).toInt(), 0, (18 * dp).toInt(), 0)
        val out = TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackground, out, true)
        setBackgroundResource(out.resourceId)
        setOnClickListener {
            if (!item.keepOpen) close()
            item.run()
        }
    }

    /** 한 줄에 여러 항목을 넣을 수 있다 */
    fun open(rows: List<List<Item>>, near: Rect, area: Rect) {
        close()
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(context.getColor(R.color.paper))
                cornerRadius = 14 * dp
                setStroke(dp.toInt().coerceAtLeast(1), context.getColor(R.color.line))
            }
            clipToOutline = true
            setPadding(0, (6 * dp).toInt(), 0, (6 * dp).toInt())
        }
        for (row in rows) {
            val line = LinearLayout(context)
            for (item in row) line.addView(cell(item), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            box.addView(line, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val w = (176 * dp).toInt()
        box.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        val h = box.measuredHeight
        val p = overlayParams(w, h, true)
        p.title = "pet-menu"
        p.flags = p.flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        p.x = (near.centerX() - w / 2).coerceIn(area.left + (8 * dp).toInt(), area.right - w - (8 * dp).toInt())
        p.y = (if (near.top - h > area.top) near.top - h else near.bottom).coerceIn(area.top, maxOf(area.top, area.bottom - h))
        box.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_OUTSIDE) close()
            false
        }
        wm.addView(box, p)
        view = box
    }

    fun close() {
        view?.let { runCatching { wm.removeViewImmediate(it) } }
        view = null
    }
}
