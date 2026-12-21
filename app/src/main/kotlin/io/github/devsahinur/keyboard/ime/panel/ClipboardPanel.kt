package io.github.devsahinur.keyboard.ime.panel

import android.annotation.SuppressLint
import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import io.github.devsahinur.keyboard.R
import io.github.devsahinur.keyboard.ime.clip.ClipboardStore
import io.github.devsahinur.keyboard.ime.theme.KeyboardTheme
import io.github.devsahinur.keyboard.settings.Prefs

/** Clipboard history: tap to paste, pin to keep, remove one or clear the rest. */
@SuppressLint("ViewConstructor")
class ClipboardPanel(
    context: Context,
    private val prefs: Prefs,
    private val store: ClipboardStore,
    theme: KeyboardTheme,
    private val onPaste: (String) -> Unit,
) : FrameLayout(context) {

    private val kit = PanelKit(context, theme)
    private val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    init {
        setBackgroundColor(theme.bg)
        addView(ScrollView(context).apply { addView(list); isFillViewport = true }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        refresh()
    }

    private fun refresh() {
        list.removeAllViews()
        if (!prefs.clipboardHistory) { list.addView(message(R.string.clip_off)); return }
        val items = store.items(prefs.clipboardKeepHours)
        if (items.isEmpty()) { list.addView(message(R.string.clip_empty)); return }
        items.forEach { list.addView(row(it)) }
        if (items.any { !it.pinned }) {
            list.addView(kit.text(context.getString(R.string.clip_clear), 14f, kit.theme.keyAccent).apply {
                gravity = Gravity.CENTER
                minHeight = kit.px(48f)
                setOnClickListener { store.clearUnpinned(); refresh() }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun message(res: Int) = kit.text(context.getString(res), 14f, kit.theme.hintText).apply {
        gravity = Gravity.CENTER
        val p = kit.px(24f)
        setPadding(p, p, p, p)
    }.also { it.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT) }

    private fun row(item: ClipboardStore.Item): View {
        val label = kit.text(item.text.replace('\n', ' '), 15f).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(kit.px(14f), kit.px(10f), kit.px(4f), kit.px(10f))
        }
        val pin = kit.icon(
            if (item.pinned) R.drawable.ic_pin else R.drawable.ic_pin,
            context.getString(if (item.pinned) R.string.cd_unpin else R.string.cd_pin),
            if (item.pinned) kit.theme.keyAccent else kit.theme.hintText,
        ) { store.togglePin(item); refresh() }
        val del = kit.icon(R.drawable.ic_close, context.getString(R.string.delete), kit.theme.hintText) { store.remove(item); refresh() }
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = kit.keyBackground()
            minimumHeight = kit.px(48f)
            addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(pin)
            addView(del)
            setOnClickListener { onPaste(item.text) }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                val m = kit.px(6f); setMargins(m, m, m, 0)
            }
        }
    }
}
