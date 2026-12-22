package io.github.devsahinur.keyboard.ime.panel

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.LinearLayout
import android.widget.TextView
import io.github.devsahinur.keyboard.R
import io.github.devsahinur.keyboard.ime.theme.KeyboardTheme
import io.github.devsahinur.keyboard.settings.Prefs
import kotlin.math.abs

/**
 * Emoji panel: category tabs on top (with search), a grid you can swipe sideways to the
 * next or previous category, and ABC and delete at the bottom. Long-press an emoji that
 * has skin tones to pick one.
 */
@SuppressLint("ViewConstructor")
class EmojiPanel(
    context: Context,
    private val prefs: Prefs,
    theme: KeyboardTheme,
    private val onEmoji: (String) -> Unit,
    private val onDelete: () -> Unit,
    private val onAbc: () -> Unit,
    private val onSearch: () -> Unit,
    private val bangla: Boolean,
) : LinearLayout(context) {

    private val kit = PanelKit(context, theme)
    private val groups = EmojiData.groups(context)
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
        setOnItemClickListener { _, _, pos, _ -> pick(items[pos]) }
        setOnItemLongClickListener { _, view, pos, _ ->
            val e = EmojiData.find(items[pos])
            if (e != null && e.variants.isNotEmpty()) { showTones(e, view); true } else false
        }
    }

    /** Skin-tone chooser, drawn over the grid. */
    private val tones = LinearLayout(context).apply {
        orientation = VERTICAL
        visibility = GONE
        elevation = 8 * kit.dp
        background = GradientDrawable().apply { cornerRadius = 14 * kit.dp; setColor(theme.keyFn) }
        setPadding(kit.px(4f), kit.px(4f), kit.px(4f), kit.px(4f))
    }

    /** Grid area that turns a sideways swipe into the next or previous category. */
    private val content = object : FrameLayout(context) {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop * 2
        private var downX = 0f
        private var downY = 0f
        private var swiping = false

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = ev.x; downY = ev.y; swiping = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.x - downX
                    val dy = ev.y - downY
                    if (!swiping && tones.visibility != VISIBLE && abs(dx) > slop && abs(dx) > abs(dy) * 1.5f) swiping = true
                }
            }
            return swiping
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_MOVE -> if (swiping) grid.translationX = (ev.x - downX) * 0.5f
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dx = ev.x - downX
                    grid.translationX = 0f
                    if (swiping && abs(dx) > width / 8f) step(if (dx < 0) 1 else -1)
                    swiping = false
                }
            }
            return true
        }
    }

    /** Category strip along the top, in the place of the suggestion bar. */
    private val tabsBar = LinearLayout(context).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

    private val grey = android.graphics.Paint().apply {
        colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(0f) })
    }

    init {
        orientation = VERTICAL
        setBackgroundColor(theme.bg)
        addView(tabsBar, LayoutParams(LayoutParams.MATCH_PARENT, kit.px(44f)))
        content.addView(grid)
        content.addView(empty)
        content.addView(tones, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        addView(content, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        val bottom = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(theme.bg)
        }
        bottom.addView(kit.text(if (bangla) "অআক" else "ABC", 16f, theme.keyFnText).apply {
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

    private fun pick(e: String) {
        hideTones()
        onEmoji(e)
        prefs.recentEmoji = listOf(e) + prefs.recentEmoji.filter { it != e }
    }

    private fun buildTabs() {
        tabsBar.removeAllViews()
        tabsBar.addView(kit.icon(R.drawable.ic_search, context.getString(R.string.emoji_search)) { onSearch() },
            LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        val labels = listOf("🕘") + groups.map { it.icon }
        labels.forEachIndexed { i, label ->
            val index = i - 1 // -1 is recent
            tabsBar.addView(TextView(context).apply {
                text = label
                textSize = 18f
                gravity = Gravity.CENTER
                tag = index
                contentDescription = if (index == RECENT) context.getString(R.string.emoji_recent) else groups[index].name
                setOnClickListener { select(index) }
            }, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        }
    }

    /** Moves [by] categories, recent included, stopping at either end. */
    private fun step(by: Int) {
        val next = (category + by).coerceIn(RECENT, groups.lastIndex)
        if (next == category) return
        select(next)
        grid.translationX = by * width * 0.25f
        grid.alpha = 0.4f
        grid.animate().translationX(0f).alpha(1f).setDuration(160).start()
    }

    private fun select(index: Int) {
        hideTones()
        category = index
        items = if (index == RECENT) prefs.recentEmoji else groups.getOrNull(index)?.items?.map { it.text }.orEmpty()
        adapter.notifyDataSetChanged()
        grid.setSelection(0)
        empty.visibility = if (items.isEmpty()) VISIBLE else GONE
        for (i in 0 until tabsBar.childCount) {
            val t = tabsBar.getChildAt(i) as? TextView ?: continue
            val on = t.tag == index
            // Unselected categories are drawn grey, like icons; the chosen one in colour.
            t.setLayerType(if (on) LAYER_TYPE_NONE else LAYER_TYPE_HARDWARE, if (on) null else grey)
            t.alpha = if (on) 1f else 0.55f
            t.background = if (on) GradientDrawable().apply { cornerRadius = 10 * kit.dp; setColor(kit.theme.keyFn) } else null
        }
    }

    private fun showTones(e: EmojiData.Emoji, anchor: View) {
        tones.removeAllViews()
        val all = listOf(e.text) + e.variants
        val perRow = if (all.size > 6) 5 else all.size
        all.chunked(perRow).forEach { rowItems ->
            val row = LinearLayout(context).apply { orientation = HORIZONTAL }
            rowItems.forEach { v ->
                row.addView(TextView(context).apply {
                    text = v
                    textSize = 26f
                    gravity = Gravity.CENTER
                    background = kit.keyBackground(kit.theme.keyFn, 10f)
                    setOnClickListener { pick(v) }
                }, LayoutParams(kit.px(46f), kit.px(48f)))
            }
            tones.addView(row)
        }
        tones.visibility = VISIBLE
        tones.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED)
        val w = tones.measuredWidth
        val h = tones.measuredHeight
        val x = (anchor.left + anchor.width / 2 - w / 2).coerceIn(0, (content.width - w).coerceAtLeast(0))
        val below = anchor.top - h < 0
        val y = if (below) anchor.bottom else anchor.top - h
        tones.translationX = x.toFloat()
        tones.translationY = y.toFloat().coerceIn(0f, (content.height - h).coerceAtLeast(0).toFloat())
    }

    private fun hideTones() { tones.visibility = GONE }

    @SuppressLint("ClickableViewAccessibility")
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        // A tap outside the tone chooser closes it.
        if (tones.visibility == VISIBLE && ev.actionMasked == MotionEvent.ACTION_DOWN) {
            val loc = IntArray(2); tones.getLocationOnScreen(loc)
            val inside = ev.rawX >= loc[0] && ev.rawX <= loc[0] + tones.width && ev.rawY >= loc[1] && ev.rawY <= loc[1] + tones.height
            if (!inside) { hideTones(); return true }
        }
        return super.onInterceptTouchEvent(ev)
    }

    companion object { private const val RECENT = -1 }
}
