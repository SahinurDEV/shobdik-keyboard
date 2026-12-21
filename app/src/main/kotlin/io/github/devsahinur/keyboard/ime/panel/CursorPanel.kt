package io.github.devsahinur.keyboard.ime.panel

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.view.KeyEvent
import android.widget.LinearLayout
import android.widget.TextView
import io.github.devsahinur.keyboard.R
import io.github.devsahinur.keyboard.ime.theme.KeyboardTheme

/** Arrow keys and editing actions for precise cursor work. */
@SuppressLint("ViewConstructor")
class CursorPanel(
    context: Context,
    theme: KeyboardTheme,
    private val onKey: (keyCode: Int, select: Boolean) -> Unit,
    private val onMenu: (Int) -> Unit,
) : LinearLayout(context) {

    private val kit = PanelKit(context, theme)
    private var selecting = false
    private lateinit var selectKey: TextView

    init {
        orientation = VERTICAL
        setBackgroundColor(theme.bg)
        val p = kit.px(4f)
        setPadding(p, p, p, p)
        addRow(
            key("⇤") { onKey(KeyEvent.KEYCODE_MOVE_HOME, selecting) },
            key("↑") { onKey(KeyEvent.KEYCODE_DPAD_UP, selecting) },
            key("⇥") { onKey(KeyEvent.KEYCODE_MOVE_END, selecting) },
            key(context.getString(R.string.cur_select_all), fn = true) { onMenu(android.R.id.selectAll) },
        )
        addRow(
            key("←") { onKey(KeyEvent.KEYCODE_DPAD_LEFT, selecting) },
            key(context.getString(R.string.cur_select), fn = true) { toggleSelect() }.also { selectKey = it },
            key("→") { onKey(KeyEvent.KEYCODE_DPAD_RIGHT, selecting) },
            key(context.getString(R.string.cur_copy), fn = true) { onMenu(android.R.id.copy) },
        )
        addRow(
            key(context.getString(R.string.cur_cut), fn = true) { onMenu(android.R.id.cut) },
            key("↓") { onKey(KeyEvent.KEYCODE_DPAD_DOWN, selecting) },
            key("⌫", fn = true) { onKey(KeyEvent.KEYCODE_DEL, false) },
            key(context.getString(R.string.cur_paste), fn = true) { onMenu(android.R.id.paste) },
        )
    }

    private fun toggleSelect() {
        selecting = !selecting
        selectKey.background = kit.keyBackground(if (selecting) kit.theme.keyAccent else kit.theme.keyFn)
        selectKey.setTextColor(if (selecting) kit.theme.keyAccentText else kit.theme.keyFnText)
    }

    private fun addRow(vararg keys: TextView) {
        val row = LinearLayout(context).apply { orientation = HORIZONTAL }
        keys.forEach { k ->
            row.addView(k, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { val m = kit.px(3f); setMargins(m, m, m, m) })
        }
        addView(row, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
    }

    private fun key(label: String, fn: Boolean = false, action: () -> Unit) = kit.text(label, if (label.length <= 2) 22f else 14f, if (fn) kit.theme.keyFnText else kit.theme.keyText).apply {
        gravity = Gravity.CENTER
        maxLines = 2
        background = kit.keyBackground(if (fn) kit.theme.keyFn else kit.theme.key)
        // Arrow keys repeat while held.
        if (label.length <= 2 && !fn) setOnTouchListener(Repeater(action)) else setOnClickListener { action() }
    }

    private class Repeater(val action: () -> Unit) : android.view.View.OnTouchListener {
        private val handler = android.os.Handler(android.os.Looper.getMainLooper())
        private val tick = object : Runnable { override fun run() { action(); handler.postDelayed(this, 60) } }
        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(v: android.view.View, e: android.view.MotionEvent): Boolean {
            when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> { v.isPressed = true; action(); handler.postDelayed(tick, 400) }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> { v.isPressed = false; handler.removeCallbacks(tick) }
            }
            return true
        }
    }
}
