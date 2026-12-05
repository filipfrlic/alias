package com.filipfrlic.alias.domain.model

import kotlinx.serialization.Serializable

@Serializable data class GameSettings(
    val pointsToWin: Int = 50,
    val roundSeconds: Int = 60,
    val skipPenalty: Boolean = false,
    /** Ticks through the last seconds and a buzzer at time-up, so the whole table hears the clock. */
    val soundOn: Boolean = true,
    /** Where the words come from; see [WordLanguage]. A running game keeps its pool regardless. */
    val wordLanguage: WordLanguage = WordLanguage.HR,
    /** The players' own words (inside jokes, class vocabulary), mixed into the pool. */
    val customWords: List<String> = emptyList(),
    /** Play with [customWords] alone, once there are enough of them. */
    val customWordsOnly: Boolean = false,
)

/** Word as loaded from resources. */
data class Word(val text: String, val category: String)

/** What the setup screen collects. Names may be blank. */
@Serializable data class TeamDraft(
    val id: String,
    val name: String = "",
    val player1: String = "",
    val player2: String = "",
)

@Serializable data class Team(
    val id: String,
    val name: String,
    val player1: String,
    val player2: String,
    val colorIndex: Int,          // 0..7, index into TeamColors
    val emoji: String,            // from TeamEmojis
    val score: Int = 0,
    val turnsPlayed: Int = 0,
    val explainerIsPlayer1: Boolean = true,
) {
    val explainer: String get() = if (explainerIsPlayer1) player1 else player2
    val guesser: String get() = if (explainerIsPlayer1) player2 else player1
}

@Serializable data class RoundWord(val word: String, val correct: Boolean)

@Serializable enum class GamePhase { TURN_INTRO, PLAYING, REVIEW, GAME_OVER }

@Serializable data class GameState(
    val teams: List<Team>,
    val settings: GameSettings,
    val currentTeamIndex: Int,
    val phase: GamePhase,
    val pool: List<String>,        // every word available in this game
    val deck: List<String>,        // remaining, already shuffled; drawn from the front
    val reshuffles: Int,           // how many times the deck was rebuilt
    val seed: Long,
    val currentWord: String?,
    val roundWords: List<RoundWord>,
) {
    val currentTeam: Team get() = teams[currentTeamIndex]
    val roundNumber: Int get() = teams.minOf { it.turnsPlayed } + 1
}

val TeamEmojis: List<String> = listOf("🦊", "🐼", "🦁", "🐸", "🦄", "🐙", "🐯", "🐧")
