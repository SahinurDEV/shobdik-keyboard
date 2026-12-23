package io.github.devsahinur.keyboard.bangla

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class NextWordModelTest {

    /** Writes a model the way tools/build_ngram.py does. */
    private fun model(vocab: List<String>, bi: Map<Int, List<Int>>, tri: Map<Pair<Int, Int>, List<Int>>, kBi: Int = 4, kTri: Int = 2): NextWordModel {
        var vb = vocab.joinToString("\n").toByteArray()
        if (vb.size % 2 == 1) vb += '\n'.code.toByte()
        val size = 24 + vb.size + bi.size * (2 + 2 * kBi) + tri.size * (4 + 2 * kTri)
        val b = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
        b.put("SNG1".toByteArray()).putShort(1).put(kBi.toByte()).put(kTri.toByte())
        b.putInt(vocab.size).putInt(bi.size).putInt(tri.size).putInt(vb.size).put(vb)
        for ((a, n) in bi.toSortedMap()) { b.putShort(a.toShort()); (0 until kBi).forEach { b.putShort((n.getOrNull(it) ?: 0xFFFF).toShort()) } }
        for ((k, n) in tri.entries.sortedBy { it.key.first * 65536 + it.key.second }) {
            b.putShort(k.first.toShort()).putShort(k.second.toShort())
            (0 until kTri).forEach { b.putShort((n.getOrNull(it) ?: 0xFFFF).toShort()) }
        }
        b.flip()
        return NextWordModel(b)
    }

    // ids:          0      1    2      3      4       5      6
    private val v = listOf("<s>", "I", "am", "fine", "going", "home", "not")
    private val m = model(
        v,
        bi = mapOf(0 to listOf(1), 1 to listOf(2), 2 to listOf(6, 4, 3)),
        tri = mapOf((1 to 2) to listOf(3, 4)),
    )

    @Test fun bigramAfterAWord() = assertEquals(listOf("not", "going", "fine"), m.predict(listOf("am")))

    @Test fun trigramComesFirstThenBigram() =
        assertEquals(listOf("fine", "going", "not"), m.predict(listOf("I", "am")))

    @Test fun lookupIgnoresCase() = assertEquals(listOf("am"), m.predict(listOf("i")))

    @Test fun sentenceStart() = assertEquals(listOf("I"), m.predict(emptyList(), fromStart = true))

    @Test fun unknownWordsGiveNothing() = assertTrue(m.predict(listOf("zebra")).isEmpty())

    @Test fun banglaSpellingsMatch() {
        val bn = model(listOf("<s>", "আমি", "য\u09BCে"), bi = mapOf(1 to listOf(2)), tri = emptyMap())
        // Precomposed য় (U+09DF) and য + nukta are the same word.
        assertTrue("\u09DFে" in bn)
        assertFalse("নেই" in bn)
        assertEquals(listOf("য\u09BCে"), bn.predict(listOf("আমি")))
    }
}

class PhoneticContextTest {
    @Test fun contextPicksAmongKnownSpellings() {
        val words = WordList(listOf("কথা", "কোথা"))
        val s = PhoneticSuggester(words, emptyMap())
        // Without context the commoner spelling wins; with context the one that fits.
        assertEquals("কথা", s.suggest("kotha").primary)
        assertEquals("কোথা", s.suggest("kotha", context = listOf("কোথা")).primary)
    }

    @Test fun earlierChoiceStillWins() {
        val s = PhoneticSuggester(WordList(listOf("কথা", "কোথা")), mapOf("kotha" to "কথা"))
        assertEquals("কথা", s.suggest("kotha", context = listOf("কোথা")).primary)
    }
}
