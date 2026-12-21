package io.github.devsahinur.keyboard.ime.layout

import android.graphics.RectF
import io.github.devsahinur.keyboard.bangla.BanglaText

enum class KeyboardMode { ALPHA, SYMBOLS, SYMBOLS_MORE, NUMPAD }

/** What kind of field is being typed into, as far as the keys care. */
enum class FieldKind { TEXT, EMAIL, URL, NUMBER, PHONE }

/** A key placed on screen. [rect] is filled in by the view when it measures. */
class Key(val def: KeyDef, val row: Int) {
    val rect = RectF()
}

class Keyboard(val layout: LayoutDef, val mode: KeyboardMode, val rows: List<List<Key>>) {
    val keys: List<Key> = rows.flatten()
}

data class BuildOptions(
    val numberRow: Boolean = false,
    val banglaDigits: Boolean = true,
    val showGlobe: Boolean = true,
    val showEmoji: Boolean = true,
    /** Draw the long-press character in the key's corner. */
    val hints: Boolean = true,
    val field: FieldKind = FieldKind.TEXT,
)

/**
 * Turns a [LayoutDef] (letter rows only) into a full keyboard:
 * adds the optional number row, the bottom row, and builds the symbol and number pages.
 */
object KeyboardBuilder {

    fun build(layout: LayoutDef, mode: KeyboardMode, opt: BuildOptions): Keyboard {
        val bnDigits = layout.isBangla && opt.banglaDigits
        val rows: List<List<KeyDef>> = when (mode) {
            KeyboardMode.ALPHA -> alphaRows(layout, opt, bnDigits)
            KeyboardMode.SYMBOLS -> withHints(symbolRows(layout, bnDigits), opt) + listOf(bottomRow(layout, mode, opt))
            KeyboardMode.SYMBOLS_MORE -> withHints(symbolMoreRows(), opt) + listOf(bottomRow(layout, mode, opt))
            KeyboardMode.NUMPAD -> numpadRows(opt.field == FieldKind.PHONE)
        }
        return Keyboard(layout, mode, rows.mapIndexed { i, row -> row.map { Key(it, i) } })
    }

    /** Symbol pages: the first long-press choice in the corner. */
    private fun withHints(rows: List<List<KeyDef>>, opt: BuildOptions): List<List<KeyDef>> =
        if (!opt.hints) rows
        else rows.map { row -> row.map { k -> if (k.type == KeyType.CHAR && k.hint == null && k.popup.isNotEmpty()) k.copy(hint = k.popup.first()) else k } }

    private fun digit(d: Int, bangla: Boolean): String =
        if (bangla) BanglaText.toBanglaDigits(d.toString()) else d.toString()

