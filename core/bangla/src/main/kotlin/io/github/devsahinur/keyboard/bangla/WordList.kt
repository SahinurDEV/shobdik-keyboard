package io.github.devsahinur.keyboard.bangla

/**
 * A word list for suggestions. Earlier words rank higher. Words the user has typed
 * can be added with [learn]; they rank by how often they were used.
 *
 * Lookups are by exact word and by prefix (a sorted copy is searched with binary search),
 * fast enough for tens of thousands of words on a phone.
 */
class WordList(builtIn: List<String>) {

    private val rank = HashMap<String, Int>()
    private val userCounts = HashMap<String, Int>()
    private var sorted: Array<String> = emptyArray()

    init {
        builtIn.forEachIndexed { i, w -> if (w !in rank) rank[w] = i }
        rebuild()
    }

    private fun rebuild() {
        sorted = (rank.keys + userCounts.keys).toSortedSet().toTypedArray()
    }

    val size get() = sorted.size

    operator fun contains(word: String) = word in rank || word in userCounts

    /** Lower is better. User words used three or more times beat the built-in list. */
    fun score(word: String): Int {
        val user = userCounts[word]
        val builtIn = rank[word]
        return when {
            user != null && user >= 3 -> -user
            builtIn != null -> builtIn
            user != null -> 100_000 - user
            else -> Int.MAX_VALUE
        }
    }

    /** Up to [limit] words starting with [prefix] (not the prefix itself), best first. */
    fun complete(prefix: String, limit: Int = 3, ignoreCase: Boolean = false, allow: (String) -> Boolean = { true }): List<String> {
        if (prefix.isEmpty()) return emptyList()
        val key = if (ignoreCase) prefix.lowercase() else prefix
        val out = ArrayList<String>()
        if (ignoreCase) {
            // English: the list mixes cases ("I", "Dhaka"), so scan both spellings.
            for (p in setOf(key, key.replaceFirstChar { it.uppercaseChar() })) collect(p, out)
        } else collect(key, out)
        return out.asSequence().distinct()
            .filter { !it.equals(prefix, ignoreCase) && allow(it) }
            .sortedBy { score(it) }
            .take(limit).toList()
    }

    private fun collect(prefix: String, out: MutableList<String>) {
        var lo = 0
        var hi = sorted.size
        while (lo < hi) { // first index >= prefix
            val mid = (lo + hi) ushr 1
            if (sorted[mid] < prefix) lo = mid + 1 else hi = mid
        }
        var i = lo
        var n = 0
        while (i < sorted.size && sorted[i].startsWith(prefix) && n < 400) { out += sorted[i]; i++; n++ }
    }

    fun learn(word: String, times: Int = 1) {
        val isNew = word !in userCounts && word !in rank
        userCounts[word] = (userCounts[word] ?: 0) + times
        if (isNew) {
            // Insert in place instead of re-sorting tens of thousands of words.
            val at = sorted.binarySearch(word).let { if (it < 0) -it - 1 else return }
            val next = arrayOfNulls<String>(sorted.size + 1)
            System.arraycopy(sorted, 0, next, 0, at)
            next[at] = word
            System.arraycopy(sorted, at, next, at + 1, sorted.size - at)
            @Suppress("UNCHECKED_CAST")
            sorted = next as Array<String>
        }
    }

    /** Position in the built-in list (0 = most common), or null if not built in. */
    fun builtInRank(word: String): Int? = rank[word]

    fun forget(word: String) {
        if (userCounts.remove(word) != null) rebuild()
    }

    fun userWords(): Map<String, Int> = userCounts.toMap()

    fun setUserWords(words: Map<String, Int>) {
        userCounts.clear()
        userCounts.putAll(words)
        rebuild()
    }

    companion object {
        /** Reads a word file: one word per line, `#` comments and phrases skipped. */
        fun parse(text: String): List<String> = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && ' ' !in it }
            .toList()
    }
}
