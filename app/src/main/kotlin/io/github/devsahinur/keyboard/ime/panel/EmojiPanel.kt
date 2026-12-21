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
    private val empty = kit.text(context.getString(R.string.emoji_recent_empty), 14f, theme.hintText).apply { gravity = Gravity.CENTER; visibility = GONE }

    private val adapter = object : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val v = (convertView as? TextView) ?: TextView(context).apply {
                gravity = Gravity.CENTER
                textSize = 27f
                layoutParams = AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, kit.px(46f))
                background = kit.keyBackground(theme.bg, 8f)
            }
            v.text = items[position]
            return v
        }
    }

    private val grid = GridView(context).apply {
        columnWidth = kit.px(40f)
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

    /** Category strip along the top, in the place of the suggestion bar. */
    private val tabsBar = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

    init {
        orientation = VERTICAL
        setBackgroundColor(theme.bg)
        addView(tabsBar, LayoutParams(LayoutParams.MATCH_PARENT, kit.px(44f)))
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
        bottom.addView(kit.text(if (prefs.currentLayout.startsWith("bn")) "অআক" else "ABC", 16f, theme.keyFnText).apply {
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(kit.px(14f), 0, kit.px(14f), 0)
            background = kit.keyBackground(theme.bg)
            contentDescription = context.getString(R.string.cd_back_to_keys)
            setOnClickListener { onAbc() }
        }, LayoutParams(LayoutParams.WRAP_CONTENT, kit.px(44f)).apply { marginStart = kit.px(4f) })
        bottom.addView(View(context), LayoutParams(0, 1, 1f))
        bottom.addView(kit.icon(R.drawable.ic_backspace, context.getString(R.string.cd_delete)) { onDelete() },
            LayoutParams(kit.px(64f), kit.px(44f)).apply { marginEnd = kit.px(4f) })
        addView(bottom, LayoutParams(LayoutParams.MATCH_PARENT, kit.px(48f)))

        buildTabs()
        select(category)
    }

    private val grey = android.graphics.Paint().apply {
        colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) })
    }

    private fun buildTabs() {
        tabsBar.removeAllViews()
        val labels = listOf("🕘") + EmojiData.categories.map { it.icon + if (it.icon.codePointAt(0) < 0x1F000) "\uFE0F" else "" }
        labels.forEachIndexed { i, label ->
            val index = i - 1 // -1 is recent
            tabsBar.addView(TextView(context).apply {
                text = label
                textSize = 19f
                gravity = Gravity.CENTER
                tag = index
                contentDescription = if (index == RECENT) context.getString(R.string.emoji_recent) else null
                setOnClickListener { select(index) }
            }, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        }
    }

    private fun select(index: Int) {
        category = index
        items = if (index == RECENT) prefs.recentEmoji else EmojiData.emoji(index)
        adapter.notifyDataSetChanged()
        grid.setSelection(0)
        empty.visibility = if (items.isEmpty()) VISIBLE else GONE
        for (i in 0 until tabsBar.childCount) {
            val t = tabsBar.getChildAt(i)
            val on = t.tag == index
            // Unselected categories are drawn grey, like icons; the chosen one in colour.
            t.setLayerType(if (on) LAYER_TYPE_NONE else LAYER_TYPE_HARDWARE, if (on) null else grey)
            t.alpha = if (on) 1f else 0.55f
            t.background = if (on) GradientDrawable().apply { cornerRadius = 10 * kit.dp; setColor(kit.theme.keyFn) } else null
        }
    }

    companion object { private const val RECENT = -1 }
}
