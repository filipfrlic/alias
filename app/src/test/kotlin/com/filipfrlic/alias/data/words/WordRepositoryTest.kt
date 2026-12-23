package com.filipfrlic.alias.data.words

import com.filipfrlic.alias.domain.model.WordLanguage
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class WordRepositoryTest {
    private class FakeWordSource(private val jsons: List<String>) : WordSource {
        var readCount = 0
            private set

        override fun readAll(): List<String> {
            readCount++
            return jsons
        }
    }

    // "Pas" (list a) and "pas" (list b) are the same word case-insensitively; "Pas" must win (first file).
    private val jsonA = """[{"w":"Pas","c":"animals"},{"w":"lav","c":"animals"}]"""
    private val jsonB = """[{"w":"pas","c":"animals"},{"w":"tigar","c":"animals"}]"""

    @Test fun `all dedupes case-insensitively keeping first occurrence and caches`() = runTest {
        val source = FakeWordSource(listOf(jsonA, jsonB))
        val repository = WordRepository(mapOf(WordLanguage.HR to source))

        val first = repository.all(WordLanguage.HR)
        val second = repository.all(WordLanguage.HR)

        assertEquals(listOf("Pas", "lav", "tigar"), first.map { it.text })
        assertEquals(first, second)
        assertEquals(1, source.readCount)
    }

    @Test fun `allTexts returns every deduplicated word text`() = runTest {
        val source = FakeWordSource(listOf(jsonA, jsonB))
        val repository = WordRepository(mapOf(WordLanguage.HR to source))

        assertEquals(listOf("Pas", "lav", "tigar"), repository.allTexts(WordLanguage.HR))
    }

    @Test fun `each language reads only its own source`() = runTest {
        val croatian = FakeWordSource(listOf(jsonA))
        val english = FakeWordSource(listOf("""[{"w":"dog","c":"animals"}]"""))
        val repository = WordRepository(mapOf(WordLanguage.HR to croatian, WordLanguage.EN to english))

        assertEquals(listOf("dog"), repository.allTexts(WordLanguage.EN))
        assertEquals(0, croatian.readCount)
        assertEquals(listOf("Pas", "lav"), repository.allTexts(WordLanguage.HR))
        assertEquals(1, english.readCount)
    }

    @Test fun `a language without a list falls back to the first available one`() = runTest {
        val repository = WordRepository(mapOf(WordLanguage.HR to FakeWordSource(listOf(jsonA))))

        assertEquals(listOf("Pas", "lav"), repository.allTexts(WordLanguage.SL))
        assertEquals(listOf(WordLanguage.HR), repository.languages)
    }
}
