package com.filipfrlic.alias.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.filipfrlic.alias.data.game.GameStateRepository
import com.filipfrlic.alias.data.settings.SettingsRepository
import com.filipfrlic.alias.data.usage.UsageRepository
import com.filipfrlic.alias.data.words.WordRepository
import com.filipfrlic.alias.domain.engine.GameEngine
import com.filipfrlic.alias.domain.engine.buildWordPool
import com.filipfrlic.alias.domain.engine.countdownFlow
import com.filipfrlic.alias.domain.model.GamePhase
import com.filipfrlic.alias.domain.model.GameState
import com.filipfrlic.alias.domain.model.TeamDraft
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** How long each of the "3, 2, 1" pre-round numbers stays on screen. */
private const val DEFAULT_PRE_COUNTDOWN_STEP_MILLIS = 700L

/**
 * Finished-match counts at which the player is asked for a Play rating: not after the first game
 * (they may only be trying it), then a few times as they keep coming back. Play applies its own
 * quota on top and may silently show nothing.
 */
private val REVIEW_PROMPT_AT = setOf(2, 5, 12, 30)

/** Closing seconds of a round that tick audibly (the play screen ticks the same ones by haptics). */
private const val URGENT_SECONDS = 5

/**
 * Owns the single in-flight game. Every state change is mirrored to [GameStateRepository] so the
 * game survives process death; reaching [GamePhase.GAME_OVER] clears it instead of saving, because
 * a finished match must not be offered as "resume".
 *
 * This view model holds no Android dependencies beyond [ViewModel] itself, so it is exercised
 * directly from JVM unit tests. [preCountdownStepMillis] and [defaultDispatcher] are injected for
 * the same reason.
 */
