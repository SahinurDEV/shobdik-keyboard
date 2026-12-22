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

    private val dp = resources.displayMetrics.density

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    // Press preview
    private var previewRect: RectF? = null
    private var previewText = ""

    // Long-press popup
    private var popupRect: RectF? = null
    private var popupItems: List<String> = emptyList()
    private var popupCols = 1
    private var popupCellW = 0f
    private var popupCellH = 0f
    var popupSelected = -1
        private set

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
        val w = max(keyRect.width() * 1.25f, 44 * dp)
        val h = keyRect.height() * 1.3f
        var left = keyRect.centerX() - w / 2
        left = left.coerceIn(2 * dp, width - w - 2 * dp)
        val top = keyRect.top - h - 6 * dp
        previewRect = RectF(left, top, left + w, top + h)
        previewText = text
        invalidate()
    }

    fun hidePreview() {
        if (previewRect != null) { previewRect = null; invalidate() }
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
        if (idx != popupSelected) { popupSelected = idx; invalidate() }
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
        val radius = 10 * dp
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
        shadowPaint.color = 0x33000000
        previewRect?.let { r ->
            canvas.drawRoundRect(r.left, r.top + 2 * dp, r.right, r.bottom + 2 * dp, radius, radius, shadowPaint)
            bgPaint.color = theme.popup
            canvas.drawRoundRect(r, radius, radius, bgPaint)
            textPaint.color = theme.keyText
            textPaint.textSize = fitSize(previewText, 30 * dp, r.width() - 8 * dp)
            drawCentered(canvas, previewText, r.centerX(), r.centerY())
        }
        popupRect?.let { r ->
            canvas.drawRoundRect(r.left, r.top + 2 * dp, r.right, r.bottom + 2 * dp, radius, radius, shadowPaint)
            bgPaint.color = theme.popup
            canvas.drawRoundRect(r, radius, radius, bgPaint)
            val rows = ceil(popupItems.size / popupCols.toDouble()).toInt()
            popupItems.forEachIndexed { i, s ->
                val rowFromBottom = i / popupCols
                val col = i % popupCols
                val top = r.top + (rows - 1 - rowFromBottom) * popupCellH
                val cell = RectF(r.left + col * popupCellW, top, r.left + (col + 1) * popupCellW, top + popupCellH)
                if (i == popupSelected) {
                    bgPaint.color = theme.keyAccent
                    canvas.drawRoundRect(cell.left + 2 * dp, cell.top + 2 * dp, cell.right - 2 * dp, cell.bottom - 2 * dp, 8 * dp, 8 * dp, bgPaint)
                    textPaint.color = theme.keyAccentText
                } else textPaint.color = theme.keyText
                textPaint.textSize = fitSize(s, 22 * dp, popupCellW - 6 * dp)
                drawCentered(canvas, s, cell.centerX(), cell.centerY())
            }
        }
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
