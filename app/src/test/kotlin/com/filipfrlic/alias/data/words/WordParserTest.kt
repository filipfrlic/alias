package com.filipfrlic.alias.data.words

import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Test

class WordParserTest {
    @Test fun `parses two entries`() {
        val json = """
            [
              {"w": "pas", "c": "životinje", "d": 1},
              {"w": " mačka ", "c": "životinje", "d": 2}
            ]
        """.trimIndent()

        val words = WordParser.parse(json)

        assertEquals(2, words.size)
        assertEquals("pas", words[0].text)
        assertEquals("životinje", words[0].category)
        assertEquals(1, words[0].difficulty)
        assertEquals("mačka", words[1].text)
        assertEquals("životinje", words[1].category)
        assertEquals(2, words[1].difficulty)
    }

    @Test(expected = SerializationException::class)
    fun `rejects malformed json`() {
        WordParser.parse("not json at all")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects blank word text`() {
        WordParser.parse("""[{"w": "   ", "c": "cat", "d": 1}]""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects out of range difficulty`() {
        WordParser.parse("""[{"w": "pas", "c": "cat", "d": 4}]""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects zero difficulty`() {
        WordParser.parse("""[{"w": "pas", "c": "cat", "d": 0}]""")
    }

    @Test fun `ignores unknown keys`() {
        val words = WordParser.parse("""[{"w": "pas", "c": "cat", "d": 1, "extra": "ignored"}]""")
        assertEquals(1, words.size)
    }
}
