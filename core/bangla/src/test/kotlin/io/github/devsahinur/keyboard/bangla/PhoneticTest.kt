package io.github.devsahinur.keyboard.bangla

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneticTest {

    private fun check(latin: String, bangla: String) = assertEquals(latin, bangla, Phonetic.convert(latin))

    @Test fun vowels() {
        check("ami", "আমি")
        check("a", "আ")
        check("o", "অ")
        check("boi", "বই")
        check("ee", "ঈ")
        check("bhalO", "ভালো")
        check("kOI", "কৈ")
    }

    @Test fun inherentVowel() {
        check("kemon", "কেমন")
        check("kotha", "কথা")
        check("hoyechhe", "হয়েছে")
    }

    @Test fun conjuncts() {
        check("bangla", "বাংলা")
        check("bhasha", "ভাশা")
        check("bhaSha", "ভাষা")
        check("skul", "স্কুল")
        check("kSh", "ক্ষ")
        check("kkhoma", "ক্ষমা")
        check("biggan", "বিজ্ঞান")
        check("bondhu", "বন্ধু")
        check("rakkhosh", "রাক্ষশ")
        check("ongko", "অঙ্ক")
        check("rong", "রং")
        check("kormo", "কর্ম")
    }

    @Test fun folas() {
        check("byakti", "ব্যাক্তি")
        check("swamI", "স্বামী")
        check("rZab", "র‍্যাব")
        check("priyo", "প্রিয়")
    }

    @Test fun caseSensitivity() {
        check("T", "ট")
        check("t", "ত")
        check("Ami", "আমি") // A is not case-sensitive
        check("ut``", "উৎ")
        check("cha^d", "চাঁদ")
    }

    @Test fun digitsAndOther() {
        check("2024", "২০২৪")
        check("ami,", "আমি,")
    }

    @Test fun xAtStart() {
        check("x", "এক্স")
    }

    @Test fun variantsIncludeOriginalFirst() {
        val v = Phonetic.variants("bhalo")
        assertEquals("bhalo", v.first())
        assertTrue("bhalO" in v)
        assertTrue(v.size <= 64)
    }
}
