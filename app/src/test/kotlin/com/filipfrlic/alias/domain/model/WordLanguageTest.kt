package com.filipfrlic.alias.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class WordLanguageTest {
    @Test fun `the country wins over an English phone`() {
        assertEquals(WordLanguage.HR, WordLanguage.guess("HR", "en"))
        assertEquals(WordLanguage.SR, WordLanguage.guess("rs", "en"))
        assertEquals(WordLanguage.SL, WordLanguage.guess("si", "en"))
    }

    @Test fun `Bosnia and Montenegro get the ijekavian list`() {
        assertEquals(WordLanguage.HR, WordLanguage.guess("ba", "bs"))
        assertEquals(WordLanguage.HR, WordLanguage.guess("me", "sr"))
    }

    @Test fun `without a known country the UI language decides`() {
        assertEquals(WordLanguage.HR, WordLanguage.guess("de", "hr"))
        assertEquals(WordLanguage.SR, WordLanguage.guess(null, "sr"))
        assertEquals(WordLanguage.SL, WordLanguage.guess("", "sl"))
    }

    @Test fun `everyone else gets English`() {
        assertEquals(WordLanguage.EN, WordLanguage.guess("us", "en"))
        assertEquals(WordLanguage.EN, WordLanguage.guess(null, null))
    }
}
