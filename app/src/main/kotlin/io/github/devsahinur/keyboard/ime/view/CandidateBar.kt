package io.github.devsahinur.keyboard.ime.view

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import io.github.devsahinur.keyboard.R
import io.github.devsahinur.keyboard.ime.theme.KeyboardTheme
import kotlin.math.abs
import kotlin.math.max

/** One suggestion. [primary] is what space would commit; it is drawn bold. */
data class Candidate(val text: String, val primary: Boolean = false, val tag: Any? = null)

/**
 * The strip above the keys. With suggestions it lists them (scrolls sideways when they
 * do not fit); without, it shows the toolbar buttons. In private fields it says so.
 */
@SuppressLint("ViewConstructor")
class CandidateBar(context: Context) : View(context) {

    interface Listener {
        fun onCandidate(c: Candidate)
        fun onCandidateLongPress(c: Candidate) {}
        fun onToolbar(item: String)
    }

    var listener: Listener? = null

    var theme: KeyboardTheme = KeyboardTheme.presets.first()
        set(v) { field = v; invalidate() }

    var toolbar: List<String> = emptyList()
        set(v) { field = v; invalidate() }

    /** Shown at the start of the strip, e.g. a lock in password fields. */
    var privateMode = false
        set(v) { field = v; invalidate() }

    var privateLabel = ""

    /** When set, the bar shows a title and a back arrow instead (an open panel). */
    var panelTitle: String? = null
        set(v) { field = v; invalidate() }

    var animations = true
    private val animOn get() = animations && android.animation.ValueAnimator.areAnimatorsEnabled()

    // What the strip shows (toolbar, suggestions, ...) and since when, to fade between them.
    private var shownState = -1
    private var stateAt = 0L
    private var pressAt = 0L

    private var candidates: List<Candidate> = emptyList()
    private var cells: List<RectF> = emptyList()
    private var scrollX = 0f
    private var contentWidth = 0f

    private val dp = resources.displayMetrics.density
    private val sp = resources.displayMetrics.scaledDensity
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pressPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val icons = HashMap<Int, Drawable>()

    private var pressed = -1
    private var downX = 0f
    private var lastX = 0f
    private var dragging = false
    private var longPressed = false
    private val longPress = Runnable {
        if (pressed >= 0 && !dragging && candidates.isNotEmpty()) {
            longPressed = true
            candidates.getOrNull(pressed)?.let { listener?.onCandidateLongPress(it) }
        }
    }

    fun setCandidates(list: List<Candidate>) {
        candidates = list
        scrollX = 0f
        layoutCells()
        invalidate()
    }

