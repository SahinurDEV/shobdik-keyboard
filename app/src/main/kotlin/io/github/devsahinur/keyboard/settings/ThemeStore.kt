package io.github.devsahinur.keyboard.settings

import android.content.Context
import io.github.devsahinur.keyboard.ime.theme.KeyboardTheme
import org.json.JSONArray
import java.io.File

/** Built-in themes (and Material You ones on Android 12+) plus the ones you make, saved as `files/themes.json`. */
class ThemeStore(private val context: Context) {
    private val file = File(context.filesDir, "themes.json")

    fun custom(): List<KeyboardTheme> = runCatching {
        val arr = JSONArray(file.readText())
        (0 until arr.length()).map { KeyboardTheme.fromJson(arr.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    fun all(): List<KeyboardTheme> = KeyboardTheme.dynamic(context) + KeyboardTheme.presets + custom()

    fun get(id: String): KeyboardTheme? =
        KeyboardTheme.preset(id) ?: KeyboardTheme.dynamic(context).firstOrNull { it.id == id } ?: custom().firstOrNull { it.id == id }

    fun save(theme: KeyboardTheme) {
        val list = custom().filter { it.id != theme.id } + theme
        write(list)
    }

    fun delete(id: String) = write(custom().filter { it.id != id })

    fun write(list: List<KeyboardTheme>) {
        file.writeText(JSONArray(list.map { it.toJson() }).toString(2))
    }

    fun newId() = "custom_" + System.currentTimeMillis().toString(36)
}
