package io.github.devsahinur.keyboard.bangla

/**
 * Picks what a phonetic word should become, and what else to offer.
 *
 * The plain conversion is always offered. When the word list knows a spelling that
 * the user probably meant ("bhalo" → ভালো rather than ভাল), it can go first. A choice
 * the user made before for the same letters always wins.
 */
class PhoneticSuggester(
    private val words: WordList,
    private val choices: Map<String, String>,
) {
    data class Result(val primary: String, val candidates: List<String>)

    /**
     * [context] are the words likely to come next here (from [NextWordModel]), best first:
     * among spellings the word list knows, one that fits the sentence goes first.
     */
    fun suggest(raw: String, useDictionary: Boolean = true, limit: Int = 6, context: List<String> = emptyList()): Result {
        val plain = Phonetic.convert(raw)
        val learned = choices[raw]
        if (!useDictionary) {
            val list = listOfNotNull(learned, plain).distinct()
            return Result(list.first(), list)
        }
        val known = Phonetic.variants(raw)
            .map { Phonetic.convert(it) }
            .filter { it in words }
            .distinct()
            .sortedBy { words.score(it) }
        val ctxKeys = context.map { NextWordModel.key(it) }
        val fitting = known.minByOrNull { w -> ctxKeys.indexOf(NextWordModel.key(w)).let { if (it < 0) Int.MAX_VALUE else it } }
            ?.takeIf { w -> NextWordModel.key(w) in ctxKeys }
        // A spelling that fits the sentence wins, then the most common known spelling
        // ("bhalo" → ভালো over ভাল); unknown words stay as typed.
        val primary = learned ?: fitting ?: known.firstOrNull() ?: plain
        // Completions that fit the sentence come before plain dictionary ones.
        val plainKey = NextWordModel.key(plain)
        val completions = (context.filter { NextWordModel.key(it).startsWith(plainKey) && NextWordModel.key(it) != plainKey } +
            words.complete(plain, limit = 3)).distinctBy { NextWordModel.key(it) }.take(3)
        val list = (listOfNotNull(learned, primary, plain) + known + completions).distinct().take(limit)
        return Result(primary, list)
    }
}
