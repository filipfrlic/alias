package com.filipfrlic.alias.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class CustomWordsTest {
    @Test fun `lines, commas and semicolons all split and whitespace is tidied`() {
        assertEquals(
            listOf("teta Marija", "Jarun", "Vis", "fotosinteza"),
            parseCustomWords("  teta   Marija \nJarun, Vis;\n\n fotosinteza "),
        )
    }

    @Test fun `duplicates are dropped case-insensitively keeping the first`() {
        assertEquals(listOf("Jarun", "Vis"), parseCustomWords("Jarun\njarun\nVis\nJARUN"))
    }

    @Test fun `over-long entries are dropped and the list is capped`() {
        val long = "x".repeat(MAX_CUSTOM_WORD_LENGTH + 1)
        assertEquals(listOf("ok"), parseCustomWords("$long\nok"))
        val many = (1..MAX_CUSTOM_WORDS + 50).joinToString("\n") { "w$it" }
        assertEquals(MAX_CUSTOM_WORDS, parseCustomWords(many).size)
    }

    @Test fun `own words are mixed into the built-in list without duplicates`() {
        assertEquals(listOf("pas", "mačka", "Jarun"), buildWordPool(listOf("pas", "mačka"), listOf("Pas", "Jarun"), false))
    }

    @Test fun `own words alone only once there are enough`() {
        val few = (1 until MIN_CUSTOM_WORDS_ONLY).map { "w$it" }
        assertEquals(listOf("pas") + few, buildWordPool(listOf("pas"), few, customOnly = true))
        val enough = (1..MIN_CUSTOM_WORDS_ONLY).map { "w$it" }
        assertEquals(enough, buildWordPool(listOf("pas"), enough, customOnly = true))
    }
}
