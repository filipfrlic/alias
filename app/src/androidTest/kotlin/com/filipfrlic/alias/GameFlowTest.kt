package com.filipfrlic.alias

import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.annotation.RequiresApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.filter
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end walk through one full turn: home -> team setup -> settings -> the 3-2-1 lead-in ->
 * three correct words -> the round review -> the next team's intro.
 *
 * Everything is addressed through the Croatian copy in `res/values-hr/strings.xml`, deliberately
 * written out rather than read back from `R.string`: the point is to pin the words a player
 * actually sees, which a `getString` lookup would happily follow if someone changed them. The app's
 * own locale is set to Croatian for the run (per-app language, API 33+), whatever the device's.
 *
 * Animations are left on. The screens are full of entrance transitions, a rotating button ring and
 * a real one-second-per-tick round clock, so every step waits for a *state* to appear via
 * `waitUntil` instead of assuming a frame count.
 *
 * ## Why the activity is launched by hand
 * The app persists its settings and its in-progress game in DataStore, which survives the process
 * and therefore leaks from one run of this test into the next: a second run would start from the
 * 30 s round the first one left behind, and — worse — from whatever `skipPenalty` happened to be,
 * which changes the round score this test asserts. So the stores are deleted *before* the activity
 * starts, which rules out an empty [createEmptyComposeRule] alternative being optional: the rule
 * must not be the thing that launches the activity, because then the deletion could not happen
 * first.
 */
@RunWith(AndroidJUnit4::class)
class GameFlowTest {

    @get:Rule
    val rule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    // strings.xml
    private val newGame = "Nova igra"
    private val startGame = "Pokreni igru"
    private val go = "Kreni"
    private val correct = "Točno"
    private val roundOver = "Runda gotova"
    private val continueLabel = "Nastavi"
    private val save = "Spremi"
    private val skipPenalty = "Kazna za preskakanje"
    private val settingsDescription = "Postavke"
    private val shortenRound = "Skrati trajanje runde"

    private val teamOne = "Lisice"
    private val teamTwo = "Vukovi"

    /** `GameSettings.roundSeconds` defaults to 60, and the stepper formats it with a " s" suffix. */
    private val defaultRound = "60 s"

    /** The floor of the sheet's 30..180 range, three 10-second presses down from [defaultRound]. */
    private val shortestRound = "30 s"

