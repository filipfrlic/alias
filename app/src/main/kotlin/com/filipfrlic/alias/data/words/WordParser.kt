package com.filipfrlic.alias.data.words

import com.filipfrlic.alias.domain.model.Word
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/** Parses the raw `[{"w": ..., "c": ..., "d": ...}]` word list JSON format. */
object WordParser {
    @Serializable
    private data class WordDto(val w: String, val c: String, val d: Int)

    private val format = Json { ignoreUnknownKeys = true }

    fun parse(json: String): List<Word> {
        val dtos = format.decodeFromString<List<WordDto>>(json)
        return dtos.map { dto ->
            val text = dto.w.trim()
            require(text.isNotBlank()) { "Word text must not be blank" }
            require(dto.d in 1..3) { "Word difficulty must be in 1..3, was ${dto.d} for '$text'" }
            Word(text = text, category = dto.c, difficulty = dto.d)
        }
    }
}
