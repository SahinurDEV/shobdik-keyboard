package io.github.devsahinur.keyboard.bangla

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

class AutoCorrectTest {
    private val words = WordList(listOf("the", "you", "and", "have", "hello", "with", "would", "there"))

    @Test fun fixesOneEdit() {
        assertEquals("the", AutoCorrect.correct("teh", words))
        assertEquals("hello", AutoCorrect.correct("helo", words))
        assertEquals("with", AutoCorrect.correct("wiht", words))
        assertEquals("Would", AutoCorrect.correct("Woudl", words))
    }

    @Test fun leavesRealWordsAndOddInputAlone() {
        assertNull(AutoCorrect.correct("hello", words))
        assertNull(AutoCorrect.correct("xyzzy", words))
        assertNull(AutoCorrect.correct("NASA", words))
        assertNull(AutoCorrect.correct("ab", words))
    }

    @Test fun respectsBlocklist() {
        assertNull(AutoCorrect.correct("teh", words) { it != "the" })
    }

    private val withApostrophes = WordList(listOf("I", "the", "it's", "its", "we'll", "well", "I'm", "don't", "can't"))

    @Test fun addsMissingApostrophes() {
        assertEquals("I", AutoCorrect.correct("i", withApostrophes))
        assertEquals("don't", AutoCorrect.correct("dont", withApostrophes))
        assertEquals("Can't", AutoCorrect.correct("Cant", withApostrophes))
        assertEquals("I'm", AutoCorrect.correct("im", withApostrophes))
    }

    @Test fun keepsRealWordsThatLookLikeContractions() {
        assertNull(AutoCorrect.correct("its", withApostrophes))
        assertNull(AutoCorrect.correct("well", withApostrophes))
    }
}
