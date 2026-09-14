package com.filipfrlic.alias.ui.game.play

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.filipfrlic.alias.R
import com.filipfrlic.alias.domain.engine.GameEngine
import com.filipfrlic.alias.domain.model.GamePhase
import com.filipfrlic.alias.domain.model.GameSettings
import com.filipfrlic.alias.domain.model.GameState
import com.filipfrlic.alias.domain.model.RoundWord
import com.filipfrlic.alias.domain.model.Team
import com.filipfrlic.alias.ui.components.CountdownRing
import com.filipfrlic.alias.ui.components.GlowButton
import com.filipfrlic.alias.ui.components.GlowVariant
import com.filipfrlic.alias.ui.components.TeamAvatar
import com.filipfrlic.alias.ui.components.WordCard
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme
import com.filipfrlic.alias.ui.theme.Motion
import com.filipfrlic.alias.ui.theme.TeamColors
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Horizontal drag past which releasing the card scores the word. */
private val SwipeThreshold = 120.dp

private val RingSize = 120.dp

/** Last seconds of the round that get a haptic tick. */
private const val UrgentSeconds = 5

/** Radius of the team-colour glow, as a fraction of the screen width. */
private const val GlowRadiusRatio = 1.1f
private const val GlowAlpha = 0.28f

/** How far the entering word rises, as a fraction of its own height. */
private const val EnterRiseDivisor = 3

/** How far the leaving word drifts vertically, as a fraction of its own height. */
private const val ExitDriftDivisor = 2

private const val EnterScale = 0.9f

/**
 * The round itself: one word at a time, a clock, and two ways to judge the word — the buttons at
 * the bottom or a swipe of the card (right = correct, left = skip).
 *
 * The screen owns no game state; [onMark] reports the verdict and the next word arrives as a new
 * [state]. The swipe offset is the one piece of local state, an [Animatable] handed to [WordCard]
 * through its `offsetX` parameter — the card translates, tilts and tints itself from it, so this
 * screen must never add an offset of its own.
 */