    private val digitOrder = listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 0)

    /** Symbols on long-press of the Latin letters, as on most phone keyboards (Ridmik-style rows). */
    private val latinSymbols = mapOf(
        "a" to "@", "s" to "#", "d" to "&", "f" to "*", "g" to "-", "h" to "!", "j" to "?", "k" to "(", "l" to ")",
        "z" to "\"", "x" to "%", "c" to "+", "v" to "=", "b" to "'", "n" to ":", "m" to "/",
    )

    private fun alphaRows(layout: LayoutDef, opt: BuildOptions, bnDigits: Boolean): List<List<KeyDef>> {
        val out = mutableListOf<List<KeyDef>>()
        if (opt.numberRow) {
            out += digitOrder.map { d ->
                val primary = digit(d, bnDigits)
                val other = digit(d, !bnDigits)
                KeyDef(code = primary, shiftCode = primary, popup = if (layout.isBangla) listOf(other) else emptyList())
            }
        }
        layout.rows.forEachIndexed { r, row ->
            var i = 0
            out += row.map { k ->
                if (k.type != KeyType.CHAR) return@map k
                var key = k
                // Without a number row, the top letter row carries the digits on long-press.
                if (r == 0 && !opt.numberRow && i < 10) {
                    val d = digit(digitOrder[i++], bnDigits)
                    val shiftList = key.shiftPopup ?: if (layout.shiftIsPage) emptyList() else key.popup.map { it.uppercase() }
                    // A key with its own corner hint keeps that character first on long-press; the digit goes last.
                    key = if (key.hint != null) key.copy(popup = key.popup + d, shiftPopup = shiftList + d)
                    else key.copy(hint = d, popup = listOf(d) + key.popup, shiftPopup = listOf(d) + shiftList)
                }
                if (!layout.shiftIsPage && r > 0) {
                    latinSymbols[key.code]?.let { sym ->
                        if (sym !in key.popup) key = key.copy(
                            hint = key.hint ?: sym,
                            popup = listOf(sym) + key.popup,
                            shiftPopup = listOf(sym) + (key.shiftPopup ?: key.popup.map { it.uppercase() }),
                        )
                    }
                }
                // Bangla fixed layouts: the corner shows what shift types, like the printed keycaps.
                if (layout.shiftIsPage) {
                    val sc = key.shiftCode
                    if (sc != null && sc != key.code && k.hint == null) key = key.copy(hint = sc)
                }
                if (!opt.hints) key = key.copy(hint = null)
                key
            }
        }
        out += bottomRow(layout, KeyboardMode.ALPHA, opt)
        return out
    }

    private fun bottomRow(layout: LayoutDef, mode: KeyboardMode, opt: BuildOptions): List<KeyDef> {
        val bn = layout.isBangla
        val modeKey = if (mode == KeyboardMode.ALPHA)
            KeyDef(KeyType.SYMBOLS, label = if (bn && opt.banglaDigits) "?১২৩" else "?123", width = 1.5f)
        else
            KeyDef(KeyType.ALPHA, label = if (bn) "অআক" else "ABC", width = 1.5f)

        val left = when {
            mode == KeyboardMode.ALPHA && opt.field == FieldKind.EMAIL -> KeyDef(code = "@", shiftCode = "@")
            mode == KeyboardMode.ALPHA && opt.field == FieldKind.URL -> KeyDef(code = "/", shiftCode = "/")
            else -> KeyDef(code = ",", shiftCode = ",", popup = listOf(";", ":", "!", "?"), shiftPopup = listOf(";", ":", "!", "?"))
        }
        val stop = if (bn && mode == KeyboardMode.ALPHA) "।" else "."
        val stopPopups = if (bn) listOf(".", "?", "!", "।", "-", "'", "\"") else listOf("?", "!", ",", "-", "'", "\"", ":", ";")
        val right = when {
            mode == KeyboardMode.ALPHA && opt.field == FieldKind.URL -> KeyDef(code = ".", shiftCode = ".", popup = listOf(".com", ".org", ".net", ".bd", ".com.bd"))
            mode == KeyboardMode.ALPHA && opt.field == FieldKind.EMAIL -> KeyDef(code = ".", shiftCode = ".", popup = listOf(".com", ".net", ".org", ".bd"))
            else -> KeyDef(code = stop, shiftCode = stop, popup = stopPopups, shiftPopup = stopPopups)
        }

        val row = mutableListOf(modeKey)
        val alpha = mode == KeyboardMode.ALPHA
        val showEmoji = opt.showEmoji && alpha && opt.field == FieldKind.TEXT
        val showGlobe = opt.showGlobe && alpha
        if (showEmoji) row += KeyDef(KeyType.EMOJI)
        if (showGlobe) row += KeyDef(KeyType.GLOBE)
        row += left
        row += KeyDef(KeyType.SPACE, width = 5f - (if (showEmoji) 1 else 0) - (if (showGlobe) 1 else 0))
        row += right
        row += KeyDef(KeyType.ENTER, width = 1.5f)
        return row
    }

    private fun chars(s: String, popups: Map<String, List<String>> = emptyMap()): List<KeyDef> =
        s.split(' ').map { KeyDef(code = it, shiftCode = it, popup = popups[it].orEmpty(), shiftPopup = popups[it].orEmpty()) }

    private fun symbolRows(layout: LayoutDef, bnDigits: Boolean): List<List<KeyDef>> {
        val digits = digitOrder.map { d ->
            val p = digit(d, bnDigits)
            val other = digit(d, !bnDigits)
            val extra = when (d) {
                1 -> listOf("¹", "½", "⅓", "¼"); 2 -> listOf("²", "⅔"); 3 -> listOf("³", "¾"); 0 -> listOf("ⁿ", "∅")
                else -> emptyList()
            }
            KeyDef(code = p, shiftCode = p, popup = (if (layout.isBangla) listOf(other) else emptyList()) + extra)
        }
        val currency = if (layout.isBangla) "৳" else "$"
        val row2 = chars(
            "@ # $currency _ & - + ( ) /",
            mapOf(
                currency to listOf("৳", "$", "€", "£", "¥", "₹", "¢").filter { it != currency },
                "-" to listOf("–", "—", "·"), "+" to listOf("±"), "(" to listOf("<", "{", "["), ")" to listOf(">", "}", "]"),
                "&" to listOf("§"), "_" to listOf("‿"),
            ),
        )
        val row3 = listOf(KeyDef(KeyType.SYMBOLS_MORE, label = "=\\<", width = 1.5f)) +
            chars("* \" ' : ; ! ?", mapOf("*" to listOf("★", "†", "‡"), "\"" to listOf("“", "”", "«", "»"), "'" to listOf("‘", "’", "‹", "›"), "!" to listOf("¡"), "?" to listOf("¿"))) +
            KeyDef(KeyType.DELETE, width = 1.5f)
        return listOf(digits, row2, row3)
    }

    private fun symbolMoreRows(): List<List<KeyDef>> = listOf(
        chars("~ ` | • √ π ÷ × ¶ ∆"),
        chars("£ ¢ € ¥ ^ ° = { } \\", mapOf("°" to listOf("′", "″"), "=" to listOf("≠", "≈", "∞"))),
        listOf(KeyDef(KeyType.SYMBOLS, label = "?123", width = 1.5f)) + chars("% © ® ™ ✓ [ ]", mapOf("%" to listOf("‰"))) +
            KeyDef(KeyType.DELETE, width = 1.5f),
    )

    private fun numpadRows(phone: Boolean): List<List<KeyDef>> {
        fun n(s: String, popup: List<String> = emptyList()) = KeyDef(code = s, shiftCode = s, popup = popup, shiftPopup = popup)
        return listOf(
            listOf(n("1"), n("2"), n("3"), n(if (phone) "+" else "-", if (phone) listOf("-") else listOf("+"))),
            listOf(n("4"), n("5"), n("6"), KeyDef(KeyType.SPACE)),
            listOf(n("7"), n("8"), n("9"), KeyDef(KeyType.DELETE)),
            listOf(
                if (phone) n("*", listOf("#", "(", ")", "/", "N", ";", ",")) else n(",", listOf("/", ":", "%")),
                n("0", if (phone) listOf("+") else emptyList()),
                if (phone) n("#", listOf("*")) else n("."),
                KeyDef(KeyType.ENTER),
            ),
        )
    }

    /** Geometry: lays keys out inside the given width, rows of equal height. */
    fun place(kb: Keyboard, width: Float, rowHeight: Float, padH: Float, padTop: Float, gapV: Float) {
        var y = padTop
        val avail = width - padH * 2
        for (row in kb.rows) {
            val total = row.sumOf { it.def.width.toDouble() }.toFloat()
            // A row narrower than ten units is centred with full-size keys; a wider one is squeezed.
            val unit = avail / maxOf(total, if (kb.mode == KeyboardMode.NUMPAD) total else 10f)
            var x = padH + (avail - unit * total) / 2f
            for (key in row) {
                val w = unit * key.def.width
                key.rect.set(x, y, x + w, y + rowHeight)
                x += w
            }
            y += rowHeight + gapV
        }
    }
}
