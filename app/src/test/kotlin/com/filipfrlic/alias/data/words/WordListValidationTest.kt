package com.filipfrlic.alias.data.words

import com.filipfrlic.alias.domain.model.Word
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WordListValidationTest {
    private val fileNames = listOf("words_hr_a.json", "words_hr_b.json", "words_hr_c.json")
    private val rawDir = File("src/main/res/raw")

    private fun loadAll(): List<Word> = fileNames.flatMap { name ->
        val file = File(rawDir, name)
        assertTrue(
            "Missing word list resource: ${file.absolutePath} (unit tests must run with the app module dir as CWD)",
            file.exists(),
        )
        WordParser.parse(file.readText())
    }

    @Test fun `word lists satisfy content requirements`() {
        val words = loadAll()

        assertTrue("Expected at least 1500 words total, got ${words.size}", words.size >= 1500)

        val normalizedTexts = words.map { it.text.trim().lowercase() }
        val duplicateCounts = normalizedTexts.groupingBy { it }.eachCount().filterValues { it > 1 }
        assertTrue(
            "Found case-insensitive duplicate words across the word list files: ${duplicateCounts.keys.sorted()}",
            duplicateCounts.isEmpty(),
        )

        words.forEach { word ->
            assertTrue(
                "Word '${word.text}' has out-of-range difficulty ${word.difficulty}",
                word.difficulty in 1..3,
            )
            assertTrue("Word '${word.text}' has a blank category", word.category.isNotBlank())
        }

        val countsByDifficulty = words.groupingBy { it.difficulty }.eachCount()
        (1..3).forEach { difficulty ->
            val count = countsByDifficulty[difficulty] ?: 0
            assertTrue(
                "Expected at least 300 words for difficulty $difficulty, got $count",
                count >= 300,
            )
        }

        val countsByCategory = words.groupingBy { it.category }.eachCount().toSortedMap()
        println("Total words: ${words.size}")
        println("Words by difficulty: $countsByDifficulty")
        println("Words by category: $countsByCategory")
    }
}
