package com.filipfrlic.alias.data.words

import com.filipfrlic.alias.domain.model.Word
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Content checks on every shipped word list, per language: big enough to play many games, no
 * duplicates (case-insensitive) across a language's files, every word categorised. Languages are
 * found by file name (`words_<lang>_<part>.json`), so a new list is covered the moment it lands.
 */
class WordListValidationTest {
    private val rawDir = File("src/main/res/raw")

    private fun listsByLanguage(): Map<String, List<File>> {
        assertTrue(
            "Missing raw resources dir: ${rawDir.absolutePath} (unit tests must run with the app module dir as CWD)",
            rawDir.isDirectory,
        )
        return rawDir.listFiles { f -> f.name.matches(Regex("words_[a-z]{2}_[a-z]\\.json")) }!!
            .sortedBy { it.name }
            .groupBy { it.name.substring(6, 8) }
    }

    @Test fun `every word language has a list`() {
        val languages = listsByLanguage().keys
        assertTrue("languages found: $languages", languages.containsAll(listOf("hr", "sr", "sl", "en")))
    }

    @Test fun `every word list satisfies content requirements`() {
        listsByLanguage().forEach { (language, files) ->
            val words: List<Word> = files.flatMap { WordParser.parse(it.readText()) }

            assertTrue("[$language] expected at least 1500 words, got ${words.size}", words.size >= 1500)

            val duplicates = words.map { it.text.trim().lowercase() }
                .groupingBy { it }.eachCount().filterValues { it > 1 }.keys.sorted()
            assertTrue("[$language] case-insensitive duplicates across files: $duplicates", duplicates.isEmpty())

            words.forEach { word ->
                assertTrue("[$language] '${word.text}' has a blank category", word.category.isNotBlank())
            }

            println("[$language] ${words.size} words: ${words.groupingBy { it.category }.eachCount().toSortedMap()}")
        }
    }
}
