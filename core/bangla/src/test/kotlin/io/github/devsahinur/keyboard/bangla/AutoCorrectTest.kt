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
}
