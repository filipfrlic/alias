package com.filipfrlic.alias.domain.engine

import com.filipfrlic.alias.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class WordDeckTest {
    private fun state(deck: List<String>, pool: List<String>, roundWords: List<RoundWord> = emptyList()) = GameState(
        teams = emptyList(), settings = GameSettings(), currentTeamIndex = 0, phase = GamePhase.PLAYING,
        pool = pool, deck = deck, reshuffles = 0, seed = 1L, currentWord = null, roundWords = roundWords,
    )

    @Test fun `build is a permutation`() {
        val pool = (1..50).map { "w$it" }
        val deck = WordDeck.build(pool, Random(3))
        assertEquals(pool.toSet(), deck.toSet()); assertEquals(pool.size, deck.size); assertNotEquals(pool, deck)
    }

    @Test fun `draw takes from the front`() {
        val (w, s) = WordDeck.draw(state(listOf("x", "y"), listOf("x", "y")))
        assertEquals("x", w); assertEquals(listOf("y"), s.deck)
    }

    @Test fun `draw reshuffles when empty and skips words from this round`() {
        val pool = listOf("a", "b", "c")
        val (w, s) = WordDeck.draw(state(emptyList(), pool, listOf(RoundWord("a", true))))
        assertTrue(w == "b" || w == "c")
        assertEquals(1, s.reshuffles)
        assertEquals(1, s.deck.size)
        assertFalse(s.deck.contains("a"))
    }
}
