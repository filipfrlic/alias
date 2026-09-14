package com.filipfrlic.alias.data.words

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
        val repository = WordRepository(source)

        val first = repository.all()
        val second = repository.all()

        assertEquals(listOf("Pas", "lav", "tigar"), first.map { it.text })
        assertEquals(first, second)
        assertEquals(1, source.readCount)
    }

    @Test fun `allTexts returns every deduplicated word text`() = runTest {
        val source = FakeWordSource(listOf(jsonA, jsonB))
        val repository = WordRepository(source)

        assertEquals(listOf("Pas", "lav", "tigar"), repository.allTexts())
    }
}
