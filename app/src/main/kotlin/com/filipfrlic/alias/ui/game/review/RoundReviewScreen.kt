package com.filipfrlic.alias.ui.game.review

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.filipfrlic.alias.R
import com.filipfrlic.alias.domain.engine.GameEngine
import com.filipfrlic.alias.domain.model.GamePhase
import com.filipfrlic.alias.domain.model.GameSettings
import com.filipfrlic.alias.domain.model.GameState
import com.filipfrlic.alias.domain.model.RoundWord
import com.filipfrlic.alias.domain.model.Team
import com.filipfrlic.alias.ui.components.GlowButton
import com.filipfrlic.alias.ui.components.TeamAvatar
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme
import com.filipfrlic.alias.ui.theme.Motion
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** How long the score counts up from 0 the first time this round's review is shown. */
private const val SCORE_COUNT_UP_MILLIS = 800

/** Per-row entrance delay, and how many leading rows keep growing that delay. */
private const val STAGGER_STEP_MILLIS = 40
private const val STAGGER_CAP_ROWS = 12

private val RowShape = RoundedCornerShape(18.dp)
private val ChipShape = RoundedCornerShape(percent = 50)

/**
 * End-of-turn review: the round's score, the explaining team, and every word drawn with a toggle
 * to flip a call before it is committed. [onContinue] hands the reviewed round to
 * `GameViewModel.continueAfterReview`; the caller then navigates on once the phase moves on, so
 * this screen itself swallows the back gesture rather than letting the user skip the review.
 */
@Composable
fun RoundReviewScreen(
    state: GameState,
    onToggle: (Int) -> Unit,
    onContinue: () -> Unit,
) {
    BackHandler {}

    val score = GameEngine.roundScore(state)

    // Hoisted above the list so a row that is disposed and recomposed by scrolling (not a genuine
    // first appearance) can tell it is not part of the initial entrance and should skip straight
    // to visible. Survives recomposition/process death for as long as this round's review screen
    // instance lives; a fresh visit to this route (next round) gets its own back-stack entry and
    // therefore a fresh `false`.
    val entranceDone = rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val lastIndex = (state.roundWords.size - 1).coerceAtLeast(0)
        val maxDelayMillis = lastIndex.coerceAtMost(STAGGER_CAP_ROWS - 1) * STAGGER_STEP_MILLIS
        delay(maxDelayMillis.toLong())
        entranceDone.value = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(20.dp))

        Text(
            text = stringResource(R.string.round_over),
            style = MaterialTheme.typography.headlineMedium,
            color = AliasColors.OnBackground,
            textAlign = TextAlign.Center,
            // Lets TalkBack jump straight to the screen title with heading navigation.
            modifier = Modifier.semantics { heading() },
        )

        Spacer(Modifier.height(20.dp))

        RoundScore(score = score)

        Spacer(Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TeamAvatar(team = state.currentTeam, size = 28.dp)
            Text(
                text = state.currentTeam.name,
                style = MaterialTheme.typography.bodyLarge,
                color = AliasColors.OnBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = stringResource(R.string.round_n, state.roundNumber),
            style = MaterialTheme.typography.bodyMedium,
            color = AliasColors.Muted,
        )

        Spacer(Modifier.height(24.dp))

        if (state.roundWords.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.review_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = AliasColors.Muted,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(items = state.roundWords, key = { index, _ -> index }) { index, roundWord ->
                    ReviewRow(
                        roundWord = roundWord,
                        index = index,
                        entranceDone = entranceDone.value,
                        onToggle = { onToggle(index) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        GlowButton(
            text = stringResource(R.string.continue_),
            onClick = onContinue,
            modifier = Modifier.padding(bottom = 16.dp),
        )
    }
}

/**
 * Counts up from 0 to [score] once, over [SCORE_COUNT_UP_MILLIS] with [Motion.Emphasized]. Once
 * that finishes, later changes to [score] (from toggling a word below) roll the digits vertically
 * instead: up when the score went up, down when it went down.
 */
@Composable
private fun RoundScore(score: Int, modifier: Modifier = Modifier) {
    val countUp = remember { Animatable(0f) }
    var countUpDone by remember { mutableStateOf(false) }

    // Keyed on `score`, not `Unit`: a toggle below can change the target mid count-up, and this
    // restarts `animateTo` from wherever the animation currently sits towards the new target
    // instead of running to completion against a now-stale value. Once the count-up has finished
    // once, `countUpDone` short-circuits the body so later score changes only drive the roll below.
    LaunchedEffect(score) {
        if (!countUpDone) {
            countUp.animateTo(
                targetValue = score.toFloat(),
                animationSpec = tween(durationMillis = SCORE_COUNT_UP_MILLIS, easing = Motion.Emphasized),
            )
            countUpDone = true
        }
    }

    // One AnimatedContent for both phases so the roll's first transition seeds from wherever the
    // count-up left off, rather than jumping: while counting, displayedScore tracks the animating
    // float every frame and transitionSpec plays no transition (each frame's value is only ever
    // shown, never animated between); once done, displayedScore is the real score and later
    // changes use the up/down roll.
    val displayedScore = if (countUpDone) score else countUp.value.roundToInt()

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        AnimatedContent(
            targetState = displayedScore,
            transitionSpec = {
                if (!countUpDone) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val goingUp = targetState > initialState
                    val enter = slideInVertically(animationSpec = Motion.snappy()) { height ->
                        if (goingUp) height else -height
                    } + fadeIn(Motion.snappy())
                    val exit = slideOutVertically(animationSpec = Motion.snappy()) { height ->
                        if (goingUp) -height else height
                    } + fadeOut(Motion.snappy())
                    enter togetherWith exit
                }
            },
            label = "RoundScoreRoll",
        ) { animatedScore ->
            Text(
                text = "$animatedScore",
                style = MaterialTheme.typography.displayLarge,
                color = AliasColors.OnBackground,
            )
        }
    }
}

/**
 * One drawn word with its correct/skip toggle. Enters with a stagger the first time the review's
 * entrance sequence plays; a row that is disposed by scrolling out and later recomposed (either
 * because the entrance has since finished, or because the row is being composed again after
 * scrolling back) seeds its [MutableTransitionState] already visible instead of replaying.
 */
@Composable
private fun ReviewRow(
    roundWord: RoundWord,
    index: Int,
    entranceDone: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visibleState = remember { MutableTransitionState(entranceDone) }
    LaunchedEffect(Unit) {
        if (!entranceDone) {
            val delayMillis = index.coerceAtMost(STAGGER_CAP_ROWS - 1) * STAGGER_STEP_MILLIS
            delay(delayMillis.toLong())
        }
        visibleState.targetState = true
    }

    AnimatedVisibility(
        visibleState = visibleState,
        modifier = modifier,
        enter = fadeIn(tween(Motion.Normal)) + slideInVertically(tween(Motion.Normal)) { it / 4 },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AliasColors.Surface, RowShape)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = roundWord.word,
                style = MaterialTheme.typography.titleLarge,
                color = AliasColors.OnBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            ReviewToggleChip(correct = roundWord.correct, onToggle = onToggle)
        }
    }
}

