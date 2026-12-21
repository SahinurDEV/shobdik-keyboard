package io.github.devsahinur.keyboard.bangla

/**
 * Phonetic Bangla: Latin letters spelled the way a word sounds become Bangla script,
 * following the conventions people know from Avro (ami → আমি, bangla → বাংলা).
 *
 * This is an independent implementation of that typing scheme, not a copy of Avro's code
 * or rule files. How it works:
 *  1. The input is split into tokens, longest match first ("kkh" before "kh" before "k").
 *  2. Tokens are joined with Bangla's rules: a vowel after a consonant becomes its sign
 *     (ka → কা), "o" after a consonant is the built-in vowel and writes nothing,
 *     and two consonants in a row are joined with a hasanta (kt → ক্ত).
 *
 * Letters whose capital means something else are case-sensitive (t ত / T ট);
 * for all others a capital is the same as the small letter.
 */
object Phonetic {

    private enum class Kind { CONSONANT, VOWEL, SIGN, FOLA, OTHER }

    private data class Token(val kind: Kind, val text: String, val sign: String = "")

    /** Letters with a different meaning in capitals. Every other letter is lower-cased first. */
    private const val CASE_SENSITIVE = "oiudgjnrstyzOIUDGJNRSTYZ"

    private val vowels: Map<String, Pair<String, String>> = linkedMapOf(
        "rri" to ("ঋ" to "ৃ"),
        "OI" to ("ঐ" to "ৈ"),
        "OU" to ("ঔ" to "ৌ"),
        "oo" to ("উ" to "ু"),
        "ee" to ("ঈ" to "ী"),
        "o" to ("অ" to ""),
        "O" to ("ও" to "ো"),
        "a" to ("আ" to "া"),
        "i" to ("ই" to "ি"),
        "I" to ("ঈ" to "ী"),
        "u" to ("উ" to "ু"),
        "U" to ("ঊ" to "ূ"),
        "e" to ("এ" to "ে"),
    )

    private val consonants: Map<String, String> = linkedMapOf(
        "kkh" to "ক্ষ", "kSh" to "ক্ষ", "ngkh" to "ঙ্খ", "nggh" to "ঙ্ঘ", "ngk" to "ঙ্ক", "ngg" to "ঙ্গ",
        "chh" to "ছ", "Rh" to "ঢ়", "kh" to "খ", "gh" to "ঘ", "Ng" to "ঙ", "ch" to "চ", "Ch" to "ছ",
        "jh" to "ঝ", "NG" to "ঞ", "Th" to "ঠ", "Dh" to "ঢ", "th" to "থ", "dh" to "ধ", "ph" to "ফ",
        "bh" to "ভ", "sh" to "শ", "Sh" to "ষ", "gg" to "জ্ঞ",
        "k" to "ক", "g" to "গ", "G" to "গ", "c" to "চ", "j" to "জ", "J" to "জ", "T" to "ট", "D" to "ড",
        "N" to "ণ", "t" to "ত", "d" to "দ", "n" to "ন", "p" to "প", "f" to "ফ", "b" to "ব", "v" to "ভ",
        "m" to "ম", "z" to "য", "l" to "ল", "S" to "শ", "s" to "স", "h" to "হ", "R" to "ড়", "r" to "র",
        "q" to "ক", "x" to "ক্স",
    )

    private val signs: Map<String, String> = linkedMapOf(
        "t``" to "ৎ", "ng" to "ং", ":" to "ঃ", "^" to "ঁ",
    )

    private val maxLen = (vowels.keys + consonants.keys + signs.keys).maxOf { it.length }

    /** True for characters that belong to a phonetic word being typed. */
    fun isPhoneticChar(c: Char): Boolean = c in 'a'..'z' || c in 'A'..'Z' || c == '^' || c == '`' || c == ':'

    private fun normalize(input: String): String = buildString(input.length) {
        for (c in input) append(if (c.isLetter() && c !in CASE_SENSITIVE) c.lowercaseChar() else c)
    }

