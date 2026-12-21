package io.github.devsahinur.keyboard.bangla

/** Character facts about Bangla script that every engine needs. */
object BanglaText {

    const val HASANTA = '\u09CD'
    const val ZWJ = '\u200D'
    const val ZWNJ = '\u200C'

    private const val BN_ZERO = '\u09E6'

    fun toBanglaDigits(s: String): String = buildString(s.length) {
        for (c in s) append(if (c in '0'..'9') BN_ZERO + (c - '0') else c)
    }

    fun toLatinDigits(s: String): String = buildString(s.length) {
        for (c in s) append(if (c in BN_ZERO..'\u09EF') '0' + (c - BN_ZERO) else c)
    }

    /** ক–হ, ড় ঢ় য়, and ৎ (which takes no vowel sign but joins like one). */
    fun isConsonant(c: Char): Boolean =
        c in '\u0995'..'\u09B9' || c == '\u09DC' || c == '\u09DD' || c == '\u09DF' || c == '\u09CE'

    /** Dependent vowel signs: া ি ী ু ূ ৃ ৄ ে ৈ ো ৌ ৗ. */
    fun isVowelSign(c: Char): Boolean =
        c in '\u09BE'..'\u09C4' || c in '\u09C7'..'\u09CC' || c == '\u09D7'

    fun isIndependentVowel(c: Char): Boolean = c in '\u0985'..'\u0994'

    fun isBangla(c: Char): Boolean = c in '\u0980'..'\u09FF'

    /** Characters that are part of a word, for finding the word before the cursor. */
    fun isWordChar(c: Char): Boolean =
        c.isLetterOrDigit() || isBangla(c) || c == ZWJ || c == ZWNJ || c == '\''

    private val signToVowel = mapOf(
        '\u09BE' to '\u0986', // া → আ
        '\u09BF' to '\u0987', // ি → ই
        '\u09C0' to '\u0988', // ী → ঈ
        '\u09C1' to '\u0989', // ু → উ
        '\u09C2' to '\u098A', // ূ → ঊ
        '\u09C3' to '\u098B', // ৃ → ঋ
        '\u09C7' to '\u098F', // ে → এ
        '\u09C8' to '\u0990', // ৈ → ঐ
        '\u09CB' to '\u0993', // ো → ও
        '\u09CC' to '\u0994', // ৌ → ঔ
        '\u09D7' to '\u0994', // ৗ → ঔ
    )

    /**
     * For fixed layouts (Jatiyo, Probhat, Sohoj): a vowel sign typed where no consonant
     * comes before it cannot attach to anything, so it becomes the full vowel.
     * `ি` at the start of a word gives `ই`; after `ক` it stays `ি` and makes `কি`.
     */
    fun resolveVowelSign(typed: String, before: Char?): String {
        if (typed.length != 1) return typed
        val c = typed[0]
        val vowel = signToVowel[c] ?: return typed
        // A nukta (়) only follows a consonant, so a sign after it attaches too.
        val attaches = before != null && ((isConsonant(before) && before != '\u09CE') || before == '\u09BC')
        return if (attaches) typed else vowel.toString()
    }

    /** The vowel signs offered after a consonant in Sohoj's suggestion strip. */
    val karStrip: List<String> = listOf(
        "\u09BE", "\u09BF", "\u09C0", "\u09C1", "\u09C2", "\u09C7", "\u09C8", "\u09CB", "\u09CC", "\u09C3", "\u09CD",
    )
}
