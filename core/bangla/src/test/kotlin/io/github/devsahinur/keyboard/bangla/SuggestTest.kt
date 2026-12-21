package io.github.devsahinur.keyboard.bangla

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestTest {
    private val words = WordList(listOf("আমি", "ভালো", "বাংলা", "বাংলাদেশ", "কেমন", "শুভ"))

    @Test fun prefixCompletion() {
        assertEquals(listOf("বাংলাদেশ"), words.complete("বাংলা"))
        assertEquals(listOf("বাংলা", "বাংলাদেশ"), words.complete("বাং"))
    }

    @Test fun learnedWordsJoinTheList() {
        val w = WordList(listOf("hello"))
        w.learn("helium")
        assertTrue("helium" in w.complete("hel"))
    }

    @Test fun dictionarySpellingGoesFirst() {
        val s = PhoneticSuggester(words, emptyMap())
        val r = s.suggest("bhalo")
        assertEquals("ভালো", r.primary)
        assertTrue("ভাল" in r.candidates)
    }

    @Test fun shubhoFindsSha() {
        val r = PhoneticSuggester(words, emptyMap()).suggest("subho")
        assertEquals("শুভ", r.primary)
    }

    @Test fun previousChoiceWins() {
        val r = PhoneticSuggester(words, mapOf("bhalo" to "ভাল")).suggest("bhalo")
        assertEquals("ভাল", r.primary)
    }

    @Test fun unknownWordStaysPlain() {
        val r = PhoneticSuggester(words, emptyMap()).suggest("rahim")
        assertEquals("রাহিম", r.primary)
    }

    @Test fun completionsOffered() {
        val r = PhoneticSuggester(words, emptyMap()).suggest("bangla")
        assertEquals("বাংলা", r.primary)
        assertTrue("বাংলাদেশ" in r.candidates)
    }
}
