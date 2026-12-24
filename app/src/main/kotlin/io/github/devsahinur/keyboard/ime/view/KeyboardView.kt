package io.github.devsahinur.keyboard.ime.view

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.graphics.ColorUtils
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import io.github.devsahinur.keyboard.R
import io.github.devsahinur.keyboard.ime.layout.Key
import io.github.devsahinur.keyboard.ime.layout.KeyDef
import io.github.devsahinur.keyboard.ime.layout.KeyType
import io.github.devsahinur.keyboard.ime.layout.Keyboard
import io.github.devsahinur.keyboard.ime.layout.KeyboardBuilder
import io.github.devsahinur.keyboard.ime.layout.KeyboardMode
import io.github.devsahinur.keyboard.ime.theme.KeyboardTheme
import kotlin.math.abs

enum class ShiftState { OFF, ON, LOCKED }

/** What the enter key shows, picked from the field's IME action. */
enum class EnterStyle { ENTER, SEARCH, SEND, GO, NEXT, DONE }

/** Draws the keys and turns touches into key events. All layout data comes from [Keyboard]. */
@SuppressLint("ViewConstructor")
class KeyboardView(context: Context, private val overlay: OverlayView) : View(context) {

    interface Listener {
        fun onKeyDown(key: KeyDef)
        fun onText(text: String)
        fun onAction(type: KeyType)
        fun onDeleteWord()
        fun onSpaceSwipe(direction: Int)
        fun onCursorMove(steps: Int)
        fun onGlobeLongPress()
        fun onShortcut(action: Shortcut)
    }

    var listener: Listener? = null

    var keyboard: Keyboard? = null
        set(v) {
            field = v; cancelAll(); requestLayout()
            // New letters (another layout, the number page, ...) fade and grow into place.
            labelsAt = if (animOn) SystemClock.uptimeMillis() else 0L
            invalidate()
        }

    var theme: KeyboardTheme = KeyboardTheme.presets.first()
        set(v) { field = v; overlay.theme = v; invalidate() }

    var shift = ShiftState.OFF
        set(v) { if (field != v) { field = v; invalidate() } }

    var enterStyle = EnterStyle.ENTER
        set(v) { field = v; invalidate() }

    /** Text on the space bar, e.g. "English" or "অভ্র". */
    var spaceLabel = ""
        set(v) { field = v; invalidate() }

    /** Space labels of the layouts a swipe left or right would switch to. */
    var spacePrev = ""
    var spaceNext = ""

    /** How far the space label has been dragged while switching layouts, in pixels. */
    private var spaceShift = 0f
    private var spaceAnim: android.animation.ValueAnimator? = null

    /** Draw ‹ › around the space label when swiping can switch layouts. */
    var spaceArrows = false
        set(v) { field = v; invalidate() }

    // ---- sizing, set by the service from settings ----
    var heightScale = 1f
    var gapScale = 1f
    var keyRadiusDp = 8f
    var longPressMs = 350L
    var keyPreview = true
    var spaceSwipe = true
    var spaceCursor = true
    var deleteSwipe = true

    /** Sliding from ?123 onto a letter runs that letter's Ctrl shortcut (see [Shortcut]). */
    var symbolShortcuts = true
    var animations = true
        set(v) { field = v; overlay.animations = v }

    /** Animations are also off when the phone's "remove animations" setting is on. */
    private val animOn get() = animations && android.animation.ValueAnimator.areAnimatorsEnabled()

    /** A finger on a key, kept after it lifts until the key has eased back. */
    private class Press(val key: Key, val x: Float, val y: Float, val down: Long) {
        var up = 0L
        var peak = 0f
    }
    private val presses = ArrayList<Press>()
    private var labelsAt = 0L

    private val dp = resources.displayMetrics.density
    private val sp = resources.displayMetrics.scaledDensity

