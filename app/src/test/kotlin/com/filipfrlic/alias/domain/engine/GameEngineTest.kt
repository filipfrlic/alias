package com.filipfrlic.alias.domain.engine

import com.filipfrlic.alias.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {
    private val words = (1..30).map { "w$it" }
    private val drafts = listOf(
        TeamDraft("a", "Lisice", "Ana", "Bruno"),
        TeamDraft("b", "", "", ""),
    )
    private fun start(settings: GameSettings = GameSettings()) =
        GameEngine.startGame(drafts, settings, words, Random(42))

    @Test fun `startGame normalises blank names and assigns colours`() {
        val s = start()
        assertEquals("Lisice", s.teams[0].name)
        assertEquals("Tim 2", s.teams[1].name)
        assertEquals("Igrač 1", s.teams[1].player1)
        assertEquals("Igrač 2", s.teams[1].player2)
        assertEquals(0, s.teams[0].colorIndex); assertEquals(1, s.teams[1].colorIndex)
        assertEquals(TeamEmojis[1], s.teams[1].emoji)
        assertEquals(GamePhase.TURN_INTRO, s.phase)
        assertEquals(0, s.currentTeamIndex)
        assertNull(s.currentWord)
        assertEquals(words.toSet(), s.deck.toSet())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `startGame needs two teams`() { GameEngine.startGame(drafts.take(1), GameSettings(), words, Random(1)) }

    @Test fun `startTurn draws a word and enters PLAYING`() {
        val s = GameEngine.startTurn(start())
        assertEquals(GamePhase.PLAYING, s.phase)
        assertNotNull(s.currentWord)
        assertFalse(s.deck.contains(s.currentWord))
        assertTrue(s.roundWords.isEmpty())
    }

    @Test fun `markWord records and draws next without repeats`() {
        var s = GameEngine.startTurn(start())
        val seen = mutableListOf<String>()
        repeat(10) { seen += s.currentWord!!; s = GameEngine.markWord(s, it % 2 == 0) }
        assertEquals(10, s.roundWords.size)
        assertEquals(seen, s.roundWords.map { it.word })
        assertEquals(5, s.roundWords.count { it.correct })
        assertEquals(seen.size, seen.toSet().size)
        assertFalse(seen.contains(s.currentWord))
    }

    @Test fun `timeUp records current word as skipped and enters REVIEW`() {
        var s = GameEngine.startTurn(start())
        val last = s.currentWord!!
        s = GameEngine.timeUp(s)
        assertEquals(GamePhase.REVIEW, s.phase)
        assertNull(s.currentWord)
        assertEquals(RoundWord(last, false), s.roundWords.last())
    }

    @Test fun `toggleReviewWord flips the flag`() {
        var s = GameEngine.timeUp(GameEngine.markWord(GameEngine.startTurn(start()), true))
        assertTrue(s.roundWords[0].correct)
        s = GameEngine.toggleReviewWord(s, 0)
        assertFalse(s.roundWords[0].correct)
    }

    @Test fun `roundScore ignores skips without penalty and subtracts with penalty`() {
        var s = GameEngine.startTurn(start())
        s = GameEngine.markWord(s, true); s = GameEngine.markWord(s, true); s = GameEngine.markWord(s, false)
        s = GameEngine.timeUp(s) // adds one more skipped
        assertEquals(2, GameEngine.roundScore(s))
        val p = s.copy(settings = s.settings.copy(skipPenalty = true))
        assertEquals(0, GameEngine.roundScore(p))
    }

    @Test fun `applyReview scores, flips explainer, advances team, never below zero`() {
        var s = GameEngine.startTurn(start(GameSettings(skipPenalty = true)))
        s = GameEngine.markWord(s, false); s = GameEngine.timeUp(s)
        s = GameEngine.applyReview(s)
        assertEquals(0, s.teams[0].score)
        assertEquals(1, s.teams[0].turnsPlayed)
        assertFalse(s.teams[0].explainerIsPlayer1)
        assertEquals(1, s.currentTeamIndex)
        assertEquals(GamePhase.TURN_INTRO, s.phase)
        assertTrue(s.roundWords.isEmpty())
    }

    @Test fun `applyReview wraps to first team after last`() {
        var s = start()
        s = GameEngine.applyReview(GameEngine.timeUp(GameEngine.startTurn(s)))
        assertEquals(1, s.roundNumber) // team 1 hasn't played its first turn yet
        s = GameEngine.applyReview(GameEngine.timeUp(GameEngine.startTurn(s)))
        assertEquals(0, s.currentTeamIndex)
        assertEquals(2, s.roundNumber)
    }

    private fun team(id: String, score: Int, turns: Int) =
        Team(id, id, "p1", "p2", 0, "🦊", score, turns)

    @Test fun `isGameOver requires equal turns, target reached, unique leader`() {
        val st = GameSettings(pointsToWin = 10)
        assertFalse(GameEngine.isGameOver(listOf(team("a", 12, 2), team("b", 3, 1)), st))
        assertFalse(GameEngine.isGameOver(listOf(team("a", 9, 2), team("b", 3, 2)), st))
        assertFalse(GameEngine.isGameOver(listOf(team("a", 12, 2), team("b", 12, 2)), st))
        assertTrue(GameEngine.isGameOver(listOf(team("a", 12, 2), team("b", 3, 2)), st))
        assertTrue(GameEngine.isGameOver(listOf(team("a", 5, 1), team("b", 11, 1)), st))
    }

    @Test fun `applyReview sets GAME_OVER and winner`() {
        var s = start(GameSettings(pointsToWin = 1))
        s = GameEngine.applyReview(GameEngine.timeUp(GameEngine.markWord(GameEngine.startTurn(s), true)))
        assertEquals(GamePhase.TURN_INTRO, s.phase) // team b has not played yet
        s = GameEngine.applyReview(GameEngine.timeUp(GameEngine.startTurn(s)))
        assertEquals(GamePhase.GAME_OVER, s.phase)
        assertEquals("a", GameEngine.winner(s)!!.id)
    }

    @Test fun `rematch keeps teams and resets scores`() {
        var s = start(GameSettings(pointsToWin = 1))
        s = GameEngine.applyReview(GameEngine.timeUp(GameEngine.markWord(GameEngine.startTurn(s), true)))
        s = GameEngine.applyReview(GameEngine.timeUp(GameEngine.startTurn(s)))
        val r = GameEngine.rematch(s, Random(7))
        assertEquals(GamePhase.TURN_INTRO, r.phase)
        assertEquals(listOf("Lisice", "Tim 2"), r.teams.map { it.name })
        assertTrue(r.teams.all { it.score == 0 && it.turnsPlayed == 0 && it.explainerIsPlayer1 })
        assertEquals(0, r.currentTeamIndex)
        assertEquals(words.size, r.deck.size)
    }

    @Test fun `same seed gives same deck`() {
        val a = GameEngine.startGame(drafts, GameSettings(), words, Random(5))
        val b = GameEngine.startGame(drafts, GameSettings(), words, Random(5))
        assertEquals(a.deck, b.deck)
    }
}
