package com.filipfrlic.alias.data.words

import android.content.Context
import com.filipfrlic.alias.domain.model.Word
import com.filipfrlic.alias.domain.model.WordLanguage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Source of raw word list JSON strings, one per file. */
interface WordSource {
    fun readAll(): List<String>
}

/** Reads word list JSON from raw resources. The only class allowed to touch [Context]. */
class RawResourceWordSource(
    private val context: Context,
    private val resIds: List<Int>,
) : WordSource {
    override fun readAll(): List<String> = resIds.map { id ->
        context.resources.openRawResource(id).bufferedReader().use { it.readText() }
    }
}

/**
 * Every word list the app ships, per [WordLanguage]. Each language is parsed on first use and then
 * cached; a game in one language never pays for parsing the others.
 */
class WordRepository(private val sources: Map<WordLanguage, WordSource>) {
    private val mutex = Mutex()

    @Volatile
    private var cache: Map<WordLanguage, List<Word>> = emptyMap()

    /** The languages that have a word list, in [WordLanguage] order. */
    val languages: List<WordLanguage> get() = WordLanguage.entries.filter { it in sources }

    /**
     * Loads and caches [language]'s words (distinct by text, case-insensitive; first occurrence
     * wins). A language without a list falls back to the first available one rather than starting
     * a game with no words.
     */
    suspend fun all(language: WordLanguage): List<Word> {
        val resolved = if (language in sources) language else languages.first()
        cache[resolved]?.let { return it }
        return mutex.withLock {
            cache[resolved] ?: sources.getValue(resolved).readAll()
                .flatMap { WordParser.parse(it) }
                .distinctBy { it.text.lowercase() }
                .also { cache = cache + (resolved to it) }
        }
    }

    /** Every word text of [language], in load order. The game shuffles them itself. */
    suspend fun allTexts(language: WordLanguage): List<String> = all(language).map { it.text }
}
