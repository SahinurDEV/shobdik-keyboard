package io.github.devsahinur.keyboard.ime.layout

import org.json.JSONArray
import org.json.JSONObject

/** What a key does when pressed. Everything except [CHAR] is drawn with an icon or a fixed label. */
enum class KeyType {
    CHAR, SHIFT, DELETE, ENTER, SPACE, SYMBOLS, SYMBOLS_MORE, ALPHA, GLOBE, EMOJI, NUMPAD_ALPHA;

    val isFunction get() = this != CHAR && this != SPACE

    companion object {
        fun parse(s: String?): KeyType = when (s?.lowercase()) {
            null, "", "char" -> CHAR
            "shift" -> SHIFT
            "delete", "del", "backspace" -> DELETE
            "enter" -> ENTER
            "space" -> SPACE
            "symbols" -> SYMBOLS
            "symbols_more", "more" -> SYMBOLS_MORE
            "alpha", "abc" -> ALPHA
            "globe" -> GLOBE
            "emoji" -> EMOJI
            else -> CHAR
        }
    }
}

/**
 * One key as written in a layout file.
 *
 * `c` is what the key types, `s` what it types with shift (for Bangla layouts: the second page).
 * Labels default to the output. `p` lists the long-press choices.
 */
data class KeyDef(
    val type: KeyType = KeyType.CHAR,
    val code: String = "",
    val shiftCode: String? = null,
    val label: String? = null,
    val shiftLabel: String? = null,
    val hint: String? = null,
    val popup: List<String> = emptyList(),
    val shiftPopup: List<String>? = null,
    val width: Float = 1f,
) {
    fun output(shifted: Boolean): String = if (shifted) shiftCode ?: code.uppercase() else code
    fun labelFor(shifted: Boolean): String =
        if (shifted) shiftLabel ?: shiftCode ?: label?.uppercase() ?: code.uppercase()
        else label ?: code
    fun popupFor(shifted: Boolean): List<String> = if (shifted) shiftPopup ?: popup.map { it.uppercase() } else popup

    fun toJson(): JSONObject = JSONObject().apply {
        if (type != KeyType.CHAR) put("t", type.name.lowercase())
        if (code.isNotEmpty()) put("c", code)
        shiftCode?.let { put("s", it) }
        label?.let { put("l", it) }
        shiftLabel?.let { put("ls", it) }
        hint?.let { put("h", it) }
        if (popup.isNotEmpty()) put("p", JSONArray(popup))
        shiftPopup?.let { put("ps", JSONArray(it)) }
        if (width != 1f) put("w", width.toDouble())
    }

    companion object {
        fun fromJson(o: JSONObject) = KeyDef(
            type = KeyType.parse(o.optString("t")),
            code = o.optString("c"),
            shiftCode = o.optStringOrNull("s"),
            label = o.optStringOrNull("l"),
            shiftLabel = o.optStringOrNull("ls"),
            hint = o.optStringOrNull("h"),
            popup = o.optJSONArray("p").strings(),
            shiftPopup = o.optJSONArray("ps")?.strings(),
            width = o.optDouble("w", 1.0).toFloat(),
        )
    }
}

/** How typed characters become text. */
enum class Engine {
    /** Each key types its character (English, Jatiyo, Probhat, Sohoj). */
    DIRECT,
    /** Latin letters are spelled out and turned into Bangla (অভ্র). */
    PHONETIC,
}

data class LayoutDef(
    val id: String,
    /** Full name, e.g. "জাতীয় (২০১৮)". */
    val name: String,
    /** Short label shown on the space bar, e.g. "জাতীয়". */
    val spaceLabel: String,
    /** "en" or "bn": picks the dictionary, digits and the full stop. */
    val language: String,
    val engine: Engine,
    /** Letter rows only. The number row and the bottom row are added by [KeyboardBuilder]. */
    val rows: List<List<KeyDef>>,
    /** A vowel sign typed where no consonant precedes it becomes the full vowel (ি → ই). */
    val autoVowel: Boolean = false,
    /** Show vowel signs for the last consonant in the suggestion bar (Sohoj). */
    val karStrip: Boolean = false,
    /** Shift picks a second page instead of capitals, and never auto-engages. */
    val shiftIsPage: Boolean = false,
    /** Phonetic only: capitals type the same as small letters (Sohoj), so shift is never needed. */
    val ignoreCase: Boolean = false,
    val beta: Boolean = false,
    val note: String? = null,
) {
    val isBangla get() = language == "bn"

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("spaceLabel", spaceLabel)
        put("language", language)
        put("engine", engine.name.lowercase())
        if (autoVowel) put("autoVowel", true)
        if (karStrip) put("karStrip", true)
        if (shiftIsPage) put("shiftIsPage", true)
        if (ignoreCase) put("ignoreCase", true)
        if (beta) put("beta", true)
        note?.let { put("note", it) }
        put("rows", JSONArray(rows.map { row -> JSONArray(row.map { it.toJson() }) }))
    }

    companion object {
        fun fromJson(o: JSONObject): LayoutDef {
            val rowsJson = o.getJSONArray("rows")
            val rows = (0 until rowsJson.length()).map { r ->
                val row = rowsJson.getJSONArray(r)
                (0 until row.length()).map { KeyDef.fromJson(row.getJSONObject(it)) }
            }
            return LayoutDef(
                id = o.getString("id"),
                name = o.getString("name"),
                spaceLabel = o.optString("spaceLabel", o.getString("name")),
                language = o.optString("language", "en"),
                engine = if (o.optString("engine") == "phonetic") Engine.PHONETIC else Engine.DIRECT,
                rows = rows,
                autoVowel = o.optBoolean("autoVowel"),
                karStrip = o.optBoolean("karStrip"),
                shiftIsPage = o.optBoolean("shiftIsPage"),
                ignoreCase = o.optBoolean("ignoreCase"),
                beta = o.optBoolean("beta"),
                note = o.optStringOrNull("note"),
            )
        }
    }
}

private fun JSONObject.optStringOrNull(key: String): String? =
    if (has(key) && !isNull(key)) getString(key) else null

private fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else (0 until length()).map { getString(it) }