    val hasCandidates get() = candidates.isNotEmpty()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Slimmer in landscape, where height is scarce.
        val m = resources.displayMetrics
        val h = if (m.widthPixels > m.heightPixels) 32 * dp else 44 * dp
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), h.toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = layoutCells()

    private fun layoutCells() {
        if (width == 0) return
        textPaint.textSize = 17 * sp
        val minW = width / 3f
        var x = 0f
        val out = ArrayList<RectF>()
        // Three or fewer share the width evenly (best in the middle is the caller's job).
        if (candidates.size <= 3 && candidates.sumOf { (textPaint.measureText(it.text) + 24 * dp).toDouble() } <= width) {
            val w = width / max(1, candidates.size).toFloat()
            candidates.forEachIndexed { i, _ -> out += RectF(i * w, 0f, (i + 1) * w, height.toFloat()) }
            x = width.toFloat()
        } else {
            for (c in candidates) {
                val w = max(minW * 0.6f, textPaint.measureText(c.text) + 28 * dp)
                out += RectF(x, 0f, x + w, height.toFloat())
                x += w
            }
        }
        cells = out
        contentWidth = x
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(theme.bg)
        val title = panelTitle
        val state = when {
            title != null -> 0
            candidates.isNotEmpty() -> 1
            privateMode -> 2
            else -> 3
        }
        val now = android.os.SystemClock.uptimeMillis()
        if (state != shownState) {
            // The first draw just shows; later changes fade and rise into place.
            stateAt = if (shownState == -1 || !animOn) 0L else now
            shownState = state
        }
        val t = if (stateAt == 0L) 1f else ((now - stateAt) / FADE_MS.toFloat()).coerceIn(0f, 1f)
        val e = 1 - (1 - t) * (1 - t)
        canvas.save()
        if (t < 1f) {
            canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), (255 * e).toInt())
            canvas.translate(0f, (1 - e) * 8 * dp)
        }
        when (state) {
            0 -> drawPanelHeader(canvas, title!!)
            1 -> drawCandidates(canvas)
            2 -> drawPrivate(canvas)
            else -> drawToolbar(canvas)
        }
        if (t < 1f) canvas.restore()
        canvas.restore()
        val pressing = pressed >= 0 && animOn && now - pressAt < PRESS_MS
        if (t < 1f || pressing) postInvalidateOnAnimation()
    }

    /** Pressed highlight grows from 70% to full size. */
    private fun pressScale(): Float {
        if (!animOn) return 1f
        val t = ((android.os.SystemClock.uptimeMillis() - pressAt) / PRESS_MS.toFloat()).coerceIn(0f, 1f)
        return 0.7f + 0.3f * (1 - (1 - t) * (1 - t))
    }

    private fun drawCandidates(canvas: Canvas) {
        canvas.save()
        canvas.translate(-scrollX, 0f)
        linePaint.color = theme.divider
        cells.forEachIndexed { i, r ->
            val c = candidates[i]
            if (c.primary) {
                // The word space would type sits on a soft pill.
                pressPaint.color = androidx.core.graphics.ColorUtils.blendARGB(theme.bg, theme.keyText, 0.07f)
                val ph = r.height() - 12 * dp
                canvas.drawRoundRect(r.left + 4 * dp, r.top + 6 * dp, r.right - 4 * dp, r.bottom - 6 * dp, ph / 2, ph / 2, pressPaint)
            }
            if (i == pressed && !dragging) {
                pressPaint.color = theme.keyPressed
                val s = pressScale()
                val hw = (r.width() - 8 * dp) / 2 * s
                val hh = (r.height() - 12 * dp) / 2 * s
                canvas.drawRoundRect(r.centerX() - hw, r.centerY() - hh, r.centerX() + hw, r.centerY() + hh, hh, hh, pressPaint)
            }
            textPaint.color = theme.suggestText
            textPaint.typeface = if (c.primary) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            textPaint.textSize = 17 * sp
            val maxW = r.width() - 12 * dp
            val w = textPaint.measureText(c.text)
            if (w > maxW) textPaint.textSize *= maxW / w
            val fm = textPaint.fontMetrics
            canvas.drawText(c.text, r.centerX(), r.centerY() - (fm.ascent + fm.descent) / 2, textPaint)
            if (i < cells.size - 1 && !c.primary && !candidates[i + 1].primary) canvas.drawRect(r.right - dp / 2, r.top + 12 * dp, r.right + dp / 2, r.bottom - 12 * dp, linePaint)
        }
        canvas.restore()
        textPaint.typeface = Typeface.DEFAULT
    }

    private fun toolbarIcon(item: String): Int = when (item) {
        "layouts" -> R.drawable.ic_layouts
        "clipboard" -> R.drawable.ic_clipboard
        "emoji" -> R.drawable.ic_emoji
        "theme" -> R.drawable.ic_palette
        "numpad" -> R.drawable.ic_numpad
        "cursor" -> R.drawable.ic_cursor
        "settings" -> R.drawable.ic_settings
        "hide" -> R.drawable.ic_keyboard_hide
        "voice" -> R.drawable.ic_mic
        else -> R.drawable.ic_settings
    }

    private fun toolbarCell(i: Int): RectF {
        val w = width / max(1, toolbar.size).toFloat()
        return RectF(i * w, 0f, (i + 1) * w, height.toFloat())
    }

    private fun drawToolbar(canvas: Canvas) {
        toolbar.forEachIndexed { i, item ->
            val r = toolbarCell(i)
            if (i == pressed) {
                pressPaint.color = theme.keyPressed
                val s = 38 * dp * pressScale()
                canvas.drawRoundRect(r.centerX() - s / 2, r.centerY() - s / 2, r.centerX() + s / 2, r.centerY() + s / 2, s / 2, s / 2, pressPaint)
            }
            drawIcon(canvas, toolbarIcon(item), r.centerX(), r.centerY(), theme.keyFnText)
        }
    }

    private fun drawPrivate(canvas: Canvas) {
        drawIcon(canvas, R.drawable.ic_lock, 22 * dp, height / 2f, theme.hintText, 18 * dp)
        textPaint.color = theme.hintText
        textPaint.textSize = 13 * sp
        textPaint.textAlign = Paint.Align.LEFT
        val fm = textPaint.fontMetrics
        canvas.drawText(privateLabel, 38 * dp, height / 2f - (fm.ascent + fm.descent) / 2, textPaint)
        textPaint.textAlign = Paint.Align.CENTER
    }

    private fun drawPanelHeader(canvas: Canvas, title: String) {
        drawIcon(canvas, R.drawable.ic_arrow_back, 24 * dp, height / 2f, theme.keyFnText)
        textPaint.color = theme.suggestText
        textPaint.textSize = 15 * sp
        textPaint.textAlign = Paint.Align.LEFT
        val fm = textPaint.fontMetrics
        canvas.drawText(title, 52 * dp, height / 2f - (fm.ascent + fm.descent) / 2, textPaint)
        textPaint.textAlign = Paint.Align.CENTER
    }

    private fun drawIcon(canvas: Canvas, res: Int, cx: Float, cy: Float, color: Int, size: Float = 22 * dp) {
        val d = icons.getOrPut(res) { ContextCompat.getDrawable(context, res)!!.mutate() }
        d.setBounds((cx - size / 2).toInt(), (cy - size / 2).toInt(), (cx + size / 2).toInt(), (cy + size / 2).toInt())
        d.setTint(color)
        d.draw(canvas)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; lastX = e.x; dragging = false; longPressed = false
                pressed = indexAt(e.x)
                pressAt = android.os.SystemClock.uptimeMillis()
                if (panelTitle == null) postDelayed(longPress, 500)
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                if (candidates.isNotEmpty() && contentWidth > width && (dragging || abs(e.x - downX) > 8 * dp)) {
                    dragging = true
                    removeCallbacks(longPress)
                    scrollX = (scrollX - (e.x - lastX)).coerceIn(0f, contentWidth - width)
                    invalidate()
                }
                lastX = e.x
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPress)
                val i = indexAt(e.x)
                if (!dragging && !longPressed && i >= 0 && i == pressed) tap(i)
                pressed = -1
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> { removeCallbacks(longPress); pressed = -1; invalidate() }
        }
        return true
    }

    private companion object {
        const val FADE_MS = 180L
        const val PRESS_MS = 140L
    }

    private fun indexAt(x: Float): Int = when {
        panelTitle != null -> if (x < 56 * dp) 0 else -1
        candidates.isNotEmpty() -> cells.indexOfFirst { x + scrollX >= it.left && x + scrollX < it.right }
        privateMode -> -1
        else -> (x / (width / max(1, toolbar.size).toFloat())).toInt().coerceIn(0, toolbar.size - 1)
    }

    private fun tap(i: Int) {
        when {
            panelTitle != null -> listener?.onToolbar("back")
            candidates.isNotEmpty() -> candidates.getOrNull(i)?.let { listener?.onCandidate(it) }
            else -> toolbar.getOrNull(i)?.let { listener?.onToolbar(it) }
        }
    }
}
