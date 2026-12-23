package io.github.devsahinur.keyboard.bangla

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Offline next-word prediction from word-pair and word-triple counts (an n-gram model).
 *
 * The file (`dict/<lang>.ngram`, built by `tools/build_ngram.py`) holds, for each common word,
 * the words that most often follow it, and the same for common pairs of words. Records have a
 * fixed size and are sorted, so a lookup is a binary search straight into the buffer: the model
 * costs little more memory than the file itself and never touches the network.
 *
 * Format (little-endian): "SNG1", u16 version, u8 kBi, u8 kTri, u32 vocab, u32 bigrams,
 * u32 trigrams, u32 vocabBytes; vocab (UTF-8, '\n'-separated, id 0 = sentence start);
 * bigram records (u16 w1, kBi x u16); trigram records (u16 w1, u16 w2, kTri x u16). 0xFFFF = empty.
 */
class NextWordModel(bytes: ByteBuffer) {

    private val buf: ByteBuffer = bytes.duplicate().order(ByteOrder.LITTLE_ENDIAN)
    private val kBi: Int
    private val kTri: Int
    private val bigrams: Int
    private val trigrams: Int
    private val biStart: Int
    private val triStart: Int
    private val vocab: Array<String>
    /** Word ids sorted by their lookup key, for binary search by word. */
    private val byKey: IntArray
    private val keys: Array<String>

    init {
        require(buf.remaining() >= 24 && buf.get(0) == 'S'.code.toByte() && buf.get(3) == '1'.code.toByte()) { "not an n-gram file" }
        kBi = buf.get(6).toInt() and 0xFF
        kTri = buf.get(7).toInt() and 0xFF
        val vocabCount = buf.getInt(8)
        bigrams = buf.getInt(12)
        trigrams = buf.getInt(16)
        val vocabBytes = buf.getInt(20)
        val raw = ByteArray(vocabBytes)
        buf.position(24); buf.get(raw)
        vocab = String(raw, Charsets.UTF_8).trimEnd('\n').split('\n').toTypedArray()
        require(vocab.size == vocabCount) { "vocabulary size mismatch" }
        keys = Array(vocab.size) { key(vocab[it]) }
        byKey = vocab.indices.sortedBy { keys[it] }.toIntArray()
        biStart = 24 + vocabBytes
        triStart = biStart + bigrams * (2 + 2 * kBi)
    }

    val vocabularySize get() = vocab.size

    /**
     * Words likely to come next, best first. [previous] are the words before the cursor (only
     * the last two count); [fromStart] says they begin a sentence, so "<start> word" is used.
     */
    fun predict(previous: List<String>, fromStart: Boolean = false, limit: Int = 16): List<String> {
        val ids = ArrayList<Int>(3)
        if (fromStart && previous.size < 2) ids += START
        previous.takeLast(2).forEach { ids += idOf(it) }
        val out = LinkedHashSet<Int>()
        if (ids.size >= 2) {
            val a = ids[ids.size - 2]
            val b = ids[ids.size - 1]
            if (a >= 0 && b >= 0) trigram(a, b, out)
        }
        ids.lastOrNull()?.takeIf { it >= 0 }?.let { bigram(it, out) }
        return out.asSequence().take(limit).map { vocab[it] }.toList()
    }

    /** True if the model knows [word] (after the same normalisation as lookups). */
    operator fun contains(word: String) = idOf(word) >= 0

    private fun idOf(word: String): Int {
        val k = key(word)
        var lo = 0
        var hi = byKey.size - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val c = keys[byKey[mid]].compareTo(k)
            when {
                c < 0 -> lo = mid + 1
                c > 0 -> hi = mid - 1
                else -> return byKey[mid]
            }
        }
        return -1
    }

    private fun u16(at: Int) = buf.getShort(at).toInt() and 0xFFFF

    private fun bigram(a: Int, out: MutableSet<Int>) {
        val size = 2 + 2 * kBi
        var lo = 0
        var hi = bigrams - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val at = biStart + mid * size
            val k = u16(at)
            when {
                k < a -> lo = mid + 1
                k > a -> hi = mid - 1
                else -> { read(at + 2, kBi, out); return }
            }
        }
    }

    private fun trigram(a: Int, b: Int, out: MutableSet<Int>) {
        val size = 4 + 2 * kTri
        val key = (a shl 16) or b
        var lo = 0
        var hi = trigrams - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val at = triStart + mid * size
            val k = (u16(at) shl 16) or u16(at + 2)
            when {
                k < key -> lo = mid + 1
                k > key -> hi = mid - 1
                else -> { read(at + 4, kTri, out); return }
            }
        }
    }

    private fun read(at: Int, n: Int, out: MutableSet<Int>) {
        for (i in 0 until n) {
            val id = u16(at + 2 * i)
            if (id == EMPTY) return
            if (id != START) out += id
        }
    }

    companion object {
        private const val START = 0
        private const val EMPTY = 0xFFFF

        fun from(bytes: ByteArray) = NextWordModel(ByteBuffer.wrap(bytes))

        /**
         * The form words are compared in: lower case, and Bangla য় ড় ঢ় always written as
         * letter + nukta (both spellings are common), without zero-width joiners.
         */
        fun key(word: String): String {
            val sb = StringBuilder(word.length + 2)
            for (c in word) when (c) {
                '\u09DC' -> sb.append("\u09A1\u09BC")
                '\u09DD' -> sb.append("\u09A2\u09BC")
                '\u09DF' -> sb.append("\u09AF\u09BC")
                '\u200C', '\u200D' -> {}
                else -> sb.append(c.lowercaseChar())
            }
            return sb.toString()
        }
    }
}
