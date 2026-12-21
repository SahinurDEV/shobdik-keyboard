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

    fun suggest(raw: String, useDictionary: Boolean = true, limit: Int = 6): Result {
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
        // The most common known spelling wins ("bhalo" → ভালো over ভাল); unknown words stay as typed.
        val primary = learned ?: known.firstOrNull() ?: plain
        val completions = words.complete(plain, limit = 3)
        val list = (listOfNotNull(learned, primary, plain) + known + completions).distinct().take(limit)
        return Result(primary, list)
    }
}
