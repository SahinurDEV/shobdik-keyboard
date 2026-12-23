package io.github.devsahinur.keyboard.ime.theme

import android.content.Context
import android.graphics.Color
import android.os.Build
import org.json.JSONObject

/**
 * Keyboard colours. The presets are the "Keyboard Theme" variable modes of the Figma file
 * (names match its code syntax: KeyboardTheme.bg, KeyboardTheme.key, ...).
 */
data class KeyboardTheme(
    val id: String,
    val name: String,
    val bg: Int,
    val key: Int,
    val keyFn: Int,
    val keyAccent: Int,
    val keyText: Int,
    val keyFnText: Int,
    val keyAccentText: Int,
    val keyPressed: Int,
    val hintText: Int,
    val suggestText: Int,
    val divider: Int,
    val popup: Int,
    val keyBorder: Int,
    val dark: Boolean,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("name", name); put("dark", dark)
        fields().forEach { (k, v) -> put(k, hex(v)) }
    }

    fun fields(): List<Pair<String, Int>> = listOf(
        "bg" to bg, "key" to key, "keyFn" to keyFn, "keyAccent" to keyAccent, "keyText" to keyText,
        "keyFnText" to keyFnText, "keyAccentText" to keyAccentText, "keyPressed" to keyPressed,
        "hintText" to hintText, "suggestText" to suggestText, "divider" to divider, "popup" to popup,
        "keyBorder" to keyBorder,
    )

    fun with(field: String, color: Int): KeyboardTheme = when (field) {
        "bg" -> copy(bg = color); "key" -> copy(key = color); "keyFn" -> copy(keyFn = color)
        "keyAccent" -> copy(keyAccent = color); "keyText" -> copy(keyText = color, suggestText = color)
        "keyFnText" -> copy(keyFnText = color); "keyAccentText" -> copy(keyAccentText = color)
        "keyPressed" -> copy(keyPressed = color); "hintText" -> copy(hintText = color)
        "suggestText" -> copy(suggestText = color); "divider" -> copy(divider = color)
        "popup" -> copy(popup = color); "keyBorder" -> copy(keyBorder = color)
        else -> this
    }

    companion object {
        fun hex(c: Int) = String.format("#%06X", 0xFFFFFF and c)

        fun fromJson(o: JSONObject): KeyboardTheme {
            val base = preset("light")!!
            var t = base.copy(id = o.optString("id", "custom"), name = o.optString("name", "Custom"), dark = o.optBoolean("dark"))
            base.fields().forEach { (k, _) ->
                o.optString(k).takeIf { it.startsWith("#") }?.let { t = t.with(k, Color.parseColor(it)) }
            }
            // with("keyText") also sets suggestText; restore an explicit one.
            o.optString("suggestText").takeIf { it.startsWith("#") }?.let { t = t.copy(suggestText = Color.parseColor(it)) }
            return t
        }

        private fun c(s: String) = Color.parseColor(s)

        private fun theme(
            id: String, name: String, dark: Boolean,
            bg: String, key: String, fn: String, accent: String, text: String, fnText: String,
            accentText: String, pressed: String, hint: String, suggest: String, divider: String, popup: String, border: String,
        ) = KeyboardTheme(id, name, c(bg), c(key), c(fn), c(accent), c(text), c(fnText), c(accentText), c(pressed), c(hint), c(suggest), c(divider), c(popup), c(border), dark)

        val presets: List<KeyboardTheme> = listOf(
            // Modern: flat, borderless keys on a soft green-grey canvas, green enter key.
            theme("modern_light", "Modern Light", false, "#eef2f0", "#ffffff", "#d9e3de", "#006a4e", "#18201c", "#2d3a33", "#ffffff", "#cbd8d1", "#7a8a82", "#18201c", "#d3ddd8", "#ffffff", "#eef2f0"),
            theme("modern_dark", "Modern Dark", true, "#101513", "#252c29", "#1b2b24", "#5ccf9f", "#eef4f1", "#c8d6cf", "#00382a", "#3d4944", "#8a9a92", "#eef4f1", "#2a3330", "#323b37", "#101513"),
            // Classic: flat keys, bold labels, no accent colour on enter (the familiar Bangla-keyboard look).
            theme("classic_dark", "Classic Dark", true, "#000000", "#1c1c1e", "#1c1c1e", "#1c1c1e", "#ffffff", "#ffffff", "#ffffff", "#3a3a3c", "#8e8e93", "#ffffff", "#2c2c2e", "#2c2c2e", "#000000"),
            theme("classic_light", "Classic Light", false, "#d5d7dd", "#ffffff", "#b3b8c2", "#b3b8c2", "#111111", "#111111", "#111111", "#c2c6cf", "#7c808a", "#111111", "#b8bcc6", "#ffffff", "#9fa3ab"),
            theme("light", "Light", false, "#e9eaf0", "#ffffff", "#d3d5df", "#006a4e", "#1a1a22", "#3c3c4c", "#ffffff", "#c9cbd8", "#8a8a9c", "#1a1a22", "#c9cbd6", "#ffffff", "#d6d7e0"),
            theme("dark", "Dark", true, "#16161c", "#2c2c36", "#3a3a46", "#57b896", "#f2f2f7", "#d0d0da", "#14141a", "#4a4a58", "#8c8ca0", "#f2f2f7", "#33333e", "#3a3a46", "#3a3a46"),
            theme("lal_sobuj", "Lal-Sobuj", true, "#003d2e", "#0e5440", "#0a4836", "#d91a31", "#ffffff", "#cfede2", "#ffffff", "#17694f", "#8fd0b8", "#ffffff", "#0e5440", "#0e5440", "#0e5440"),
            theme("indigo_night", "Indigo Night", true, "#1a1240", "#2d2266", "#3b2e80", "#4fd6fa", "#f1efff", "#c9c1ff", "#0b1a3a", "#4a3c99", "#a99bff", "#f1efff", "#3b2e80", "#3b2e80", "#3b2e80"),
            theme("ocean", "Ocean", false, "#ddf3fa", "#ffffff", "#b4e3f2", "#0587ad", "#0b3a4a", "#0a5168", "#ffffff", "#9ad6ea", "#4a8ba0", "#0b3a4a", "#a6d9ea", "#ffffff", "#b4e3f2"),
            theme("rose_quartz", "Rose Quartz", false, "#f8e8ec", "#ffffff", "#eecbd4", "#c2416b", "#3a1520", "#6b2a3d", "#ffffff", "#e5b6c3", "#a06a7a", "#3a1520", "#e9c4ce", "#ffffff", "#eecbd4"),
            theme("forest", "Forest", true, "#14231b", "#22382c", "#2e4a3a", "#6fd69f", "#e8f5ec", "#bfdcc9", "#0e3b25", "#3b5e4a", "#86a894", "#e8f5ec", "#2e4a3a", "#2e4a3a", "#2e4a3a"),
            theme("mono", "Mono Minimal", false, "#f6f6fa", "#f6f6fa", "#f6f6fa", "#14141a", "#14141a", "#565668", "#ffffff", "#e5e5ee", "#9a9aab", "#14141a", "#e5e5ee", "#ffffff", "#d9d9e3"),
            theme("amoled", "AMOLED", true, "#000000", "#121216", "#1c1c22", "#06a8d4", "#ffffff", "#c2c2cf", "#001f2a", "#2e2e3a", "#747487", "#ffffff", "#1c1c22", "#23232d", "#23232d"),
        )

        fun preset(id: String) = presets.firstOrNull { it.id == id }

        /**
         * "Material You" themes made from the phone's wallpaper colours (Android 12 and later).
         * They are rebuilt every time the keyboard opens, so they follow a new wallpaper.
         */
        fun dynamic(context: Context): List<KeyboardTheme> {
            if (Build.VERSION.SDK_INT < 31) return emptyList()
            fun r(id: Int) = context.getColor(id)
            val light = KeyboardTheme(
                "you_light", "Material You", r(android.R.color.system_neutral1_100), r(android.R.color.system_neutral1_10),
                r(android.R.color.system_accent2_100), r(android.R.color.system_accent1_600), r(android.R.color.system_neutral1_900),
                r(android.R.color.system_accent2_800), r(android.R.color.system_accent1_0), r(android.R.color.system_accent2_200),
                r(android.R.color.system_neutral2_500), r(android.R.color.system_neutral1_900), r(android.R.color.system_neutral2_200),
                r(android.R.color.system_neutral1_10), r(android.R.color.system_neutral1_100), false,
            )
            val dark = KeyboardTheme(
                "you_dark", "Material You Dark", r(android.R.color.system_neutral1_900), r(android.R.color.system_neutral1_800),
                r(android.R.color.system_accent2_800), r(android.R.color.system_accent1_200), r(android.R.color.system_neutral1_50),
                r(android.R.color.system_accent2_100), r(android.R.color.system_accent1_800), r(android.R.color.system_neutral2_600),
                r(android.R.color.system_neutral2_400), r(android.R.color.system_neutral1_50), r(android.R.color.system_neutral2_700),
                r(android.R.color.system_neutral1_700), r(android.R.color.system_neutral1_900), true,
            )
            return listOf(light, dark)
        }
    }
}
