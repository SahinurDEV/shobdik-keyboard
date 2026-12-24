package io.github.devsahinur.keyboard.ime.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import io.github.devsahinur.keyboard.ime.theme.KeyboardTheme
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Sits on top of the whole keyboard (suggestion bar included) and draws what must spill
 * above a key: the press preview and the long-press choices. It never takes touches.
 */
class OverlayView(context: Context) : View(context) {

    var theme: KeyboardTheme = KeyboardTheme.presets.first()
        set(v) { field = v; invalidate() }

    var animations = true
    private val animOn get() = animations && android.animation.ValueAnimator.areAnimatorsEnabled()

    private val dp = resources.displayMetrics.density

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    // Press preview
    private var previewRect: RectF? = null
    private var previewText = ""
    private var previewAt = 0L
    // The last preview, fading out after the finger lifts.
    private var ghostRect: RectF? = null
    private var ghostText = ""
    private var ghostAt = 0L

    // Long-press popup
    private var popupRect: RectF? = null
    private var popupItems: List<String> = emptyList()
    private var popupCols = 1
    private var popupCellW = 0f
    private var popupCellH = 0f
    var popupSelected = -1
        private set
    private var popupAt = 0L
    // Where the highlight is drawn now; it glides towards the selected cell.
    private val highlight = RectF()
    private var highlightAt = 0L

    val isPopupShowing get() = popupRect != null

    // Layout switch bubble above the space bar
    private var switchRect: RectF? = null
    private var switchFrom = ""
    private var switchTo = ""
    private var switchFraction = 0f

