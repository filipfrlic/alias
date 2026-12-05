package com.filipfrlic.alias.domain.engine

import com.filipfrlic.alias.domain.model.GameState
import kotlin.random.Random

object WordDeck {
    /** Shuffles pool with random. */
    fun build(pool: List<String>, random: Random): List<String> = pool.shuffled(random)

    /** Returns (word, stateWithWordRemoved). Rebuilds the deck from pool when empty,
     *  using Random(seed + reshuffles + 1) and excluding words already in roundWords. */
    fun draw(state: GameState): Pair<String, GameState> {
        if (state.deck.isNotEmpty()) {
            val word = state.deck.first()
            return word to state.copy(deck = state.deck.drop(1))
        }
        val excluded = state.roundWords.map { it.word }.toSet()
        val filtered = state.pool.filterNot { it in excluded }
        val source = if (filtered.isEmpty()) state.pool else filtered
        val rebuilt = build(source, Random(state.seed + state.reshuffles + 1))
        val word = rebuilt.first()
        return word to state.copy(deck = rebuilt.drop(1), reshuffles = state.reshuffles + 1)
    }
}