    private fun tokenize(raw: String): List<Token> {
        val s = normalize(raw)
        val out = ArrayList<Token>()
        var i = 0
        while (i < s.length) {
            var matched = false
            for (len in minOf(maxLen, s.length - i) downTo 1) {
                val part = s.substring(i, i + len)
                vowels[part]?.let { (full, sign) -> out += Token(Kind.VOWEL, full, sign); i += len; matched = true }
                    ?: consonants[part]?.let { out += Token(Kind.CONSONANT, it); i += len; matched = true }
                    ?: signs[part]?.let { out += Token(Kind.SIGN, it); i += len; matched = true }
                    ?: when (part) {
                        // y, w and Z change shape after a consonant; decided in join().
                        "y", "Y" -> { out += Token(Kind.FOLA, "y"); i += len; true }
                        "w" -> { out += Token(Kind.FOLA, "w"); i += len; true }
                        "Z" -> { out += Token(Kind.FOLA, "Z"); i += len; true }
                        else -> null
                    }?.let { matched = true }
                if (matched) break
            }
            if (!matched) {
                val c = s[i]
                out += Token(Kind.OTHER, if (c in '0'..'9') BanglaText.toBanglaDigits(c.toString()) else c.toString())
                i++
            }
        }
        return out
    }

    /** Turns one phonetic word (or any text) into Bangla. */
    fun convert(raw: String): String {
        val tokens = tokenize(raw)
        val sb = StringBuilder()
        var prev: Kind? = null
        var lastConsonant = ""
        for ((idx, t) in tokens.withIndex()) {
            val next = tokens.getOrNull(idx + 1)
            when (t.kind) {
                Kind.CONSONANT -> {
                    if (prev == Kind.CONSONANT) sb.append(BanglaText.HASANTA)
                    // x at the start of a word reads "ex": xray → এক্সরে.
                    if (t.text == "ক্স" && prev == null) sb.append("এ")
                    sb.append(t.text)
                    lastConsonant = t.text
                    prev = Kind.CONSONANT
                }
                Kind.VOWEL -> {
                    if (prev == Kind.CONSONANT || prev == Kind.FOLA) sb.append(t.sign)
                    else sb.append(t.text)
                    prev = Kind.VOWEL
                }
                Kind.SIGN -> { sb.append(t.text); prev = Kind.SIGN }
                Kind.FOLA -> when (t.text) {
                    "y" -> if (prev == Kind.CONSONANT) { sb.append("্য"); prev = Kind.FOLA }
                    else { sb.append("য়"); prev = Kind.CONSONANT }
                    "Z" -> if (prev == Kind.CONSONANT) {
                        // র + য-ফলা needs a joiner so it shows as র‍্য, not a reph.
                        if (lastConsonant == "র") sb.append('\u200D')
                        sb.append("্য"); prev = Kind.FOLA
                    } else { sb.append("য"); prev = Kind.CONSONANT }
                    "w" -> if (prev == Kind.CONSONANT) { sb.append("্ব"); prev = Kind.FOLA }
                    else if (next?.kind == Kind.VOWEL) { sb.append("ওয়"); prev = Kind.CONSONANT }
                    else { sb.append("ও"); prev = Kind.VOWEL }
                }
                Kind.OTHER -> { sb.append(t.text); prev = Kind.OTHER }
            }
        }
        return sb.toString()
    }

    /**
     * Other spellings of the same input, for finding dictionary words the user meant:
     * "s" may be শ or ষ, "t" may be ট, a final "o" may be ো, and so on.
     * At most [limit] variants, the input itself first.
     */
    fun variants(raw: String, limit: Int = 64): List<String> {
        val swaps = mapOf(
            's' to listOf("S", "Sh"), 'n' to listOf("N"), 't' to listOf("T"), 'd' to listOf("D"),
            'j' to listOf("z"), 'z' to listOf("j"), 'i' to listOf("I"), 'u' to listOf("U"), 'r' to listOf("R"),
            'o' to listOf("O"),
        )
        val results = linkedSetOf(raw)
        var frontier = listOf(raw)
        repeat(2) { // up to two changes per word keeps this small and fast
            val nextFrontier = ArrayList<String>()
            for (w in frontier) for (i in w.indices) {
                val c = w[i]
                val opts = swaps[c] ?: continue
                // Do not split digraphs like "sh", "th", "kh": only swap a letter not followed by h.
                if (w.getOrNull(i + 1) == 'h' && c != 'o') continue
                for (o in opts) {
                    val v = w.substring(0, i) + o + w.substring(i + 1)
                    if (results.add(v)) nextFrontier += v
                    if (results.size >= limit) return results.toList()
                }
            }
            frontier = nextFrontier
        }
        return results.toList()
    }
}