    init {
        isClickable = false
        isFocusable = false
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean = false

    // Take no height of its own: the parent sizes it to the keyboard after measuring.
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY) MeasureSpec.getSize(heightMeasureSpec) else 0
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), h)
    }

    /** [keyRect] is in this view's coordinates. */
    fun showPreview(keyRect: RectF, text: String) {
        // A word (a shortcut's name) gets a wider bubble instead of tiny text.
        val textW = if (text.length > 2) { textPaint.textSize = WORD_SP * dp; textPaint.measureText(text) + 28 * dp } else 0f
        val w = minOf(max(max(keyRect.width() * 1.25f, 44 * dp), textW), width - 4 * dp)
        val h = keyRect.height() * 1.3f
        var left = keyRect.centerX() - w / 2
        left = left.coerceIn(2 * dp, width - w - 2 * dp)
        val top = keyRect.top - h - 6 * dp
        previewRect = RectF(left, top, left + w, top + h)
        previewText = text
        previewAt = now()
        invalidate()
    }

    fun hidePreview() {
        val r = previewRect ?: return
        if (animOn) { ghostRect = r; ghostText = previewText; ghostAt = now() }
        previewRect = null
        invalidate()
    }

    private fun now() = android.os.SystemClock.uptimeMillis()

    /** 0 to 1 over [ms] since [start], eased out. */
    private fun progress(start: Long, ms: Long): Float {
        if (!animOn) return 1f
        val t = ((now() - start) / ms.toFloat()).coerceIn(0f, 1f)
        return 1 - (1 - t) * (1 - t)
    }

    /** A little overshoot, for things that pop up. */
    private fun pop(start: Long, ms: Long): Float {
        if (!animOn) return 1f
        val t = ((now() - start) / ms.toFloat()).coerceIn(0f, 1f) - 1
        return 1 + 2.2f * t * t * t + 1.2f * t * t
    }

    fun showPopup(keyRect: RectF, items: List<String>, fingerX: Float) {
        hidePreview()
        popupItems = items
        val n = items.size
        popupCols = if (n > 6) ceil(n / 2.0).toInt() else n
        val rows = ceil(n / popupCols.toDouble()).toInt()
        popupCellW = max(keyRect.width(), 36 * dp)
        popupCellH = keyRect.height() * 1.05f
        val w = popupCellW * popupCols
        val h = popupCellH * rows
        // Start the choices at the key, opening towards the middle of the screen.
        var left = if (keyRect.centerX() > width / 2f) keyRect.right - w else keyRect.left
        left = left.coerceIn(2 * dp, max(2 * dp, width - w - 2 * dp))
        val top = max(0f, keyRect.top - h - 4 * dp)
        popupRect = RectF(left, top, left + w, top + h)
        popupAt = now()
        popupSelected = -1
        updatePopup(fingerX, keyRect.top)
    }

    /** Moves the highlighted choice under the finger. */
    fun updatePopup(x: Float, y: Float) {
        val r = popupRect ?: return
        val rows = ceil(popupItems.size / popupCols.toDouble()).toInt()
        val col = ((x - r.left) / popupCellW).toInt().coerceIn(0, popupCols - 1)
        // The bottom row (closest to the finger) holds the first choices.
        val rowFromTop = if (rows == 1) 0 else ((y - r.top) / popupCellH).toInt().coerceIn(0, rows - 1)
        val rowFromBottom = rows - 1 - rowFromTop
        val idx = min(rowFromBottom * popupCols + col, popupItems.size - 1)
        if (idx != popupSelected) {
            val first = popupSelected < 0
            popupSelected = idx
            val c = cellRect(idx)
            if (first || !animOn) highlight.set(c)
            highlightAt = now()
            invalidate()
        }
    }

    private fun cellRect(i: Int): RectF {
        val r = popupRect ?: return RectF()
        val rows = ceil(popupItems.size / popupCols.toDouble()).toInt()
        val top = r.top + (rows - 1 - i / popupCols) * popupCellH
        val left = r.left + (i % popupCols) * popupCellW
        return RectF(left, top, left + popupCellW, top + popupCellH)
    }

    fun selectedPopupItem(): String? = popupItems.getOrNull(popupSelected)

    fun hidePopup() {
        if (popupRect != null) { popupRect = null; popupSelected = -1; invalidate() }
    }

    /**
     * Shows which layout a space-bar swipe goes to: [from] slides out and [to] slides in
     * as [fraction] goes from 0 to ±1. When it reaches ±1 only [to] is left.
     */
    fun showSwitch(spaceRect: RectF, from: String, to: String, fraction: Float) {
        val w = spaceRect.width() * 0.9f
        val h = spaceRect.height() * 1.05f
        val top = (spaceRect.top - h - 10 * dp).coerceAtLeast(0f)
        switchRect = RectF(spaceRect.centerX() - w / 2, top, spaceRect.centerX() + w / 2, top + h)
        switchFrom = from
        switchTo = to
        switchFraction = fraction
        invalidate()
    }

    fun hideSwitch() {
        if (switchRect != null) { switchRect = null; invalidate() }
    }

    override fun onDraw(canvas: Canvas) {
        val radius = 12 * dp
        switchRect?.let { r ->
            val f = abs(switchFraction).coerceIn(0f, 1f)
            val pop = 0.92f + 0.08f * min(1f, f * 3)
            canvas.save()
            canvas.scale(pop, pop, r.centerX(), r.bottom)
            shadowPaint.color = 0x33000000
            canvas.drawRoundRect(r.left, r.top + 3 * dp, r.right, r.bottom + 3 * dp, r.height() / 2, r.height() / 2, shadowPaint)
            bgPaint.color = theme.popup
            canvas.drawRoundRect(r, r.height() / 2, r.height() / 2, bgPaint)
            canvas.clipRect(r.left + r.height() / 3, r.top, r.right - r.height() / 3, r.bottom)
            val shift = switchFraction * r.width()
            textPaint.isFakeBoldText = true
            textPaint.color = theme.keyText
            textPaint.alpha = ((1 - f) * 255).toInt()
            textPaint.textSize = fitSize(switchFrom, 20 * dp, r.width() * 0.8f)
            drawCentered(canvas, switchFrom, r.centerX() + shift, r.centerY())
            textPaint.color = theme.keyText
            textPaint.alpha = (f * 255).toInt().coerceAtLeast(40)
            textPaint.textSize = fitSize(switchTo, 20 * dp, r.width() * 0.8f)
            drawCentered(canvas, switchTo, r.centerX() + shift - (if (switchFraction > 0) r.width() else -r.width()), r.centerY())
            textPaint.alpha = 255
            textPaint.isFakeBoldText = false
            canvas.restore()
        }
        var animating = false
        ghostRect?.let { r ->
            val t = progress(ghostAt, GHOST_MS)
            if (t >= 1f) { ghostRect = null; return@let }
            animating = true
            canvas.save()
            val s = 1 - 0.12f * t
            canvas.scale(s, s, r.centerX(), r.bottom)
            drawPreview(canvas, r, ghostText, ((1 - t) * 255).toInt(), radius)
            canvas.restore()
        }
        previewRect?.let { r ->
            val p = pop(previewAt, POP_MS)
            if (now() - previewAt < POP_MS) animating = animOn
            canvas.save()
            // Grows out of the key, from its bottom edge.
            val s = 0.6f + 0.4f * p
            canvas.scale(s, s, r.centerX(), r.bottom + r.height() * 0.3f)
            drawPreview(canvas, r, previewText, (255 * progress(previewAt, POP_MS / 2)).toInt(), radius)
            canvas.restore()
        }
        popupRect?.let { r ->
            val p = pop(popupAt, POPUP_MS)
            val a = progress(popupAt, POPUP_MS / 2)
            if (now() - popupAt < POPUP_MS) animating = animOn
            canvas.save()
            val s = 0.85f + 0.15f * p
            canvas.scale(s, s, r.centerX(), r.bottom)
            canvas.saveLayerAlpha(r.left - 4 * dp, r.top - 4 * dp, r.right + 4 * dp, r.bottom + 6 * dp, (255 * a).toInt())
            shadowPaint.color = 0x33000000
            canvas.drawRoundRect(r.left, r.top + 2 * dp, r.right, r.bottom + 2 * dp, radius, radius, shadowPaint)
            bgPaint.color = theme.popup
            canvas.drawRoundRect(r, radius, radius, bgPaint)
            if (popupSelected >= 0) {
                // The highlight glides to the cell under the finger.
                val target = cellRect(popupSelected)
                val k = if (animOn) progress(highlightAt, GLIDE_MS) else 1f
                highlight.set(
                    highlight.left + (target.left - highlight.left) * k, highlight.top + (target.top - highlight.top) * k,
                    highlight.right + (target.right - highlight.right) * k, highlight.bottom + (target.bottom - highlight.bottom) * k,
                )
                if (k < 1f) animating = true
                bgPaint.color = theme.keyAccent
                canvas.drawRoundRect(highlight.left + 2 * dp, highlight.top + 2 * dp, highlight.right - 2 * dp, highlight.bottom - 2 * dp, 8 * dp, 8 * dp, bgPaint)
            }
            popupItems.forEachIndexed { i, s ->
                val cell = cellRect(i)
                textPaint.color = if (i == popupSelected) theme.keyAccentText else theme.keyText
                textPaint.textSize = fitSize(s, 22 * dp, popupCellW - 6 * dp)
                drawCentered(canvas, s, cell.centerX(), cell.centerY())
            }
            canvas.restore()
            canvas.restore()
        }
        if (animating) postInvalidateOnAnimation()
    }

    private fun drawPreview(canvas: Canvas, r: RectF, text: String, alpha: Int, radius: Float) {
        shadowPaint.color = 0x33000000
        shadowPaint.alpha = 0x33 * alpha / 255
        canvas.drawRoundRect(r.left, r.top + 2 * dp, r.right, r.bottom + 2 * dp, radius, radius, shadowPaint)
        bgPaint.color = theme.popup
        bgPaint.alpha = alpha
        canvas.drawRoundRect(r, radius, radius, bgPaint)
        textPaint.color = theme.keyText
        textPaint.alpha = alpha
        textPaint.textSize = fitSize(text, (if (text.length > 2) WORD_SP else 30f) * dp, r.width() - 8 * dp)
        drawCentered(canvas, text, r.centerX(), r.centerY())
        bgPaint.alpha = 255
        textPaint.alpha = 255
    }

    private companion object {
        const val POP_MS = 110L
        const val GHOST_MS = 120L
        const val POPUP_MS = 160L
        const val GLIDE_MS = 90L
        const val WORD_SP = 20f
    }

    private fun fitSize(s: String, max: Float, width: Float): Float {
        textPaint.textSize = max
        val w = textPaint.measureText(s)
        return if (w > width) max * width / w else max
    }

    private fun drawCentered(canvas: Canvas, s: String, cx: Float, cy: Float) {
        val fm = textPaint.fontMetrics
        canvas.drawText(bareMark(s), cx, cy - (fm.ascent + fm.descent) / 2, textPaint)
    }
}
