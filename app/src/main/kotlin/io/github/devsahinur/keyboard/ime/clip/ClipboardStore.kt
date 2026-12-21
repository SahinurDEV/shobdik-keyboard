package io.github.devsahinur.keyboard.ime.clip

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Clipboard history, kept in one private file on the phone and nowhere else.
 * Unpinned items are dropped after the time set in Privacy; pinned ones stay until removed.
 * The keyboard never adds text copied from password or private fields.
 */
class ClipboardStore private constructor(private val file: File) {

    data class Item(val text: String, val time: Long, val pinned: Boolean)

    private val items = mutableListOf<Item>()

    init { load() }

    fun items(keepHours: Int, now: Long = System.currentTimeMillis()): List<Item> {
        if (prune(keepHours, now)) save()
        return items.sortedWith(compareByDescending<Item> { it.pinned }.thenByDescending { it.time })
    }

    fun add(text: String, now: Long = System.currentTimeMillis()) {
        val t = text.take(MAX_LENGTH)
        if (t.isBlank()) return
        val old = items.indexOfFirst { it.text == t }
        val pinned = old >= 0 && items[old].pinned
        if (old >= 0) items.removeAt(old)
        items.add(Item(t, now, pinned))
        // Keep the newest unpinned items within the cap.
        val unpinned = items.filter { !it.pinned }.sortedByDescending { it.time }
        if (unpinned.size > MAX_ITEMS) items.removeAll(unpinned.drop(MAX_ITEMS).toSet())
        save()
    }

    fun togglePin(item: Item) {
        val i = items.indexOfFirst { it.text == item.text }
        if (i >= 0) { items[i] = items[i].copy(pinned = !items[i].pinned); save() }
    }

    fun remove(item: Item) { if (items.removeAll { it.text == item.text }) save() }

    fun clearUnpinned() { if (items.removeAll { !it.pinned }) save() }

    fun clearAll() { items.clear(); file.delete() }

    private fun prune(keepHours: Int, now: Long): Boolean {
        val limit = now - keepHours * 3_600_000L
        return items.removeAll { !it.pinned && it.time < limit }
    }

    private fun load() {
        items.clear()
        if (!file.exists()) return
        runCatching {
            val arr = JSONArray(file.readText())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                items += Item(o.getString("t"), o.getLong("at"), o.optBoolean("pin"))
            }
        }
    }

    private fun save() {
        val arr = JSONArray()
        items.forEach { arr.put(JSONObject().put("t", it.text).put("at", it.time).put("pin", it.pinned)) }
        runCatching { file.writeText(arr.toString()) }
    }

    companion object {
        const val MAX_ITEMS = 40
        const val MAX_LENGTH = 5000
        @Volatile private var instance: ClipboardStore? = null
        fun get(context: Context): ClipboardStore = instance ?: synchronized(this) {
            instance ?: ClipboardStore(File(context.applicationContext.filesDir, "clipboard.json")).also { instance = it }
        }
    }
}