class GameViewModel(
    private val wordRepo: WordRepository,
    private val settingsRepo: SettingsRepository,
    private val gameRepo: GameStateRepository,
    private val usageRepo: UsageRepository,
    private val random: Random,
    private val sounds: RoundSounds = RoundSounds.None,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val preCountdownStepMillis: Long = DEFAULT_PRE_COUNTDOWN_STEP_MILLIS,
) : ViewModel() {

    private val _state = MutableStateFlow<GameState?>(null)
    val state: StateFlow<GameState?> = _state.asStateFlow()

    private val _secondsLeft = MutableStateFlow(0)
    val secondsLeft: StateFlow<Int> = _secondsLeft.asStateFlow()

    /** 3, then 2, then 1, then null once the round is actually running. */
    private val _preCountdown = MutableStateFlow<Int?>(null)
    val preCountdown: StateFlow<Int?> = _preCountdown.asStateFlow()

    private val _askForReview = MutableStateFlow(false)

    /**
     * True once a match has just ended at one of the [REVIEW_PROMPT_AT] milestones. The game-over
     * screen launches Play's in-app review and then calls [reviewPromptHandled].
     */
    val askForReview: StateFlow<Boolean> = _askForReview.asStateFlow()

    fun reviewPromptHandled() {
        _askForReview.value = false
    }

    /** The pre-countdown plus round timer of the current turn; see [cancelTurn]. */
    private var turnJob: Job? = null

    /**
     * Stops the running turn, if any. Every entry point that replaces or discards the game must
     * call this first: a surviving timer would later hand a state from the *previous* game to
     * [GameEngine.timeUp], whose phase check would then throw.
     */
    private fun cancelTurn() {
        turnJob?.cancel()
        turnJob = null
        _preCountdown.value = null
    }

    /**
     * Read-modify-writes [_state] through [updateAndGet] so the new state can never be derived
     * from a stale read, applying [transform] only while the game is in [phase]. Returns null when
     * the guard rejected the call, which is how callers know not to persist anything.
     */
    private fun mutateInPhase(phase: GamePhase, transform: (GameState) -> GameState): GameState? {
        if (_state.value?.phase != phase) return null
        return _state.updateAndGet { current ->
            if (current?.phase == phase) transform(current) else current
        }
    }

    /** Reads the persisted settings, loads the full word pool and starts a fresh game. */
    suspend fun newGame(drafts: List<TeamDraft>) {
        cancelTurn()
        val settings = settingsRepo.settings.first()
        // Parsing the full word list is CPU work, so keep it off the main thread.
        val builtIn = withContext(defaultDispatcher) { wordRepo.allTexts(settings.wordLanguage) }
        val words = buildWordPool(builtIn, settings.customWords, settings.customWordsOnly)
        val started = GameEngine.startGame(drafts, settings, words, random)
        _secondsLeft.value = settings.roundSeconds
        _state.value = started
        gameRepo.save(started)
    }

    /**
     * Restores the saved game, returning false when there is none. A round that was interrupted
     * mid-play cannot be resumed fairly (the clock and the words already shown are gone), so a
     * saved [GamePhase.PLAYING] state is rewound to the turn intro it started from.
     */
    suspend fun resume(): Boolean {
        cancelTurn()
        val saved = gameRepo.saved.first() ?: return false
        val restored = if (saved.phase == GamePhase.PLAYING) {
            saved.copy(phase = GamePhase.TURN_INTRO, roundWords = emptyList(), currentWord = null)
        } else {
            saved
        }
        _secondsLeft.value = restored.settings.roundSeconds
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
        cancelTurn()
        _secondsLeft.value = current.settings.roundSeconds
        turnJob = viewModelScope.launch {
            for (number in 3 downTo 1) {
                _preCountdown.value = number
                delay(preCountdownStepMillis)
            }
            _preCountdown.value = null

            val playing = mutateInPhase(GamePhase.TURN_INTRO) { GameEngine.startTurn(it) } ?: return@launch
            gameRepo.save(playing)

            val soundOn = playing.settings.soundOn
            countdownFlow(playing.settings.roundSeconds).collect { seconds ->
                _secondsLeft.value = seconds
                if (soundOn && seconds in 1..URGENT_SECONDS) sounds.tick()
                if (seconds == 0) {
                    if (soundOn) sounds.timeUp()
                    val finished = mutateInPhase(GamePhase.PLAYING) { GameEngine.timeUp(it) } ?: return@collect
                    gameRepo.save(finished)
                }
            }
        }
    }

    /** Scores the word on screen and draws the next one. */
    fun markWord(correct: Boolean) {
        viewModelScope.launch {
            val updated = mutateInPhase(GamePhase.PLAYING) { GameEngine.markWord(it, correct) } ?: return@launch
            gameRepo.save(updated)
        }
    }

    /** Corrects a single word on the review screen. */
    fun toggleReviewWord(index: Int) {
        viewModelScope.launch {
            if (index !in (_state.value?.roundWords?.indices ?: IntRange.EMPTY)) return@launch
            val updated = mutateInPhase(GamePhase.REVIEW) { GameEngine.toggleReviewWord(it, index) } ?: return@launch
            gameRepo.save(updated)
        }
    }

    /** Commits the reviewed round and hands over to the next team, or ends the match. */
    fun continueAfterReview() {
        viewModelScope.launch {
            val updated = mutateInPhase(GamePhase.REVIEW) { GameEngine.applyReview(it) } ?: return@launch
            _secondsLeft.value = updated.settings.roundSeconds
            if (updated.phase == GamePhase.GAME_OVER) {
                gameRepo.clear()
                if (usageRepo.recordCompletedGame() in REVIEW_PROMPT_AT) _askForReview.value = true
            } else {
                gameRepo.save(updated)
            }
        }
    }

    /** Replays with the same teams, scores reset and a freshly shuffled deck. */
    fun rematch() {
        viewModelScope.launch {
            val updated = mutateInPhase(GamePhase.GAME_OVER) { GameEngine.rematch(it, random) } ?: return@launch
            _secondsLeft.value = updated.settings.roundSeconds
            gameRepo.save(updated)
        }
    }

    /** Throws the game away: no saved state is left behind to resume. */
    fun abandon() {
        cancelTurn()
        _secondsLeft.value = 0
        viewModelScope.launch {
            _state.value = null
            gameRepo.clear()
        }
    }
}
