package io.github.devsahinur.keyboard.ime.panel

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import io.github.devsahinur.keyboard.R
import io.github.devsahinur.keyboard.ime.theme.KeyboardTheme
import io.github.devsahinur.keyboard.settings.Prefs

/** Emoji grid with categories and a recent list. The column count follows the width. */
@SuppressLint("ViewConstructor")
class EmojiPanel(
    context: Context,
    private val prefs: Prefs,
    theme: KeyboardTheme,
    private val onEmoji: (String) -> Unit,
    private val onDelete: () -> Unit,
    private val onAbc: () -> Unit,
) : LinearLayout(context) {

    private val kit = PanelKit(context, theme)
    private var category = if (prefs.recentEmoji.isEmpty()) 0 else RECENT
    private var items: List<String> = emptyList()
    private val tabs = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val empty = kit.text(context.getString(R.string.emoji_recent_empty), 14f, theme.hintText).apply { gravity = Gravity.CENTER; visibility = GONE }

    private val adapter = object : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val v = (convertView as? TextView) ?: TextView(context).apply {
                gravity = Gravity.CENTER
                textSize = 26f
                layoutParams = AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, kit.px(48f))
                background = kit.keyBackground(theme.bg, 8f)
            }
            v.text = items[position]
            return v
        }
    }

    private val grid = GridView(context).apply {
        columnWidth = kit.px(46f)
        numColumns = GridView.AUTO_FIT
        stretchMode = GridView.STRETCH_COLUMN_WIDTH
        isVerticalScrollBarEnabled = false
        selector = GradientDrawable()
        adapter = this@EmojiPanel.adapter
        setOnItemClickListener { _, _, pos, _ ->
            val e = items[pos]
            onEmoji(e)
            prefs.recentEmoji = listOf(e) + prefs.recentEmoji
        }
    }

    init {
        orientation = VERTICAL
        setBackgroundColor(theme.bg)
        val content = android.widget.FrameLayout(context).apply {
            addView(grid)
            addView(empty)
        }
        addView(content, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        val bottom = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(theme.bg)
        }
        bottom.addView(kit.text(if (prefs.currentLayout.startsWith("bn")) "কখগ" else "ABC", 14f, theme.keyFnText).apply {
            gravity = Gravity.CENTER
            background = kit.keyBackground(theme.keyFn)
            setPadding(kit.px(12f), 0, kit.px(12f), 0)
            contentDescription = context.getString(R.string.cd_back_to_keys)
            setOnClickListener { onAbc() }
        }, LayoutParams(LayoutParams.WRAP_CONTENT, kit.px(40f)).apply { marginStart = kit.px(6f) })
        bottom.addView(HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            addView(tabs)
        }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        bottom.addView(kit.icon(R.drawable.ic_backspace, context.getString(R.string.cd_delete)) { onDelete() }.apply {
            background = kit.keyBackground(theme.keyFn)
        }, LayoutParams(kit.px(56f), kit.px(40f)).apply { marginEnd = kit.px(6f) })
        addView(bottom, LayoutParams(LayoutParams.MATCH_PARENT, kit.px(48f)))

        buildTabs()
        select(category)
    }

    private fun buildTabs() {
        tabs.removeAllViews()
        val labels = listOf("🕘") + EmojiData.categories.map { it.icon + if (it.icon.codePointAt(0) < 0x1F000) "\uFE0F" else "" }
        labels.forEachIndexed { i, label ->
            val index = i - 1 // -1 is recent
            tabs.addView(TextView(context).apply {
                text = label
                textSize = 20f
                gravity = Gravity.CENTER
                tag = index
                contentDescription = if (index == RECENT) context.getString(R.string.emoji_recent) else null
                setOnClickListener { select(index) }
            }, LayoutParams(kit.px(44f), kit.px(40f)))
        }
    }

    private fun select(index: Int) {
        category = index
        items = if (index == RECENT) prefs.recentEmoji else EmojiData.emoji(index)
        adapter.notifyDataSetChanged()
        grid.setSelection(0)
        empty.visibility = if (items.isEmpty()) VISIBLE else GONE
        for (i in 0 until tabs.childCount) {
            val t = tabs.getChildAt(i)
            t.background = if (t.tag == index) GradientDrawable().apply { cornerRadius = 10 * kit.dp; setColor(kit.theme.keyFn) } else null
        }
    }

    companion object { private const val RECENT = -1 }
}
