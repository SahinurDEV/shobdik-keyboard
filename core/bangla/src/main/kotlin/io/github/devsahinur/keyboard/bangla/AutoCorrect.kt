package io.github.devsahinur.keyboard.bangla

/**
 * Conservative English auto-correct: only words one edit away (a missing, extra, wrong or
 * swapped letter) from a common word, and only when the typed word is not a word itself.
 */
object AutoCorrect {
    private const val LETTERS = "abcdefghijklmnopqrstuvwxyz'"

    /**
     * The correction for [typed], or null to leave it alone.
     * [maxRank] limits corrections to reasonably common words.
     */
    fun correct(typed: String, words: WordList, maxRank: Int = 15_000, allow: (String) -> Boolean = { true }): String? {
        if (typed == "i") return "I"
        if (typed.isEmpty() || typed.length > 20) return null
        if (typed.any { !it.isLetter() && it != '\'' }) return null
        // Names and acronyms: anything with a capital after the first letter is left alone.
        if (typed.drop(1).any { it.isUpperCase() }) return null
        val lower = typed.lowercase()
        // A missing apostrophe is the commonest slip of all: dont → don't, im → I'm.
        if ('\'' !in lower && lower.length in 2..8) {
            for (i in 1 until lower.length) {
                val c = lower.substring(0, i) + "'" + lower.substring(i)
                val stored = listOf(c, c.replaceFirstChar { it.uppercaseChar() }).firstOrNull { (words.builtInRank(it) ?: Int.MAX_VALUE) <= 2_000 }
                if (stored != null && allow(stored) && (lower !in words || (words.builtInRank(lower) ?: Int.MAX_VALUE) > 20_000)) {
                    return if (typed.first().isUpperCase()) stored.replaceFirstChar { it.uppercaseChar() } else stored
                }
            }
        }
        if (typed.length < 3) return null
        if (lower in words || typed in words || lower.replaceFirstChar { it.uppercaseChar() } in words) return null
        var best: String? = null
        var bestScore = Int.MAX_VALUE
        for (cand in edits1(lower)) {
            val r = words.builtInRank(cand) ?: continue
            if (r > maxRank || !allow(cand)) continue
            // A swapped or wrong letter is a likelier slip than a missing one in short words.
            if (r < bestScore) { bestScore = r; best = cand }
        }
        val b = best ?: return null
        return if (typed.first().isUpperCase()) b.replaceFirstChar { it.uppercaseChar() } else b
    }

    /**
     * A common word one edit away from a rare one, offered as a suggestion only
     * ("helo" → hello). Unlike [correct] it never replaces anything by itself.
     */
    fun alternative(typed: String, words: WordList, allow: (String) -> Boolean = { true }): String? {
        if (typed.length < 3 || typed.length > 20 || typed.any { !it.isLetter() && it != '\'' }) return null
        val lower = typed.lowercase()
        val own = words.builtInRank(lower) ?: words.builtInRank(typed) ?: Int.MAX_VALUE
        if (own < 15_000) return null
        val best = edits1(lower)
            .mapNotNull { c -> words.builtInRank(c)?.takeIf { it < 3_000 && allow(c) }?.let { c to it } }
            .minByOrNull { it.second }?.first ?: return null
        return if (typed.first().isUpperCase()) best.replaceFirstChar { it.uppercaseChar() } else best
    }

    fun edits1(w: String): Set<String> {
        val out = HashSet<String>()
        for (i in 0..w.length) {
            if (i < w.length) out += w.removeRange(i, i + 1)
            if (i < w.length - 1) out += w.substring(0, i) + w[i + 1] + w[i] + w.substring(i + 2)
            for (c in LETTERS) {
                if (i < w.length && c != w[i]) out += w.substring(0, i) + c + w.substring(i + 1)
                out += w.substring(0, i) + c + w.substring(i)
            }
        }
        out.remove(w)
        return out
    }
}
