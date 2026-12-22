package io.github.devsahinur.keyboard.ime.panel

import android.content.Context
import android.graphics.Paint

/**
 * Every emoji in Unicode's keyboard list (assets/emoji.txt, built from emoji-test.txt),
 * grouped as on other keyboards. Skin-tone forms hang off their base emoji. Only emoji
 * this phone's font can draw are kept, so older phones never show empty boxes.
 */
object EmojiData {
    class Emoji(val text: String, val name: String, val variants: List<String>)
    class Group(val name: String, val icon: String, val items: List<Emoji>)

    private val ICONS = mapOf(
        "Smileys & Emotion" to "😀", "People & Body" to "👋", "Animals & Nature" to "🐶",
        "Food & Drink" to "🍔", "Travel & Places" to "🚗", "Activities" to "⚽",
        "Objects" to "💡", "Symbols" to "❤️", "Flags" to "🏳️",
    )

    /** Emoji people use most, put first in search results. */
    private val POPULAR = setOf(
        "❤️", "😂", "🥰", "😍", "😊", "👍", "🙏", "😭", "🔥", "✨", "🎉", "💯", "😘", "🤣", "😁", "😢",
        "😎", "🤔", "👏", "💔", "😡", "😴", "🥳", "🌹", "🌸", "🐱", "🐶", "☕", "🍕", "⚽", "🇧🇩",
    )

    @Volatile private var loaded: List<Group>? = null
    private var byText: Map<String, Emoji> = emptyMap()

    fun groups(context: Context): List<Group> = loaded ?: synchronized(this) {
        loaded ?: load(context).also { loaded = it }
    }

    private fun load(context: Context): List<Group> {
        val paint = Paint()
        val out = ArrayList<Group>()
        var name: String? = null
        var items = ArrayList<Emoji>()
        fun flush() { name?.let { if (items.isNotEmpty()) out += Group(it, ICONS[it] ?: items.first().text, items) } }
        context.assets.open("emoji.txt").bufferedReader().useLines { lines ->
            for (line in lines) {
                if (line.isEmpty() || line.startsWith("#")) continue
                if (line.startsWith("@")) { flush(); name = line.substring(1); items = ArrayList(); continue }
                val parts = line.split('\t')
                val e = parts[0]
                if (!paint.hasGlyph(e)) continue
                val variants = parts.getOrNull(2)?.split(' ')?.filter { it.isNotEmpty() && paint.hasGlyph(it) }.orEmpty()
                items += Emoji(e, parts.getOrElse(1) { "" }, variants)
            }
        }
        flush()
        val map = HashMap<String, Emoji>()
        for (g in out) for (e in g.items) { map[e.text] = e; for (v in e.variants) map.putIfAbsent(v, e) }
        byText = map
        return out
    }

    /** The emoji (with its skin tones) that [text] is, or a form of. */
    fun find(text: String): Emoji? = byText[text]

    /**
     * Emoji whose name has a word starting with each word of [query]
     * ("hea" finds hearts, "red heart" finds ❤️ first). Whole-word matches come first.
     */
    fun search(context: Context, query: String, limit: Int = 60): List<String> {
        val words = query.lowercase().split(' ', '-', '_').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val scored = ArrayList<Pair<Emoji, Int>>()
        var order = 0
        for (g in groups(context)) for (e in g.items) {
            order++
            val nameWords = e.name.lowercase().replace(":", "").replace(",", "").split(' ', '-')
            var score = 0
            var ok = true
            for (w in words) {
                val i = nameWords.indexOfFirst { it.startsWith(w) }
                if (i < 0) { ok = false; break }
                if (nameWords[i] == w) score -= 100
                score += i * 10
            }
            if (ok) scored += e to (score + nameWords.size * 5 + order / 100 - (if (e.text in POPULAR) 60 else 0))
        }
        return scored.sortedBy { it.second }.take(limit).map { it.first.text }
    }
}