@Composable
fun PlayScreen(
    state: GameState,
    secondsLeft: Int,
    onMark: (Boolean) -> Unit,
    onAbandon: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }

    // Which way the card should leave. Written before every mark and read by the word transition
    // when the new word arrives, so the exit matches the verdict that caused it.
    val lastMarkCorrect = remember { mutableStateOf(true) }

    val mark: (Boolean) -> Unit = { correct ->
        lastMarkCorrect.value = correct
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onMark(correct)
    }
    // The gesture detector is started once and would otherwise hold the first frame's lambda.
    val currentMark by rememberUpdatedState(mark)

    var abandonVisible by remember { mutableStateOf(false) }
    BackHandler { abandonVisible = true }

    // Tick the closing seconds out on the user's palm; the explainer is looking at the card, not
    // the clock.
    LaunchedEffect(secondsLeft) {
        if (secondsLeft in 1..UrgentSeconds) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val team = state.currentTeam
    val teamColor = TeamColors[team.colorIndex.mod(TeamColors.size)]
    val secondsDescription = stringResource(R.string.seconds_left, secondsLeft)

    Box(
        modifier = Modifier
            // Before the inset padding, so the glow bleeds up behind the status bar.
            .fillMaxSize()
            .teamGlow(teamColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TeamBadge(
                    team = team,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                )
                RoundScoreChip(score = GameEngine.roundScore(state))
            }

            Spacer(modifier = Modifier.height(12.dp))

            CountdownRing(
                secondsLeft = secondsLeft,
                totalSeconds = state.settings.roundSeconds,
                modifier = Modifier
                    .size(RingSize)
                    .semantics { contentDescription = secondsDescription },
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 16.dp)
                    // On the wrapper, never on the card: the hit area has to stay put while the
                    // card slides out from under the finger.
                    .pointerInput(Unit) {
                        val thresholdPx = SwipeThreshold.toPx()
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                val released = offsetX.value
                                if (abs(released) > thresholdPx) {
                                    currentMark(released > 0f)
                                    // The word is about to change and AnimatedContent plays the
                                    // exit, so the drag is dropped straight back to rest.
                                    scope.launch { offsetX.snapTo(0f) }
                                } else {
                                    scope.launch { offsetX.animateTo(0f, Motion.bouncy()) }
                                }
                            },
                            onDragCancel = {
                                scope.launch { offsetX.animateTo(0f, Motion.bouncy()) }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                scope.launch { offsetX.snapTo(offsetX.value + dragAmount) }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = state.currentWord,
                    transitionSpec = { wordTransform(lastMarkCorrect.value) },
                    contentAlignment = Alignment.Center,
                    contentKey = { it },
                    label = "PlayWord",
                ) { word ->
                    // The card on its way out keeps the word it was composed with, so the round
                    // can end (currentWord goes null) without cutting its exit short.
                    if (word != null) {
                        // The drag is read here rather than in PlayScreen, so dragging recomposes
                        // the card alone and not the clock, the chip or the buttons.
                        val dragged = offsetX.value
                        WordCard(
                            word = word,
                            tint = if (dragged < 0f) AliasColors.Skip else AliasColors.Correct,
                            offsetX = dragged,
                            modifier = Modifier.semantics(mergeDescendants = true) {
                                liveRegion = LiveRegionMode.Polite
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Dimmed until a word is on screen: before the round starts and once the clock
                // runs out there is nothing to score.
                val hasWord = state.currentWord != null
                GlowButton(
                    text = stringResource(R.string.skip),
                    onClick = { mark(false) },
                    modifier = Modifier.weight(1f),
                    enabled = hasWord,
                    variant = GlowVariant.Skip,
                )
                GlowButton(
                    text = stringResource(R.string.correct),
                    onClick = { mark(true) },
                    modifier = Modifier.weight(1f),
                    enabled = hasWord,
                    variant = GlowVariant.Correct,
                )
            }
        }
    }

    if (abandonVisible) {
        AbandonDialog(
            onConfirm = {
                abandonVisible = false
                onAbandon()
            },
            onDismiss = { abandonVisible = false },
        )
    }
}

/**
 * How one word gives way to the next. The direction carries the verdict: a correct word is flicked
 * away to the upper right, a skipped one down to the left. The arriving word always rises into
 * place, so the round keeps one rhythm however the last word went.
 *
 * Size is not clipped: the live drag translates the card well past these bounds.
 */
private fun wordTransform(correct: Boolean): ContentTransform {
    val slide = tween<IntOffset>(durationMillis = Motion.Normal, easing = Motion.Emphasized)
    val exit = if (correct) {
        slideOutHorizontally(slide) { width -> width } +
            slideOutVertically(slide) { height -> -height / ExitDriftDivisor } +
            fadeOut(tween(Motion.Fast))
    } else {
        slideOutHorizontally(slide) { width -> -width } +
            slideOutVertically(slide) { height -> height / ExitDriftDivisor } +
            fadeOut(tween(Motion.Fast))
    }
    val enter = slideInVertically(slide) { height -> height / EnterRiseDivisor } +
        fadeIn(tween(Motion.Normal)) +
        scaleIn(tween(Motion.Normal, easing = Motion.Emphasized), initialScale = EnterScale)
    return ContentTransform(
        targetContentEnter = enter,
        initialContentExit = exit,
        // The new word passes over the departing one rather than under it.
        targetContentZIndex = 1f,
        sizeTransform = SizeTransform(clip = false),
    )
}

/** Whose turn it is, kept small: the card, not the header, is what the players look at. */
@Composable
private fun TeamBadge(team: Team, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TeamAvatar(team = team, size = 28.dp)
        Text(
            text = team.name,
            style = MaterialTheme.typography.titleMedium,
            color = AliasColors.Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Points banked in this round. The number rolls in the direction it moved, which also makes a
 * correction on the review screen read as a correction rather than a redraw.
 */
@Composable
private fun RoundScoreChip(score: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(AliasColors.SurfaceHigh, CircleShape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = stringResource(R.string.correct),
            tint = AliasColors.Correct,
            modifier = Modifier.size(18.dp),
        )
        AnimatedContent(
            targetState = score,
            transitionSpec = { scoreTransform(increasing = targetState > initialState) },
            label = "RoundScore",
        ) { value ->
            Text(
                text = "$value",
                style = MaterialTheme.typography.titleLarge,
                color = AliasColors.OnBackground,
                maxLines = 1,
            )
        }
    }
}

/** Number roll: rising scores come up from below, a corrected one drops back down. */
private fun scoreTransform(increasing: Boolean): ContentTransform {
    val slide = tween<IntOffset>(durationMillis = Motion.Fast, easing = Motion.Emphasized)
    val fade = tween<Float>(durationMillis = Motion.Fast)
    return if (increasing) {
        ContentTransform(
            targetContentEnter = slideInVertically(slide) { height -> height } + fadeIn(fade),
            initialContentExit = slideOutVertically(slide) { height -> -height } + fadeOut(fade),
        )
    } else {
        ContentTransform(
            targetContentEnter = slideInVertically(slide) { height -> -height } + fadeIn(fade),
            initialContentExit = slideOutVertically(slide) { height -> height } + fadeOut(fade),
        )
    }
}

/** Back press mid-round: leaving throws the whole game away, so it is always confirmed. */
@Composable
private fun AbandonDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AliasColors.Surface,
        title = {
            Text(
                text = stringResource(R.string.abandon_title),
                style = MaterialTheme.typography.titleLarge,
                color = AliasColors.OnBackground,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.abandon_message),
                style = MaterialTheme.typography.bodyMedium,
                color = AliasColors.Muted,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = stringResource(R.string.abandon_confirm), color = AliasColors.Skip)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.abandon_cancel), color = AliasColors.OnBackground)
            }
        },
    )
}

/**
 * Soft radial wash of the playing team's colour behind the header. Drawn from the node's own size
 * in the draw phase, so it never costs a recomposition.
 */
private fun Modifier.teamGlow(color: Color): Modifier = drawBehind {
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = GlowAlpha), Color.Transparent),
            center = Offset(size.width / 2f, 0f),
            radius = size.width * GlowRadiusRatio,
        ),
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E)
@Composable
private fun PlayScreenPreview() {
    val teams = listOf(
        Team(
            id = "a",
            name = "Ljubičasti risovi",
            player1 = "Ana",
            player2 = "Marko",
            colorIndex = 0,
            emoji = "🦊",
        ),
        Team(
            id = "b",
            name = "Plavi vukovi",
            player1 = "Iva",
            player2 = "Luka",
            colorIndex = 1,
            emoji = "🐼",
        ),
    )
    val state = GameState(
        teams = teams,
        settings = GameSettings(),
        currentTeamIndex = 0,
        phase = GamePhase.PLAYING,
        pool = listOf("Slon", "Kuća", "Mrav", "Zrakoplov"),
        deck = listOf("Kišobran"),
        reshuffles = 0,
        seed = 1L,
        currentWord = "Zrakoplov",
        roundWords = listOf(
            RoundWord("Slon", true),
            RoundWord("Kuća", true),
            RoundWord("Mrav", false),
        ),
    )
    AliasTheme {
        PlayScreen(state = state, secondsLeft = 42, onMark = {}, onAbandon = {})
    }
}