    @Before
    fun launchWithCleanState() {
        assumeTrue("per-app locales need API 33", Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        localeManager().applicationLocales = LocaleList.forLanguageTags("hr")
        clearPersistedState()
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun closeActivity() {
        if (this::scenario.isInitialized) scenario.close()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            localeManager().applicationLocales = LocaleList.getEmptyLocaleList()
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun localeManager(): LocaleManager =
        InstrumentationRegistry.getInstrumentation().targetContext.getSystemService(LocaleManager::class.java)

    @Test
    fun playsOneTurnAndHandsOverToTheNextTeam() {
        rule.waitUntil(UI_TIMEOUT) { nodesWithText(newGame) == 1 }
        rule.onNodeWithText(newGame).performClick()

        // Both fields are empty, so each is still showing its "Tim N" placeholder.
        rule.waitUntil(UI_TIMEOUT) { nodesWithText("Tim 1") == 1 }
        rule.onNodeWithText("Tim 1").performTextInput(teamOne)
        rule.onNodeWithText("Tim 2").performTextInput(teamTwo)
        // The IME would otherwise sit over the bottom of the roster screen.
        Espresso.closeSoftKeyboard()

        shortenRoundToThirtySeconds()

        rule.onNodeWithText(startGame).performClick()

        rule.waitUntil(UI_TIMEOUT) { nodesWithText(go) == 1 }
        rule.onNodeWithText(go).performClick()

        // "Kreni" only starts the 3-2-1 lead-in; the play screen arrives once that has run out.
        // The score chip is the one thing unique to it, and it doubles as the score assertion.
        rule.waitUntil(COUNTDOWN_TIMEOUT) { hasScoreChip(0) }

        repeat(3) { index ->
            correctButton().performClick()
            rule.waitUntil(UI_TIMEOUT) { hasScoreChip(index + 1) }
        }

        // The round ends on the clock, not on a tap: 30 s of real time, plus room for the review
        // screen's own entrance.
        rule.waitUntil(ROUND_TIMEOUT) { nodesWithText(roundOver) > 0 }
        rule.onNodeWithText(roundOver).assertIsDisplayed()

        // The word left on screen when the clock ran out is recorded as a miss, so three correct
        // calls out of four drawn words score 3 — with the skip penalty off, as asserted below.
        // The number counts up from 0 on arrival.
        rule.waitUntil(UI_TIMEOUT) { nodesWithText("3") > 0 }
        rule.onAllNodesWithText("3").onFirst().assertIsDisplayed()

        rule.onNodeWithText(continueLabel).performClick()

        // The review screen reads the live game state, so during its exit transition it is already
        // re-rendering with team 2 as the current team. Waiting for it to leave the back stack
        // first keeps the counts below unambiguous.
        rule.waitUntil(UI_TIMEOUT) { nodesWithText(roundOver) == 0 }

        // On team 2's intro its name is both the headline and a row in the standings; on team 1's
        // intro it appeared once, in the standings alone. Two matches is therefore the handover.
        rule.waitUntil(UI_TIMEOUT) { nodesWithText(teamTwo) == 2 }
        rule.onNodeWithText(go).assertIsDisplayed()
        // Team 1's three points were banked on the way through the review, and are the only "3"
        // left on screen now that the review's round score is gone.
        rule.onNodeWithText("3").assertExists()
    }

    /**
     * Opens the settings sheet, checks that it really did come up on defaults, and walks the round
     * duration down to its 30 s floor so the round this test sits through is as short as the app
     * allows.
     */
    private fun shortenRoundToThirtySeconds() {
        rule.onNodeWithContentDescription(settingsDescription).performClick()
        rule.waitUntil(UI_TIMEOUT) { nodesWithText(save) == 1 }

        // Both assertions double as a check that [clearPersistedState] worked: if a previous run's
        // settings had survived, this is where the test stops, with a message that says so, rather
        // than sitting through a three-minute round or scoring 2 instead of 3 further down.
        rule.onNodeWithText(defaultRound).assertIsDisplayed()
        rule.onNodeWithText(skipPenalty).assertIsOff()

        repeat(3) { rule.onNodeWithContentDescription(shortenRound).performClick() }
        rule.onNodeWithText(shortestRound).assertIsDisplayed()

        // The sheet scrolls when the screen is short, and a click needs the node's centre on screen.
        rule.onNodeWithText(save).performScrollTo().performClick()
        // "Spremi" only closes the sheet once its hide animation has finished.
        rule.waitUntil(UI_TIMEOUT) { nodesWithText(save) == 0 }
    }

    /**
     * Deletes the two preference stores so the app starts on [com.filipfrlic.alias.domain.model.GameSettings]
     * defaults with no game to resume. The paths come from the same `preferencesDataStoreFile`
     * helper `AppContainer` uses, so the names cannot drift apart (they resolve to
     * `files/datastore/<name>.preferences_pb`).
     *
     * This has to run before the activity is launched, and it only truly resets the app once per
     * process: `AliasApp` builds both `DataStore` instances in `onCreate`, and once one of them has
     * read its file it serves from an in-memory cache that deleting the file no longer touches.
     * Reads only start when a screen collects, which is after the launch below — so a single test
     * method per process is clean. If a second `@Test` is ever added to this class, give the module
     * `clearPackageData` instead of relying on this.
     */
    private fun clearPersistedState() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        listOf("settings", "game").forEach { name ->
            context.preferencesDataStoreFile(name).delete()
        }
    }

    /**
     * The play screen's "Točno" button. Its label is shared with the score chip's content
     * description, and on the review screen with every word's verdict chip, so the click action is
     * what actually picks it out.
     */
    private fun correctButton() =
        rule.onAllNodesWithText(correct).filter(hasClickAction()).onFirst()

    private fun hasScoreChip(score: Int): Boolean =
        rule.onAllNodesWithContentDescription("$correct: $score")
            .fetchSemanticsNodes()
            .isNotEmpty()

    private fun nodesWithText(text: String): Int =
        rule.onAllNodesWithText(text).fetchSemanticsNodes().size

    private companion object {
        /** Enough for a screen transition plus its entrance animations. */
        const val UI_TIMEOUT = 10_000L

        /** The 3-2-1 lead-in is three 700 ms beats before the first word is drawn. */
        const val COUNTDOWN_TIMEOUT = 15_000L

        /** A 30 s round, the review screen's entrance, and slack for a slow emulator. */
        const val ROUND_TIMEOUT = 60_000L
    }
}
