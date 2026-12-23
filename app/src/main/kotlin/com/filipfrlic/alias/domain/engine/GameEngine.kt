package com.filipfrlic.alias.domain.engine

import com.filipfrlic.alias.domain.model.GamePhase
import com.filipfrlic.alias.domain.model.GameSettings
import com.filipfrlic.alias.domain.model.GameState
import com.filipfrlic.alias.domain.model.RoundWord
import com.filipfrlic.alias.domain.model.Team
import com.filipfrlic.alias.domain.model.TeamDraft
import com.filipfrlic.alias.domain.model.TeamEmojis
import kotlin.random.Random

object GameEngine {
    /** Requires teams.size >= 2 and words non-empty, else IllegalArgumentException.
     *  Blank team name -> "Tim N" (1-based). Blank player -> "Igrač 1" / "Igrač 2". A last resort:
     *  the setup screen already fills blanks in the UI language before calling this.
     *  colorIndex = index % 8, emoji = TeamEmojis[index % 8]. Phase TURN_INTRO, team 0. */
    fun startGame(drafts: List<TeamDraft>, settings: GameSettings, words: List<String>, random: Random): GameState {
        require(drafts.size >= 2) { "startGame requires at least two teams" }
        require(words.isNotEmpty()) { "startGame requires a non-empty word list" }

        val teams = drafts.mapIndexed { index, draft ->
            Team(
                id = draft.id,
                name = draft.name.ifBlank { "Tim ${index + 1}" },
                player1 = draft.player1.ifBlank { "Igrač 1" },
                player2 = draft.player2.ifBlank { "Igrač 2" },
                colorIndex = index % 8,
                emoji = TeamEmojis[index % 8],
            )
        }

        val seed = random.nextLong()
        val deck = WordDeck.build(words, random)

        return GameState(
            teams = teams,
            settings = settings,
            currentTeamIndex = 0,
            phase = GamePhase.TURN_INTRO,
            pool = words,
            deck = deck,
            reshuffles = 0,
            seed = seed,
            currentWord = null,
            roundWords = emptyList(),
        )
    }

    /** TURN_INTRO -> PLAYING with roundWords empty and a drawn currentWord. */
    fun startTurn(state: GameState): GameState {
        check(state.phase == GamePhase.TURN_INTRO) { "startTurn requires TURN_INTRO phase" }
        val (word, drawn) = WordDeck.draw(state)
        return drawn.copy(phase = GamePhase.PLAYING, currentWord = word, roundWords = emptyList())
    }

    /** Records currentWord with the flag, draws the next word. Only valid in PLAYING. */
    fun markWord(state: GameState, correct: Boolean): GameState {
        check(state.phase == GamePhase.PLAYING) { "markWord requires PLAYING phase" }
        val word = checkNotNull(state.currentWord)
        val recorded = state.copy(roundWords = state.roundWords + RoundWord(word, correct))
        val (nextWord, drawn) = WordDeck.draw(recorded)
        return drawn.copy(currentWord = nextWord)
    }

    /** Records currentWord as correct=false, currentWord=null, phase REVIEW. */
    fun timeUp(state: GameState): GameState {
        check(state.phase == GamePhase.PLAYING) { "timeUp requires PLAYING phase" }
        val word = checkNotNull(state.currentWord)
        return state.copy(
            roundWords = state.roundWords + RoundWord(word, false),
            currentWord = null,
            phase = GamePhase.REVIEW,
        )
    }

    fun toggleReviewWord(state: GameState, index: Int): GameState {
        val updated = state.roundWords.mapIndexed { i, w -> if (i == index) w.copy(correct = !w.correct) else w }
        return state.copy(roundWords = updated)
    }

    /** correct count minus (skipped count if skipPenalty). */
    fun roundScore(state: GameState): Int {
        val correct = state.roundWords.count { it.correct }
        val skipped = state.roundWords.count { !it.correct }
        return if (state.settings.skipPenalty) correct - skipped else correct
    }

    /** Applies roundScore to current team (score floor 0), turnsPlayed+1, flips explainer,
     *  clears roundWords, moves to next team, sets phase GAME_OVER when isGameOver else TURN_INTRO. */
    fun applyReview(state: GameState): GameState {
        check(state.phase == GamePhase.REVIEW) { "applyReview requires REVIEW phase" }
        val score = roundScore(state)
        val current = state.currentTeam
        val updatedTeam = current.copy(
            score = maxOf(0, current.score + score),
            turnsPlayed = current.turnsPlayed + 1,
            explainerIsPlayer1 = !current.explainerIsPlayer1,
        )
        val teams = state.teams.mapIndexed { i, t -> if (i == state.currentTeamIndex) updatedTeam else t }
        val nextIndex = (state.currentTeamIndex + 1) % teams.size
        val phase = if (isGameOver(teams, state.settings)) GamePhase.GAME_OVER else GamePhase.TURN_INTRO
        return state.copy(
            teams = teams,
            currentTeamIndex = nextIndex,
            roundWords = emptyList(),
            phase = phase,
        )
    }

    /** All teams same turnsPlayed AND max score >= pointsToWin AND exactly one team has max. */
    fun isGameOver(teams: List<Team>, settings: GameSettings): Boolean {
        if (teams.isEmpty()) return false
        val sameTurns = teams.all { it.turnsPlayed == teams[0].turnsPlayed }
        val maxScore = teams.maxOf { it.score }
        val leaders = teams.count { it.score == maxScore }
        return sameTurns && maxScore >= settings.pointsToWin && leaders == 1
    }

    /** Team with highest score; null if teams empty. Ties -> first in list (only used when GAME_OVER). */
    fun winner(state: GameState): Team? {
        if (state.teams.isEmpty()) return null
        val maxScore = state.teams.maxOf { it.score }
        return state.teams.first { it.score == maxScore }
    }

    /** Same teams with score 0, turnsPlayed 0, explainer player1; new deck; phase TURN_INTRO team 0. */
    fun rematch(state: GameState, random: Random): GameState {
        val resetTeams = state.teams.map { it.copy(score = 0, turnsPlayed = 0, explainerIsPlayer1 = true) }
        val seed = random.nextLong()
        val deck = WordDeck.build(state.pool, random)
        return state.copy(
            teams = resetTeams,
            currentTeamIndex = 0,
            phase = GamePhase.TURN_INTRO,
            deck = deck,
            reshuffles = 0,
            seed = seed,
            currentWord = null,
            roundWords = emptyList(),
        )
    }
}
