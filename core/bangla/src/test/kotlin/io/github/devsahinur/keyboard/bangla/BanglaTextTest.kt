package io.github.devsahinur.keyboard.bangla

import org.junit.Assert.assertEquals
import org.junit.Test

class BanglaTextTest {
    @Test fun digits() {
        assertEquals("১২৩০", BanglaText.toBanglaDigits("1230"))
        assertEquals("1230", BanglaText.toLatinDigits("১২৩০"))
    }

    @Test fun vowelSignAtWordStartBecomesVowel() {
        assertEquals("ই", BanglaText.resolveVowelSign("ি", null))
        assertEquals("ই", BanglaText.resolveVowelSign("ি", ' '))
        assertEquals("ি", BanglaText.resolveVowelSign("ি", 'ক'))
        assertEquals("ি", BanglaText.resolveVowelSign("ি", '\u09BC'))
        assertEquals("আ", BanglaText.resolveVowelSign("া", 'া'))
        assertEquals("ক", BanglaText.resolveVowelSign("ক", null))
    }
}
