package com.filipfrlic.alias

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.filter
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end walk through one full turn: home -> team setup -> settings -> the 3-2-1 lead-in ->
 * three correct words -> the round review -> the next team's intro.
 *
 * Everything is addressed through the Croatian copy in `res/values/strings.xml`, deliberately
 * written out rather than read back from `R.string`: the point is to pin the words a player
 * actually sees, which a `getString` lookup would happily follow if someone changed them.
 *
 * Animations are left on. The screens are full of entrance transitions, a rotating button ring and
 * a real one-second-per-tick round clock, so every step waits for a *state* to appear via
 * [androidx.compose.ui.test.junit4.ComposeTestRule.waitUntil] instead of assuming a frame count.
 */
@RunWith(AndroidJUnit4::class)
class GameFlowTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    // strings.xml
    private val newGame = "Nova igra"
    private val startGame = "Pokreni igru"
    private val go = "Kreni"
    private val correct = "Točno"
    private val roundOver = "Runda gotova"
    private val continueLabel = "Nastavi"
    private val save = "Spremi"
    private val settingsDescription = "Postavke"
    private val shortenRound = "Skrati trajanje runde"

    private val teamOne = "Lisice"
    private val teamTwo = "Vukovi"

    /** The shortest round the settings sheet allows, and what the stepper's value reads there. */
    private val shortestRound = "30 s"

    /**
     * The seconds stepper spans 30..180 in steps of 10, so this many presses reach the floor from
     * anywhere. From the default 60 s it takes three; the rest are spent only when a previous run
     * of this test left a longer duration in DataStore, which outlives the app process.
     */
    private val maxMinusPresses = 15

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
        // calls out of four drawn words score 3. The number counts up from 0 on arrival.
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
     * Opens the settings sheet and walks the round duration down to its 30 s floor, so the round
     * this test sits through is as short as the app allows.
     */
    private fun shortenRoundToThirtySeconds() {
        rule.onNodeWithContentDescription(settingsDescription).performClick()
        rule.waitUntil(UI_TIMEOUT) { nodesWithText(save) == 1 }

        var presses = 0
        while (presses < maxMinusPresses && nodesWithText(shortestRound) == 0) {
            rule.onNodeWithContentDescription(shortenRound).performClick()
            presses++
        }
        rule.onNodeWithText(shortestRound).assertIsDisplayed()

        // The sheet scrolls when the screen is short, and a click needs the node's centre on screen.
        rule.onNodeWithText(save).performScrollTo().performClick()
        // "Spremi" only closes the sheet once its hide animation has finished.
        rule.waitUntil(UI_TIMEOUT) { nodesWithText(save) == 0 }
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