/** Pill toggle: green "Točno" when correct, coral "Preskoči" when skipped. */
@Composable
private fun ReviewToggleChip(correct: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val accent by animateColorAsState(
        targetValue = if (correct) AliasColors.Correct else AliasColors.Skip,
        animationSpec = Motion.snappy(),
        label = "ReviewChipColor",
    )
    val label = if (correct) stringResource(R.string.correct) else stringResource(R.string.skip)

    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(ChipShape)
            .background(accent.copy(alpha = 0.18f))
            .border(1.dp, accent, ChipShape)
            .toggleable(value = correct, role = Role.Switch, onValueChange = { onToggle() })
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
            maxLines = 1,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E)
@Composable
private fun RoundReviewScreenPreview() {
    val team = Team(
        id = "a",
        name = "Lisice",
        player1 = "Ana",
        player2 = "Marko",
        colorIndex = 0,
        emoji = "🦊",
        turnsPlayed = 2,
    )
    val other = Team(
        id = "b",
        name = "Hobotnice",
        player1 = "Iva",
        player2 = "Luka",
        colorIndex = 1,
        emoji = "🐙",
        turnsPlayed = 2,
    )
    val state = GameState(
        teams = listOf(team, other),
        settings = GameSettings(),
        currentTeamIndex = 0,
        phase = GamePhase.REVIEW,
        pool = emptyList(),
        deck = emptyList(),
        reshuffles = 0,
        seed = 0L,
        currentWord = null,
        roundWords = listOf(
            RoundWord("Slon", true),
            RoundWord("Vulkan", true),
            RoundWord("Neprikosnoveno", false),
            RoundWord("Gitara", true),
            RoundWord("Ledenjak", false),
        ),
    )
    AliasTheme {
        RoundReviewScreen(state = state, onToggle = {}, onContinue = {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E)
@Composable
private fun RoundReviewScreenEmptyPreview() {
    val team = Team(
        id = "a",
        name = "Lisice",
        player1 = "Ana",
        player2 = "Marko",
        colorIndex = 0,
        emoji = "🦊",
    )
    val other = Team(
        id = "b",
        name = "Hobotnice",
        player1 = "Iva",
        player2 = "Luka",
        colorIndex = 1,
        emoji = "🐙",
    )
    val state = GameState(
        teams = listOf(team, other),
        settings = GameSettings(),
        currentTeamIndex = 0,
        phase = GamePhase.REVIEW,
        pool = emptyList(),
        deck = emptyList(),
        reshuffles = 0,
        seed = 0L,
        currentWord = null,
        roundWords = emptyList(),
    )
    AliasTheme {
        RoundReviewScreen(state = state, onToggle = {}, onContinue = {})
    }
}
