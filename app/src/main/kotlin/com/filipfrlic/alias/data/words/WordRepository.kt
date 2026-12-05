package com.filipfrlic.alias.data.words

import android.content.Context
import com.filipfrlic.alias.domain.model.Word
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

class WordRepository(private val source: WordSource) {
    private val mutex = Mutex()

    @Volatile
    private var cache: List<Word>? = null

    /** Loads and caches all words (distinct by text, case-insensitive; first occurrence wins). */
    suspend fun all(): List<Word> {
        cache?.let { return it }
        return mutex.withLock {
            cache ?: source.readAll()
                .flatMap { WordParser.parse(it) }
                .distinctBy { it.text.lowercase() }
                .also { cache = it }
        }
    }

    /** Every word text, in load order. The game shuffles them itself. */
    suspend fun allTexts(): List<String> = all().map { it.text }
}
