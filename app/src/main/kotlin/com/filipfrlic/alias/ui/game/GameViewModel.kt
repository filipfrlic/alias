package com.filipfrlic.alias.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.filipfrlic.alias.data.game.GameStateRepository
import com.filipfrlic.alias.data.settings.SettingsRepository
import com.filipfrlic.alias.data.words.WordRepository
import com.filipfrlic.alias.domain.engine.GameEngine
import com.filipfrlic.alias.domain.engine.countdownFlow
import com.filipfrlic.alias.domain.model.GamePhase
import com.filipfrlic.alias.domain.model.GameState
import com.filipfrlic.alias.domain.model.TeamDraft
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.random.Random

/** How long each of the "3, 2, 1" pre-round numbers stays on screen. */
private const val DEFAULT_PRE_COUNTDOWN_STEP_MILLIS = 700L

/**
 * Owns the single in-flight game. Every state change is mirrored to [GameStateRepository] so the
 * game survives process death; reaching [GamePhase.GAME_OVER] clears it instead of saving, because
 * a finished match must not be offered as "resume".
 *
 * This view model holds no Android dependencies beyond [ViewModel] itself, so it is exercised
 * directly from JVM unit tests. [preCountdownStepMillis] is injected for the same reason.
 */
class GameViewModel(
    private val wordRepo: WordRepository,
    private val settingsRepo: SettingsRepository,
    private val gameRepo: GameStateRepository,
    private val random: Random,
    private val preCountdownStepMillis: Long = DEFAULT_PRE_COUNTDOWN_STEP_MILLIS,
) : ViewModel() {

    private val _state = MutableStateFlow<GameState?>(null)
    val state: StateFlow<GameState?> = _state.asStateFlow()

    private val _secondsLeft = MutableStateFlow(0)
    val secondsLeft: StateFlow<Int> = _secondsLeft.asStateFlow()

    /** 3, then 2, then 1, then null once the round is actually running. */
    private val _preCountdown = MutableStateFlow<Int?>(null)
    val preCountdown: StateFlow<Int?> = _preCountdown.asStateFlow()

    /** The pre-countdown plus round timer of the current turn; cancelled when a turn restarts. */
    private var turnJob: Job? = null

    /** Reads the persisted settings, loads the matching word pool and starts a fresh game. */
    suspend fun newGame(drafts: List<TeamDraft>) {
        val settings = settingsRepo.settings.first()
        val words = wordRepo.forDifficulty(settings.difficulty)
        val started = GameEngine.startGame(drafts, settings, words, random)
        _secondsLeft.value = settings.roundSeconds
        _preCountdown.value = null
        _state.value = started
        gameRepo.save(started)
    }

    /**
     * Restores the saved game, returning false when there is none. A round that was interrupted
     * mid-play cannot be resumed fairly (the clock and the words already shown are gone), so a
     * saved [GamePhase.PLAYING] state is rewound to the turn intro it started from.
     */
    suspend fun resume(): Boolean {
        val saved = gameRepo.saved.first() ?: return false
        val restored = if (saved.phase == GamePhase.PLAYING) {
            saved.copy(phase = GamePhase.TURN_INTRO, roundWords = emptyList(), currentWord = null)
        } else {
            saved
        }
        _secondsLeft.value = restored.settings.roundSeconds
        _preCountdown.value = null
        _state.value = restored
        return true
    }

    /**
     * Runs the "3, 2, 1" lead-in, then starts the round and drives [secondsLeft] down to 0, at
     * which point the turn ends in [GamePhase.REVIEW]. Restarting cancels any turn already running.
     */
    fun beginTurn() {
        val current = _state.value ?: return
        if (current.phase != GamePhase.TURN_INTRO) return
        turnJob?.cancel()
        _secondsLeft.value = current.settings.roundSeconds
        turnJob = viewModelScope.launch {
            for (number in 3 downTo 1) {
                _preCountdown.value = number
                delay(preCountdownStepMillis)
            }
            _preCountdown.value = null

            val playing = GameEngine.startTurn(_state.value ?: return@launch)
            _state.value = playing
            gameRepo.save(playing)

            countdownFlow(playing.settings.roundSeconds).collect { seconds ->
                _secondsLeft.value = seconds
                if (seconds == 0) {
                    val finished = GameEngine.timeUp(_state.value ?: return@collect)
                    _state.value = finished
                    gameRepo.save(finished)
                }
            }
        }
    }

    /** Scores the word on screen and draws the next one. */
    fun markWord(correct: Boolean) {
        viewModelScope.launch {
            val current = _state.value ?: return@launch
            if (current.phase != GamePhase.PLAYING) return@launch
            val updated = GameEngine.markWord(current, correct)
            _state.value = updated
            gameRepo.save(updated)
        }
    }

    /** Corrects a single word on the review screen. */
    fun toggleReviewWord(index: Int) {
        viewModelScope.launch {
            val current = _state.value ?: return@launch
            if (index !in current.roundWords.indices) return@launch
            val updated = GameEngine.toggleReviewWord(current, index)
            _state.value = updated
            gameRepo.save(updated)
        }
    }

    /** Commits the reviewed round and hands over to the next team, or ends the match. */
    fun continueAfterReview() {
        viewModelScope.launch {
            val current = _state.value ?: return@launch
            if (current.phase != GamePhase.REVIEW) return@launch
            val updated = GameEngine.applyReview(current)
            _secondsLeft.value = updated.settings.roundSeconds
            _state.value = updated
            if (updated.phase == GamePhase.GAME_OVER) gameRepo.clear() else gameRepo.save(updated)
        }
    }

    /** Replays with the same teams, scores reset and a freshly shuffled deck. */
    fun rematch() {
        viewModelScope.launch {
            val current = _state.value ?: return@launch
            val next = GameEngine.rematch(current, random)
            _secondsLeft.value = next.settings.roundSeconds
            _preCountdown.value = null
            _state.value = next
            gameRepo.save(next)
        }
    }

    /** Throws the game away: no saved state is left behind to resume. */
    fun abandon() {
        turnJob?.cancel()
        turnJob = null
        _preCountdown.value = null
        _secondsLeft.value = 0
        viewModelScope.launch {
            _state.value = null
            gameRepo.clear()
        }
    }
}
