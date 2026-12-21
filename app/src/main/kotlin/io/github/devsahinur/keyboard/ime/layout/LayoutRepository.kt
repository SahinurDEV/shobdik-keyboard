package io.github.devsahinur.keyboard.ime.layout

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Layouts ship as JSON in `assets/layouts`. When you edit a layout in Customize,
 * your copy is saved to app storage (`files/layouts/<id>.json`) and wins over the built-in one.
 * Deleting that file restores the original.
 */
class LayoutRepository(private val context: Context) {

    private val userDir = File(context.filesDir, "layouts").apply { mkdirs() }
    private val cache = HashMap<String, LayoutDef>()

    /** Built-in layout ids, in the order they appear in settings. */
    val builtInIds: List<String> = BUILT_IN

    /** Built-in layouts first, then layouts you made yourself. */
    fun all(): List<LayoutDef> = (BUILT_IN + userOnlyIds()).mapNotNull { get(it) }

    private fun userOnlyIds(): List<String> =
        userFiles().map { it.nameWithoutExtension }.filter { it !in BUILT_IN }.sorted()

    fun isUserMade(id: String) = id !in BUILT_IN

    /** A new layout of your own, starting as a copy of [from]. */
    fun createCopy(from: LayoutDef, name: String): LayoutDef {
        val id = "user_" + System.currentTimeMillis().toString(36)
        val copy = from.copy(id = id, name = name, spaceLabel = name.take(12), beta = false, note = null)
        saveUser(copy)
        return copy
    }

    fun get(id: String): LayoutDef? = cache.getOrPut(id) { loadUser(id) ?: loadBuiltIn(id) ?: return null }

    fun builtIn(id: String): LayoutDef? = loadBuiltIn(id)

    fun isCustomized(id: String) = File(userDir, "$id.json").exists()

    fun saveUser(layout: LayoutDef) {
        File(userDir, "${layout.id}.json").writeText(layout.toJson().toString(2))
        cache.remove(layout.id)
    }

    /** For a built-in layout: back to the original. For your own layout: deletes it. */
    fun resetUser(id: String) {
        File(userDir, "$id.json").delete()
        cache.remove(id)
    }

    fun userFiles(): List<File> = userDir.listFiles { f -> f.extension == "json" }?.toList().orEmpty()

    fun invalidate() = cache.clear()

    private fun loadBuiltIn(id: String): LayoutDef? = runCatching {
        context.assets.open("layouts/$id.json").bufferedReader().use { LayoutDef.fromJson(JSONObject(it.readText())) }
    }.getOrNull()

    private fun loadUser(id: String): LayoutDef? = File(userDir, "$id.json").takeIf { it.exists() }?.let { f ->
        runCatching { LayoutDef.fromJson(JSONObject(f.readText())) }.getOrNull()
    }

    companion object {
        val BUILT_IN = listOf("en_qwerty", "bn_avro", "bn_probhat", "bn_jatiyo_2018", "bn_jatiyo", "bn_sohoj")
    }
}
