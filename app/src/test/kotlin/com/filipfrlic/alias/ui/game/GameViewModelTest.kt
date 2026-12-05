package com.filipfrlic.alias.ui.game

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.filipfrlic.alias.data.game.GameStateRepository
import com.filipfrlic.alias.data.settings.SettingsRepository
import com.filipfrlic.alias.data.usage.UsageRepository
import com.filipfrlic.alias.data.words.WordRepository
import com.filipfrlic.alias.data.words.WordSource
import com.filipfrlic.alias.domain.engine.GameEngine
import com.filipfrlic.alias.domain.model.GamePhase
import com.filipfrlic.alias.domain.model.GameSettings
import com.filipfrlic.alias.domain.model.RoundWord
import com.filipfrlic.alias.domain.model.TeamDraft
import com.filipfrlic.alias.domain.model.WordLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {
    @get:Rule
    val tmpFolder = TemporaryFolder()

    private val mainDispatcher = StandardTestDispatcher()

    /** 30 words, plenty for a round of drawing. */
    private val wordsJson = (1..30).joinToString(prefix = "[", postfix = "]") {
        """{"w":"rijec$it","c":"test"}"""
    }

    private val englishJson = (1..30).joinToString(prefix = "[", postfix = "]") {
        """{"w":"word$it","c":"test"}"""
    }

    private class FakeWordSource(private val json: String) : WordSource {
        override fun readAll(): List<String> = listOf(json)
    }

    private val drafts = listOf(TeamDraft("a", "Lisice"), TeamDraft("b", "Vukovi"))

    private lateinit var wordRepo: WordRepository
    private lateinit var settingsRepo: SettingsRepository
    private lateinit var gameRepo: GameStateRepository
    private lateinit var usageRepo: UsageRepository

    private class CountingSounds : RoundSounds {
        var ticks = 0
        var timeUps = 0
        override fun tick() { ticks++ }
        override fun timeUp() { timeUps++ }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        wordRepo = WordRepository(
            mapOf(
                WordLanguage.HR to FakeWordSource(wordsJson),
                WordLanguage.EN to FakeWordSource(englishJson),
            ),
        )
        settingsRepo = SettingsRepository(newDataStore("settings"))
        gameRepo = GameStateRepository(newDataStore("game"))
        usageRepo = UsageRepository(newDataStore("usage"))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun newDataStore(name: String): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            scope = CoroutineScope(UnconfinedTestDispatcher(mainDispatcher.scheduler) + Job()),
            produceFile = { File(tmpFolder.root, "$name.preferences_pb") },
        )

    private fun viewModel(sounds: RoundSounds = RoundSounds.None) = GameViewModel(
        wordRepo = wordRepo,
        settingsRepo = settingsRepo,
        gameRepo = gameRepo,
        usageRepo = usageRepo,
        random = Random(1),
        sounds = sounds,
        defaultDispatcher = mainDispatcher,
        preCountdownStepMillis = PRE_STEP,
    )

    @Test fun `newGame produces a TURN_INTRO state and saves it`() = runTest {
        val viewModel = viewModel()

        viewModel.newGame(drafts)
        advanceUntilIdle()

        val state = viewModel.state.value!!
        assertEquals(GamePhase.TURN_INTRO, state.phase)
        assertEquals(listOf("Lisice", "Vukovi"), state.teams.map { it.name })
        assertEquals(0, state.currentTeamIndex)
        assertNull(state.currentWord)
        assertEquals(state, gameRepo.saved.first())
    }

    @Test fun `newGame uses the persisted settings`() = runTest {
        settingsRepo.update { it.copy(roundSeconds = 2, pointsToWin = 5) }
        val viewModel = viewModel()

        viewModel.newGame(drafts)
        advanceUntilIdle()

        assertEquals(2, viewModel.state.value?.settings?.roundSeconds)
        assertEquals(5, viewModel.state.value?.settings?.pointsToWin)
    }

    @Test fun `newGame draws from the chosen word language`() = runTest {
        settingsRepo.update { it.copy(wordLanguage = WordLanguage.EN) }
        val viewModel = viewModel()

        viewModel.newGame(drafts)
        advanceUntilIdle()

        val pool = viewModel.state.value!!.pool
        assertEquals(30, pool.size)
        assertTrue(pool.all { it.startsWith("word") })
    }

    @Test fun `beginTurn counts 3 2 1 down before the round starts`() = runTest {
        settingsRepo.update { it.copy(roundSeconds = 2) }
        val viewModel = viewModel()
        viewModel.newGame(drafts)
        advanceUntilIdle()

        viewModel.beginTurn()

        advanceTimeBy(1)
        assertEquals(3, viewModel.preCountdown.value)
        assertEquals(GamePhase.TURN_INTRO, viewModel.state.value?.phase)

        advanceTimeBy(PRE_STEP)
        assertEquals(2, viewModel.preCountdown.value)

        advanceTimeBy(PRE_STEP)
        assertEquals(1, viewModel.preCountdown.value)

        advanceTimeBy(PRE_STEP)
        assertNull(viewModel.preCountdown.value)
        assertEquals(GamePhase.PLAYING, viewModel.state.value?.phase)
        assertEquals(2, viewModel.secondsLeft.value)
        assertNotNull(viewModel.state.value?.currentWord)
    }

    @Test fun `beginTurn with roundSeconds 2 reaches REVIEW once time runs out`() = runTest {
        settingsRepo.update { it.copy(roundSeconds = 2) }
        val viewModel = viewModel()
        viewModel.newGame(drafts)
        advanceUntilIdle()

        viewModel.beginTurn()
        advanceTimeBy(PRE_TOTAL + 2_000 + 1)
        advanceUntilIdle()

        val state = viewModel.state.value!!
        assertEquals(GamePhase.REVIEW, state.phase)
        assertEquals(0, viewModel.secondsLeft.value)
        assertNull(state.currentWord)
        // the word still on screen when time ran out is recorded as a miss
        assertEquals(1, state.roundWords.size)
        assertFalse(state.roundWords.first().correct)
        assertEquals(state, gameRepo.saved.first())
    }

    @Test fun `beginTurn cancels the previous turn timer`() = runTest {
        settingsRepo.update { it.copy(roundSeconds = 2) }
        val viewModel = viewModel()
        viewModel.newGame(drafts)
        advanceUntilIdle()

        viewModel.beginTurn()
        advanceTimeBy(PRE_STEP + 1)
        assertEquals(2, viewModel.preCountdown.value)

        // restarting must not leave the first pre-countdown running
        viewModel.beginTurn()
        advanceTimeBy(1)
        assertEquals(3, viewModel.preCountdown.value)

        advanceTimeBy(PRE_TOTAL + 2_000 + 1)
        advanceUntilIdle()
        assertEquals(GamePhase.REVIEW, viewModel.state.value?.phase)
        // exactly one round ran, so exactly one word was recorded
        assertEquals(1, viewModel.state.value?.roundWords?.size)
    }

    @Test fun `newGame during a running turn cancels the old timer`() = runTest {
        settingsRepo.update { it.copy(roundSeconds = 10) }
        val viewModel = viewModel()
        viewModel.newGame(drafts)
        advanceUntilIdle()

        viewModel.beginTurn()
        advanceTimeBy(2_000)

        // starting a fresh game mid-turn must not leave the old countdown running: when it expired
        // it would hand the new TURN_INTRO state to GameEngine.timeUp, whose phase check throws
        viewModel.newGame(drafts)
        advanceTimeBy(20_000)
        advanceUntilIdle()

        val state = viewModel.state.value!!
        assertEquals(GamePhase.TURN_INTRO, state.phase)
        assertNull(state.currentWord)
        assertEquals(emptyList<RoundWord>(), state.roundWords)
        assertNull(viewModel.preCountdown.value)
    }

    @Test fun `resume during a running turn cancels the old timer`() = runTest {
        settingsRepo.update { it.copy(roundSeconds = 10) }
        val viewModel = viewModel()
        viewModel.newGame(drafts)
        advanceUntilIdle()

        viewModel.beginTurn()
        advanceTimeBy(2_000)

        viewModel.resume()
        advanceTimeBy(20_000)
        advanceUntilIdle()

        val state = viewModel.state.value!!
        assertEquals(GamePhase.TURN_INTRO, state.phase)
        assertNull(state.currentWord)
        assertNull(viewModel.preCountdown.value)
    }

    @Test fun `abandon mid-turn stops the countdown`() = runTest {
        settingsRepo.update { it.copy(roundSeconds = 10) }
        val viewModel = viewModel()
        viewModel.newGame(drafts)
        advanceUntilIdle()

        viewModel.beginTurn()
        advanceTimeBy(PRE_TOTAL + 3_000 + 1)
        assertEquals(7, viewModel.secondsLeft.value)

        viewModel.abandon()
        // deliberately not advanceUntilIdle: that would drain a still-running countdown to 0 and
        // make the "stopped changing" assertion below pass for the wrong reason
        runCurrent()
        val afterAbandon = viewModel.secondsLeft.value

        advanceTimeBy(5_000)
        runCurrent()

        assertEquals(afterAbandon, viewModel.secondsLeft.value)
        assertNull(viewModel.state.value)
        assertNull(viewModel.preCountdown.value)
        assertNull(gameRepo.saved.first())
    }

    @Test fun `markWord records the word, draws the next one and saves`() = runTest {
        settingsRepo.update { it.copy(roundSeconds = 2) }
        val viewModel = viewModel()
        viewModel.newGame(drafts)
        advanceUntilIdle()
        viewModel.beginTurn()
        advanceTimeBy(PRE_TOTAL + 1)
        val firstWord = viewModel.state.value?.currentWord!!

        viewModel.markWord(correct = true)
        runCurrent()

        val afterMark = viewModel.state.value!!
        assertEquals(listOf(RoundWord(firstWord, true)), afterMark.roundWords)
        assertNotNull(afterMark.currentWord)
        assertNotEquals(firstWord, afterMark.currentWord)

        // let the round finish, then confirm what is on disk matches the view model
        advanceTimeBy(2_001)
        advanceUntilIdle()
        assertEquals(viewModel.state.value, gameRepo.saved.first())
    }

    @Test fun `toggleReviewWord flips a word and persists`() = runTest {
        settingsRepo.update { it.copy(roundSeconds = 2) }
        val viewModel = viewModel()
        viewModel.newGame(drafts)
        advanceUntilIdle()
        viewModel.beginTurn()
        advanceTimeBy(PRE_TOTAL + 2_000 + 1)
        advanceUntilIdle()
        assertFalse(viewModel.state.value!!.roundWords.first().correct)

        viewModel.toggleReviewWord(0)
        advanceUntilIdle()

        assertTrue(viewModel.state.value!!.roundWords.first().correct)
        assertEquals(viewModel.state.value, gameRepo.saved.first())
    }

    @Test fun `resume returns false when nothing is saved`() = runTest {
        val viewModel = viewModel()

        val resumed = viewModel.resume()
        advanceUntilIdle()

        assertFalse(resumed)
        assertNull(viewModel.state.value)
    }

    @Test fun `resume restores a saved TURN_INTRO game`() = runTest {
        val saved = GameEngine.startGame(drafts, GameSettings(), listOf("a", "b", "c"), Random(1))
        gameRepo.save(saved)
        val viewModel = viewModel()

        val resumed = viewModel.resume()
        advanceUntilIdle()

        assertTrue(resumed)
        assertEquals(saved, viewModel.state.value)
    }

    @Test fun `resume discards an in-progress round and returns to TURN_INTRO`() = runTest {
        val base = GameEngine.startGame(drafts, GameSettings(), listOf("a", "b", "c"), Random(1))
        gameRepo.save(
            base.copy(
                phase = GamePhase.PLAYING,
                currentWord = "a",
                roundWords = listOf(RoundWord("b", true)),
            ),
        )
        val viewModel = viewModel()

        val resumed = viewModel.resume()
        advanceUntilIdle()

        assertTrue(resumed)
        val state = viewModel.state.value!!
        assertEquals(GamePhase.TURN_INTRO, state.phase)
        assertEquals(emptyList<RoundWord>(), state.roundWords)
        assertNull(state.currentWord)
    }

    /**
     * The round review is the one phase the player can be dropped back into unchanged: the words
     * and their verdicts are all still on disk, so there is nothing unfair about picking the
     * correction screen up where it was left. Only a PLAYING state is rewound.
     */
    @Test fun `resume restores a saved REVIEW game with its round words intact`() = runTest {
        val started = GameEngine.startGame(drafts, GameSettings(), listOf("a", "b", "c"), Random(1))
        val playing = GameEngine.startTurn(started)
        val review = GameEngine.timeUp(GameEngine.markWord(playing, correct = true))
        assertEquals(GamePhase.REVIEW, review.phase)
        gameRepo.save(review)
        val viewModel = viewModel()

        val resumed = viewModel.resume()
        advanceUntilIdle()

        assertTrue(resumed)
        val state = viewModel.state.value!!
        assertEquals(GamePhase.REVIEW, state.phase)
        // the marked word plus the one still on screen when the clock ran out
        assertEquals(2, state.roundWords.size)
        assertEquals(review.roundWords, state.roundWords)
        assertEquals(review, state)
    }

    @Test fun `continueAfterReview applies the round and saves the next TURN_INTRO`() = runTest {
        gameRepo.save(reviewState(pointsToWin = 50))
        val viewModel = viewModel()
        viewModel.resume()
        advanceUntilIdle()

        viewModel.continueAfterReview()
        advanceUntilIdle()

        val state = viewModel.state.value!!
        assertEquals(GamePhase.TURN_INTRO, state.phase)
        assertEquals(1, state.teams[1].score)
        assertEquals(state, gameRepo.saved.first())
    }

    @Test fun `a round ticks through its last five seconds and sounds time-up once`() = runTest {
        settingsRepo.update { it.copy(roundSeconds = 7) }
        val sounds = CountingSounds()
        val viewModel = viewModel(sounds)
        viewModel.newGame(drafts)
        advanceUntilIdle()

        viewModel.beginTurn()
        // 7 and 6 are silent; 5 arrives two seconds into the round.
        advanceTimeBy(PRE_TOTAL + 1_000 + 1)
        assertEquals(0, sounds.ticks)
        advanceTimeBy(1_000)
        assertEquals(1, sounds.ticks)

        advanceUntilIdle()
        assertEquals(5, sounds.ticks)
        assertEquals(1, sounds.timeUps)
        assertEquals(GamePhase.REVIEW, viewModel.state.value?.phase)
    }

    @Test fun `a round with sound off plays nothing`() = runTest {
        settingsRepo.update { it.copy(roundSeconds = 3, soundOn = false) }
        val sounds = CountingSounds()
        val viewModel = viewModel(sounds)
        viewModel.newGame(drafts)
        advanceUntilIdle()

        viewModel.beginTurn()
        advanceUntilIdle()

        assertEquals(GamePhase.REVIEW, viewModel.state.value?.phase)
        assertEquals(0, sounds.ticks)
        assertEquals(0, sounds.timeUps)
    }

    @Test fun `abandoning mid-round never sounds time-up`() = runTest {
        settingsRepo.update { it.copy(roundSeconds = 3) }
        val sounds = CountingSounds()
        val viewModel = viewModel(sounds)
        viewModel.newGame(drafts)
        advanceUntilIdle()

        viewModel.beginTurn()
        advanceTimeBy(PRE_TOTAL + 1)
        viewModel.abandon()
        advanceUntilIdle()

        assertEquals(0, sounds.timeUps)
    }

    @Test fun `the second finished match asks for a review, the first and third do not`() = runTest {
        val asked = mutableListOf<Boolean>()
        repeat(3) {
            gameRepo.save(reviewState(pointsToWin = 1))
            val viewModel = viewModel()
            viewModel.resume()
            advanceUntilIdle()
            viewModel.continueAfterReview()
            advanceUntilIdle()
            assertEquals(GamePhase.GAME_OVER, viewModel.state.value?.phase)
            asked += viewModel.askForReview.value
            viewModel.reviewPromptHandled()
            assertFalse(viewModel.askForReview.value)
        }
        assertEquals(listOf(false, true, false), asked)
    }

    @Test fun `continueAfterReview clears the saved game when the match ends`() = runTest {
        gameRepo.save(reviewState(pointsToWin = 1))
        val viewModel = viewModel()
        viewModel.resume()
        advanceUntilIdle()

        viewModel.continueAfterReview()
        advanceUntilIdle()

        assertEquals(GamePhase.GAME_OVER, viewModel.state.value?.phase)
        assertNull(gameRepo.saved.first())
    }

    @Test fun `rematch resets scores and saves`() = runTest {
        gameRepo.save(reviewState(pointsToWin = 1))
        val viewModel = viewModel()
        viewModel.resume()
        advanceUntilIdle()
        viewModel.continueAfterReview()
        advanceUntilIdle()

        viewModel.rematch()
        advanceUntilIdle()

        val state = viewModel.state.value!!
        assertEquals(GamePhase.TURN_INTRO, state.phase)
        assertEquals(listOf(0, 0), state.teams.map { it.score })
        assertEquals(listOf(0, 0), state.teams.map { it.turnsPlayed })
        assertEquals(0, state.currentTeamIndex)
        assertEquals(state, gameRepo.saved.first())
    }

    @Test fun `rematch is ignored outside GAME_OVER`() = runTest {
        val viewModel = viewModel()
        viewModel.newGame(drafts)
        advanceUntilIdle()
        val before = viewModel.state.value

        viewModel.rematch()
        advanceUntilIdle()

        assertEquals(before, viewModel.state.value)
    }

    /**
     * The round must be left alone while it is still being played: only the review screen may
     * correct a verdict. The word is marked first so `roundWords[0]` actually exists — otherwise the
     * index check rejects the call and the phase guard this test is about is never reached.
     */
    @Test fun `toggleReviewWord is ignored outside REVIEW`() = runTest {
        settingsRepo.update { it.copy(roundSeconds = 10) }
        val viewModel = viewModel()
        viewModel.newGame(drafts)
        advanceUntilIdle()
        viewModel.beginTurn()
        advanceTimeBy(PRE_TOTAL + 1)
        viewModel.markWord(correct = true)
        // Not advanceUntilIdle: draining the countdown would end the round and put the game in
        // REVIEW, where the toggle is supposed to work.
        runCurrent()
        val before = viewModel.state.value!!
        assertEquals(GamePhase.PLAYING, before.phase)
        assertTrue(before.roundWords.first().correct)

        viewModel.toggleReviewWord(0)
        runCurrent()

        val after = viewModel.state.value!!
        assertTrue(after.roundWords.first().correct)
        assertEquals(before, after)
    }

    @Test fun `abandon clears the saved game and the state`() = runTest {
        val viewModel = viewModel()
        viewModel.newGame(drafts)
        advanceUntilIdle()

        viewModel.abandon()
        advanceUntilIdle()

        assertNull(viewModel.state.value)
        assertNull(gameRepo.saved.first())
    }

    /**
     * A REVIEW state where team B (index 1) is one turn behind team A and has just scored a single
     * point, so `pointsToWin = 1` ends the match on applyReview while `pointsToWin = 50` does not.
     */
    private fun reviewState(pointsToWin: Int) =
        GameEngine.startGame(drafts, GameSettings(pointsToWin = pointsToWin), listOf("a", "b", "c"), Random(1))
            .let { base ->
                base.copy(
                    teams = listOf(base.teams[0].copy(turnsPlayed = 1), base.teams[1]),
                    currentTeamIndex = 1,
                    phase = GamePhase.REVIEW,
                    roundWords = listOf(RoundWord("a", true)),
                )
            }

    private companion object {
        const val PRE_STEP = 700L
        const val PRE_TOTAL = 3 * PRE_STEP
    }
}
