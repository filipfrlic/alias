package com.filipfrlic.alias.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WordCardTest {
    @Test fun `a break inside a single word is detected`() {
        assertTrue(breaksInsideWord("organizirati", listOf(11)))
    }

    @Test fun `a break after a space is fine`() {
        // "adventski " | "kalendar": the first line keeps its trailing space.
        assertFalse(breaksInsideWord("adventski kalendar", listOf(10)))
    }

    @Test fun `a break after a hyphen is fine`() {
        assertFalse(breaksInsideWord("gumi-gumi", listOf(5)))
    }

    @Test fun `a single line has no breaks`() {
        assertFalse(breaksInsideWord("pas", emptyList()))
    }

    @Test fun `a break inside the second word of a phrase is detected`() {
        assertTrue(breaksInsideWord("umjetna inteligencija", listOf(8, 18)))
    }
}
