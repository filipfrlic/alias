package com.filipfrlic.alias.domain.engine

/** Fewest own words that make a game on their own; below this they are only mixed in. */
const val MIN_CUSTOM_WORDS_ONLY = 10

/** Longest accepted entry: a short phrase, not a sentence. */
const val MAX_CUSTOM_WORD_LENGTH = 40

/** Upper bound on the list, so a pasted novel cannot bloat every saved game. */
const val MAX_CUSTOM_WORDS = 1000

/**
 * The player's own words from free text: one per line (commas and semicolons also split, since
 * people paste lists from chats), trimmed, inner whitespace collapsed, blanks and over-long entries
 * dropped, case-insensitive duplicates removed keeping the first.
 */
fun parseCustomWords(text: String): List<String> =
    text.split('\n', ',', ';')
        .map { it.trim().replace(Regex("\\s+"), " ") }
        .filter { it.isNotEmpty() && it.length <= MAX_CUSTOM_WORD_LENGTH }
        .distinctBy { it.lowercase() }
        .take(MAX_CUSTOM_WORDS)

/**
 * The words a game draws from. Own words are mixed into the built-in list, or used alone when the
 * player asked for that and there are enough of them to play ([MIN_CUSTOM_WORDS_ONLY]).
 */
fun buildWordPool(builtIn: List<String>, custom: List<String>, customOnly: Boolean): List<String> =
    if (customOnly && custom.size >= MIN_CUSTOM_WORDS_ONLY) {
        custom
    } else {
        (builtIn + custom).distinctBy { it.lowercase() }
    }