    // Figma: key/height 46, number row 38, gap-h 5, gap-v 8, row-pad 4.
    // On short screens (landscape, small phones, split screen) the rows shrink so the
    // keys never take more than a fixed share of the screen height.
    private val rowHeight: Float get() {
        val m = resources.displayMetrics
        val landscape = m.widthPixels > m.heightPixels
        // Rows grow with the screen, so a tall phone gets keys of a comfortable size instead of a
        // keyboard that looks squeezed at the bottom: 52dp on an 800dp-tall phone, up to 64dp.
        val base = if (landscape) 52f else (m.heightPixels / dp * 0.064f).coerceIn(52f, 64f)
        val wanted = base * dp * heightScale
        val share = if (landscape) 0.42f else 0.40f
        val rows = keyboard?.rows?.size ?: 4
        val budget = m.heightPixels * share - 2 * padTop - (rows - 1) * gapV
        return minOf(wanted, budget / rows).coerceAtLeast((if (landscape) 26 else 30) * dp)
    }
    /** 1.0 at the design size; text and icons follow the key size. */
    private val sizeScale get() = (rowHeight / (46 * dp)).coerceIn(0.7f, 1.3f)
    private val gapH get() = 5 * dp * gapScale
    private val gapV get() = 8 * dp * gapScale * (if (resources.displayMetrics.widthPixels > resources.displayMetrics.heightPixels) 0.6f else 1f)
    private val padTop get() = 6 * dp
    private val padH get() = 3 * dp

    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.RIGHT; typeface = Typeface.DEFAULT_BOLD }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clip = android.graphics.Path()
    private val triangle = android.graphics.Path()
    private val tmp = RectF()

    private val icons = HashMap<Int, Drawable>()
    private fun icon(res: Int): Drawable = icons.getOrPut(res) { ContextCompat.getDrawable(context, res)!!.mutate() }

    private val handler = Handler(Looper.getMainLooper())

    // ---------------------------------------------------------------- measure / layout

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val rows = keyboard?.rows?.size ?: 4
        val h = padTop + rows * rowHeight + (rows - 1) * gapV + padTop
        setMeasuredDimension(w, h.toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = placeKeys()

    override fun requestLayout() {
        super.requestLayout()
        if (width > 0) placeKeys()
    }

    private fun placeKeys() {
        val kb = keyboard ?: return
        if (width == 0) return
        KeyboardBuilder.place(kb, width.toFloat(), rowHeight, padH, padTop, gapV)
    }

    // ---------------------------------------------------------------- drawing

    /** How far [p] is pressed in, 0 to 1, at [now]. Eases in fast and out slowly. */
    private fun pressAmount(p: Press, now: Long): Float {
        val inF = ((now - p.down) / PRESS_IN_MS.toFloat()).coerceIn(0f, 1f)
        if (p.up == 0L) return inF
        if (p.peak == 0f) p.peak = maxOf(inF, 0.75f)
        val out = ((now - p.up) / PRESS_OUT_MS.toFloat()).coerceIn(0f, 1f)
        return p.peak * (1 - out) * (1 - out)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(theme.bg)
        val kb = keyboard ?: return
        val radius = keyRadiusDp * dp
        val now = SystemClock.uptimeMillis()
        val anim = animOn
        presses.removeAll { it.up != 0L && now - it.up > maxOf(PRESS_OUT_MS, RIPPLE_MS) }
        val pressedKeys = pointers.values.mapNotNull { it.key }.toSet()
        val labelP = if (labelsAt == 0L) 1f else ((now - labelsAt) / LABELS_MS.toFloat()).coerceIn(0f, 1f)
        contentAlpha = 1 - (1 - labelP) * (1 - labelP) * (1 - labelP)
        var animating = labelP < 1f
        for (key in kb.keys) {
            val r = key.rect
            tmp.set(r.left + gapH / 2, r.top, r.right - gapH / 2, r.bottom)
            val type = key.def.type
            val (fill, text) = when {
                type == KeyType.ENTER -> theme.keyAccent to theme.keyAccentText
                type == KeyType.SHIFT && shift == ShiftState.LOCKED -> theme.keyAccent to theme.keyAccentText
                type.isFunction -> theme.keyFn to theme.keyFnText
                else -> theme.key to theme.keyText
            }
            // Soft bottom edge (skipped when it would not show), then the key face.
            if (theme.keyBorder != theme.bg) {
                keyPaint.color = theme.keyBorder
                canvas.drawRoundRect(tmp.left, tmp.top + dp, tmp.right, tmp.bottom + dp, radius, radius, keyPaint)
            }
            val press = if (anim) presses.lastOrNull { it.key == key } else null
            val amount = when {
                press != null -> pressAmount(press, now)
                !anim && key in pressedKeys -> 1f
                else -> 0f
            }
            canvas.save()
            if (press != null) {
                animating = true
                // The pressed key sinks a little, like a real keycap.
                val s = 1 - 0.07f * amount
                canvas.scale(s, s, tmp.centerX(), tmp.centerY())
            }
            keyPaint.color = if (amount > 0f) ColorUtils.blendARGB(fill, theme.keyPressed, amount) else fill
            canvas.drawRoundRect(tmp, radius, radius, keyPaint)
            if (press != null) drawRipple(canvas, press, tmp, radius, now)
            if (contentAlpha < 1f) {
                val g = 0.82f + 0.18f * contentAlpha
                canvas.scale(g, g, tmp.centerX(), tmp.centerY())
            }
            drawKeyContent(canvas, key, tmp, text)
            canvas.restore()
        }
        contentAlpha = 1f
        if (animating) postInvalidateOnAnimation()
    }

    /** A soft circle that spreads from where the finger landed and fades, inside the key. */
    private fun drawRipple(canvas: Canvas, p: Press, r: RectF, radius: Float, now: Long) {
        val t = ((now - p.down) / RIPPLE_MS.toFloat()).coerceIn(0f, 1f)
        val fade = if (p.up == 0L) 1f else 1 - ((now - p.up) / RIPPLE_MS.toFloat()).coerceIn(0f, 1f)
        if (fade <= 0f) return
        val grow = 1 - (1 - t) * (1 - t)
        val reach = kotlin.math.hypot(r.width(), r.height())
        ripplePaint.color = theme.keyText
        ripplePaint.alpha = (34 * fade).toInt()
        canvas.save()
        clip.reset()
        clip.addRoundRect(r, radius, radius, android.graphics.Path.Direction.CW)
        canvas.clipPath(clip)
        canvas.drawCircle(p.x.coerceIn(r.left, r.right), p.y.coerceIn(r.top, r.bottom), reach * (0.25f + 0.75f * grow), ripplePaint)
        canvas.restore()
    }

    /** Multiplies label, hint and icon alpha while new labels fade in. */
    private var contentAlpha = 1f
    private fun Paint.faded() { alpha = (alpha * contentAlpha).toInt() }

    private fun drawKeyContent(canvas: Canvas, key: Key, r: RectF, color: Int) {
        val def = key.def
        val shifted = shift != ShiftState.OFF
        when (def.type) {
            KeyType.SHIFT -> drawIcon(canvas, r, when (shift) {
                ShiftState.OFF -> R.drawable.ic_shift
                ShiftState.ON -> R.drawable.ic_shift_on
                ShiftState.LOCKED -> R.drawable.ic_shift_lock
            }, color)
            KeyType.DELETE -> drawIcon(canvas, r, R.drawable.ic_backspace, color)
            KeyType.GLOBE -> drawIcon(canvas, r, R.drawable.ic_globe, color)
            KeyType.EMOJI -> drawIcon(canvas, r, R.drawable.ic_emoji, color)
            KeyType.ENTER -> drawIcon(canvas, r, when (enterStyle) {
                EnterStyle.ENTER -> R.drawable.ic_enter
                EnterStyle.SEARCH -> R.drawable.ic_search
                EnterStyle.SEND -> R.drawable.ic_send
                EnterStyle.GO, EnterStyle.NEXT -> R.drawable.ic_arrow_forward
                EnterStyle.DONE -> R.drawable.ic_check
            }, color)
            KeyType.SPACE -> {
                val label = if (keyboard?.mode == KeyboardMode.NUMPAD) "␣" else spaceLabel
                labelPaint.color = theme.hintText
                labelPaint.faded()
                labelPaint.typeface = Typeface.DEFAULT
                labelPaint.textSize = 16 * sp * sizeScale.coerceAtMost(1.15f)
                val maxLabel = r.width() - 64 * dp
                if (maxLabel > 0 && labelPaint.measureText(label) > maxLabel) labelPaint.textSize *= maxLabel / labelPaint.measureText(label)
                if (spaceShift != 0f) {
                    // Mid-swipe: this layout's name slides out as the next one slides in.
                    val w = r.width()
                    val f = (abs(spaceShift) / w).coerceIn(0f, 1f)
                    val incoming = if (spaceShift > 0) spaceNext else spacePrev
                    val base = labelPaint.textSize
                    canvas.save()
                    canvas.clipRect(r)
                    labelPaint.alpha = ((1 - f) * 255).toInt()
                    drawText(canvas, label, r.centerX() + spaceShift, r.centerY())
                    labelPaint.textSize = base
                    labelPaint.alpha = (f * 255).toInt().coerceAtLeast(60)
                    drawText(canvas, incoming, r.centerX() + spaceShift - (if (spaceShift > 0) w else -w), r.centerY())
                    labelPaint.alpha = 255
                    labelPaint.faded()
                    canvas.restore()
                } else drawText(canvas, label, r.centerX(), r.centerY())
                if (spaceArrows && spaceShift == 0f && keyboard?.mode == KeyboardMode.ALPHA) {
                    // Small filled triangles either side of the label: ◂ English ▸
                    val half = labelPaint.measureText(label) / 2
                    val h = 9 * dp
                    val w = 6 * dp
                    val gap = 14 * dp
                    val cy = r.centerY()
                    dotPaint.color = theme.hintText
                    dotPaint.faded()
                    val lx = r.centerX() - half - gap
                    triangle.reset(); triangle.moveTo(lx - w, cy); triangle.lineTo(lx, cy - h / 2); triangle.lineTo(lx, cy + h / 2); triangle.close()
                    canvas.drawPath(triangle, dotPaint)
                    val rx = r.centerX() + half + gap
                    triangle.reset(); triangle.moveTo(rx + w, cy); triangle.lineTo(rx, cy - h / 2); triangle.lineTo(rx, cy + h / 2); triangle.close()
                    canvas.drawPath(triangle, dotPaint)
                }
            }
            else -> {
                val label = if (def.type == KeyType.CHAR) def.labelFor(shifted) else def.label ?: def.code
                labelPaint.color = color
                labelPaint.faded()
                val bangla = label.any { it in '\u0980'..'\u09FF' }
                // Latin letters and labels are bold, like printed keycaps; Bangla stays regular so it keeps its shape.
                labelPaint.typeface = if (bangla) Typeface.DEFAULT else Typeface.DEFAULT_BOLD
                labelPaint.textSize = sizeScale * when {
                    def.type != KeyType.CHAR -> 15 * sp
                    label.length > 2 && !bangla -> 15 * sp
                    else -> 22 * sp
                }
                val maxW = r.width() - 6 * dp
                val w = labelPaint.measureText(label)
                if (w > maxW) labelPaint.textSize *= maxW / w
                drawText(canvas, label, r.centerX(), r.centerY())
                def.hint?.let { hint ->
                    hintPaint.color = theme.hintText
                    hintPaint.faded()
                    hintPaint.textSize = 12 * sp * sizeScale.coerceAtMost(1.1f)
                    canvas.drawText(bareMark(hint), r.right - 5 * dp, r.top + 14 * sp * sizeScale.coerceAtMost(1.1f), hintPaint)
                }
                // Bottom-row keys with hidden long-press choices get "…" in the corner.
                if (def.hint == null && def.popup.isNotEmpty() && key.row == (keyboard?.rows?.size ?: 0) - 1) drawMoreDots(canvas, r)
            }
        }
    }

    private fun drawMoreDots(canvas: Canvas, r: RectF) {
        dotPaint.color = theme.hintText
        dotPaint.faded()
        val d = 1.3f * dp
        val y = r.bottom - 5 * dp
        val x = r.right - 6 * dp
        for (i in 0..2) canvas.drawCircle(x - i * 3.6f * dp, y, d, dotPaint)
    }

    private fun drawText(canvas: Canvas, s: String, cx: Float, cy: Float) {
        val fm = labelPaint.fontMetrics
        canvas.drawText(bareMark(s), cx, cy - (fm.ascent + fm.descent) / 2, labelPaint)
    }

    private fun drawIcon(canvas: Canvas, r: RectF, res: Int, color: Int, scale: Float = 0.5f) {
        val d = icon(res)
        val size = if (scale == 1f) r.height() else (r.height() * scale).coerceAtMost(24 * dp)
        val l = (r.centerX() - size / 2).toInt()
        val t = (r.centerY() - size / 2).toInt()
        d.setBounds(l, t, l + size.toInt(), t + size.toInt())
        d.setTint(color)
        d.alpha = (255 * contentAlpha).toInt()
        d.draw(canvas)
    }

    // ---------------------------------------------------------------- touch

    private inner class Pointer(var key: Key?, val downX: Float, val downY: Float) {
        var lastX = downX
        var consumed = false
        var longPressed = false
        var popup = false
        var cursorMode = false
        var cursorAnchor = downX
        var switching = false
        var deleteSteps = 0
        /** The finger left ?123: release runs [shortcut], if any, instead of opening the symbols. */
        var offKey = false
        var shortcutKey: Key? = null
        var shortcut: Shortcut? = null
        val longPress = Runnable { onLongPress(this) }
        val repeat = object : Runnable {
            override fun run() {
                if (key?.def?.type == KeyType.DELETE && !consumed) {
                    listener?.onAction(KeyType.DELETE)
                    handler.postDelayed(this, 50)
                }
            }
        }
    }

    private val pointers = HashMap<Int, Pointer>()
    private val swipeThreshold get() = 36 * dp
    private val cursorStep get() = 9 * dp

    private fun keyAt(x: Float, y: Float): Key? {
        val kb = keyboard ?: return null
        val row = kb.rows.minByOrNull { row ->
            val r = row.first().rect
            when {
                y < r.top - gapV / 2 -> r.top - y
                y > r.bottom + gapV / 2 -> y - r.bottom
                else -> 0f
            }
        } ?: return null
        return row.minByOrNull { k ->
            when {
                x < k.rect.left -> k.rect.left - x
                x > k.rect.right -> x - k.rect.right
                else -> 0f
            }
        }
    }

    /** Key rect in the overlay's coordinates. */
    private fun overlayRect(r: RectF): RectF {
        val me = IntArray(2).also { getLocationInWindow(it) }
        val ov = IntArray(2).also { overlay.getLocationInWindow(it) }
        val dx = (me[0] - ov[0]).toFloat()
        val dy = (me[1] - ov[1]).toFloat()
        return RectF(r.left + gapH / 2 + dx, r.top + dy, r.right - gapH / 2 + dx, r.bottom + dy)
    }

    private fun overlayX(x: Float): Float {
        val me = IntArray(2).also { getLocationInWindow(it) }
        val ov = IntArray(2).also { overlay.getLocationInWindow(it) }
        return x + me[0] - ov[0]
    }

    private fun overlayY(y: Float): Float {
        val me = IntArray(2).also { getLocationInWindow(it) }
        val ov = IntArray(2).also { overlay.getLocationInWindow(it) }
        return y + me[1] - ov[1]
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                // A second finger lands: finish the first key now, so fast typing keeps its order.
                pointers.values.filter { !it.popup && !it.cursorMode }.forEach { p -> release(p, commit = true) }
                pointers.entries.removeAll { it.value.key == null }
                val i = e.actionIndex
                down(e.getPointerId(i), e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) {
                pointers[e.getPointerId(i)]?.let { move(it, e.getX(i), e.getY(i)) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = e.getPointerId(e.actionIndex)
                pointers.remove(id)?.let { release(it, commit = true) }
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> cancelAll()
        }
        return true
    }

    private fun down(id: Int, x: Float, y: Float) {
        val key = keyAt(x, y) ?: return
        val p = Pointer(key, x, y)
        pointers[id] = p
        pressStart(key, x, y)
        listener?.onKeyDown(key.def)
        when (key.def.type) {
            KeyType.SHIFT -> { listener?.onAction(KeyType.SHIFT); p.consumed = true }
            KeyType.DELETE -> {
                listener?.onAction(KeyType.DELETE)
                handler.postDelayed(p.repeat, 400)
            }
            KeyType.CHAR -> if (keyPreview) overlay.showPreview(overlayRect(key.rect), key.def.labelFor(shift != ShiftState.OFF))
            else -> {}
        }
        handler.postDelayed(p.longPress, longPressMs)
        invalidate()
    }

    private fun move(p: Pointer, x: Float, y: Float) {
        val key = p.key ?: return
        p.lastX = x
        if (p.popup) { overlay.updatePopup(overlayX(x), overlayY(y)); return }
        val dx = x - p.downX
        when (key.def.type) {
            KeyType.SPACE -> {
                if (p.consumed) return
                if (p.cursorMode) {
                    val steps = ((x - p.cursorAnchor) / cursorStep).toInt()
                    if (steps != 0) { listener?.onCursorMove(steps); p.cursorAnchor += steps * cursorStep }
                } else if (p.switching) {
                    showSwitch(key, (dx - (if (dx > 0) swipeThreshold else -swipeThreshold)).coerceIn(-key.rect.width(), key.rect.width()))
                } else if (abs(dx) > swipeThreshold) {
                    handler.removeCallbacks(p.longPress)
                    if (spaceSwipe) {
                        spaceAnim?.cancel()
                        p.switching = true
                    } else if (spaceCursor) {
                        p.cursorMode = true; p.cursorAnchor = x
                    }
                }
            }
            KeyType.DELETE -> if (deleteSwipe && dx < -swipeThreshold) {
                handler.removeCallbacks(p.repeat)
                handler.removeCallbacks(p.longPress)
                p.consumed = true
                val steps = ((-dx - swipeThreshold) / (swipeThreshold)).toInt() + 1
                while (p.deleteSteps < steps) { listener?.onDeleteWord(); p.deleteSteps++ }
            }
            KeyType.SYMBOLS -> if (symbolShortcuts) {
                val now = keyAt(x, y)
                p.offKey = now != key
                val target = now?.takeIf { it != key && it.def.type == KeyType.CHAR }
                val sc = target?.let(::shortcutFor)
                if (sc == null) {
                    if (p.shortcutKey != null) { pressEnd(p.shortcutKey!!); overlay.hidePreview(); invalidate() }
                    p.shortcutKey = null; p.shortcut = null
                } else if (target !== p.shortcutKey) {
                    handler.removeCallbacks(p.longPress)
                    p.shortcutKey?.let(::pressEnd)
                    p.shortcutKey = target; p.shortcut = sc
                    pressStart(target, x, y)
                    overlay.showPreview(overlayRect(target.rect), context.getString(sc.label))
                    invalidate()
                }
            }
            KeyType.CHAR -> {
                // Sliding onto a neighbour types the neighbour instead, as on most keyboards.
                val now = keyAt(x, y)
                if (now != null && now != key && now.def.type == KeyType.CHAR && !p.longPressed) {
                    handler.removeCallbacks(p.longPress)
                    pressEnd(key)
                    pressStart(now, x, y)
                    p.key = now
                    handler.postDelayed(p.longPress, longPressMs)
                    if (keyPreview) overlay.showPreview(overlayRect(now.rect), now.def.labelFor(shift != ShiftState.OFF))
                    invalidate()
                }
            }
            else -> {}
        }
    }

    /**
     * The Ctrl shortcut of [k], found by its Latin letter. On Bangla layouts the letter is
     * the one at the same place on QWERTY, so the shortcuts sit where they do on a PC.
     */
    private fun shortcutFor(k: Key): Shortcut? {
        val letter = latinLetter(k) ?: return null
        return Shortcut.entries.firstOrNull { it.letter == letter }
    }

    private fun latinLetter(k: Key): Char? {
        val c = k.def.code
        if (c.length == 1 && c[0].lowercaseChar() in 'a'..'z') return c[0].lowercaseChar()
        val kb = keyboard ?: return null
        val letterRows = kb.rows
            .map { row -> row.filter { it.def.type == KeyType.CHAR } }
            .filter { row -> row.size >= 5 && row.none { it.def.code.firstOrNull()?.isDigit() == true } }
            .takeLast(3)
        val qwerty = QWERTY.takeLast(letterRows.size)
        letterRows.forEachIndexed { r, row ->
            val i = row.indexOf(k)
            if (i >= 0) return qwerty[r].getOrNull(i)
        }
        return null
    }

    private fun onLongPress(p: Pointer) {
        val key = p.key ?: return
        if (p.consumed) return
        p.longPressed = true
        when (key.def.type) {
            KeyType.CHAR -> {
                val items = key.def.popupFor(shift != ShiftState.OFF)
                if (items.isNotEmpty()) {
                    p.popup = true
                    overlay.showPopup(overlayRect(key.rect), items, overlayX(p.lastX))
                }
            }
            KeyType.SPACE -> if (spaceCursor) { p.cursorMode = true; p.cursorAnchor = p.lastX }
            KeyType.GLOBE -> { listener?.onGlobeLongPress(); p.consumed = true }
            else -> {}
        }
    }

    /** Drags the space label (and the bubble above it) to [shift] pixels. */
    private fun showSwitch(key: Key, shift: Float) {
        spaceShift = shift
        val incoming = if (shift > 0) spaceNext else spacePrev
        if (shift == 0f) overlay.hideSwitch()
        else overlay.showSwitch(overlayRect(key.rect), spaceLabel, incoming, shift / key.rect.width())
        invalidate()
    }

    /** Finishes a space-bar swipe: slides on to the next layout, or back if it was too short. */
    private fun finishSwitch(key: Key, commit: Boolean) {
        val w = key.rect.width()
        val go = commit && abs(spaceShift) > w * 0.2f
        val dir = if (spaceShift > 0) 1 else -1
        val target = if (go) dir * w else 0f
        spaceAnim?.cancel()
        spaceAnim = android.animation.ValueAnimator.ofFloat(spaceShift, target).apply {
            duration = if (go) 140 else 180
            interpolator = android.view.animation.DecelerateInterpolator()
            addUpdateListener { showSwitch(key, it.animatedValue as Float) }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: android.animation.Animator) { cancelled = true }
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    spaceShift = 0f
                    if (go && !cancelled) listener?.onSpaceSwipe(dir)
                    // Keep the new name above the space bar for a moment, then let it go.
                    if (go && !cancelled) handler.postDelayed({ if (spaceShift == 0f) overlay.hideSwitch() }, 350)
                    else overlay.hideSwitch()
                    invalidate()
                }
            })
            start()
        }
    }

    private fun release(p: Pointer, commit: Boolean) {
        handler.removeCallbacks(p.longPress)
        handler.removeCallbacks(p.repeat)
        overlay.hidePreview()
        val key = p.key
        p.key = null
        if (key == null) return
        pressEnd(key)
        if (p.switching) { finishSwitch(key, commit); return }
        if (p.popup) {
            val item = overlay.selectedPopupItem()
            overlay.hidePopup()
            if (commit && item != null) listener?.onText(item)
            return
        }
        if (key.def.type == KeyType.SYMBOLS && p.offKey) {
            p.shortcutKey?.let(::pressEnd)
            if (commit) p.shortcut?.let { listener?.onShortcut(it) }
            return
        }
        if (!commit || p.consumed || p.cursorMode) return
        when (key.def.type) {
            KeyType.CHAR -> listener?.onText(key.def.output(shift != ShiftState.OFF))
            KeyType.SHIFT, KeyType.DELETE -> {}
            else -> listener?.onAction(key.def.type)
        }
    }

    private fun pressStart(key: Key, x: Float, y: Float) {
        if (!animOn) return
        presses.removeAll { it.key == key }
        presses += Press(key, x, y, SystemClock.uptimeMillis())
    }

    private fun pressEnd(key: Key) {
        val now = SystemClock.uptimeMillis()
        presses.filter { it.key == key && it.up == 0L }.forEach { it.up = now }
        if (presses.isNotEmpty()) postInvalidateOnAnimation()
    }

    fun cancelAll() {
        pointers.values.forEach { release(it, commit = false) }
        pointers.clear()
        overlay.hidePreview()
        overlay.hidePopup()
        invalidate()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        cancelAll()
    }
}

private const val PRESS_IN_MS = 60L
private const val PRESS_OUT_MS = 200L
private const val RIPPLE_MS = 320L
private const val LABELS_MS = 220L

/**
 * A vowel sign or other combining mark on its own is drawn by Android with a dotted circle (◌ি).
 * Put it on a no-break space instead, so the key shows just the sign.
 */
internal fun bareMark(s: String): String {
    val c = s.firstOrNull() ?: return s
    val t = Character.getType(c)
    return if (t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt() || t == Character.ENCLOSING_MARK.toInt()) "\u00A0" + s else s
}
