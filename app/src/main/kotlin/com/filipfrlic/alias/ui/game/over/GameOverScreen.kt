package com.filipfrlic.alias.ui.game.over

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.filipfrlic.alias.R
import com.filipfrlic.alias.domain.engine.GameEngine
import com.filipfrlic.alias.domain.model.GamePhase
import com.filipfrlic.alias.domain.model.GameSettings
import com.filipfrlic.alias.domain.model.GameState
import com.filipfrlic.alias.domain.model.Team
import com.filipfrlic.alias.ui.components.Confetti
import com.filipfrlic.alias.ui.components.GlowButton
import com.filipfrlic.alias.ui.components.GlowVariant
import com.filipfrlic.alias.ui.components.TeamAvatar
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme
import com.filipfrlic.alias.ui.theme.Motion
import com.filipfrlic.alias.ui.theme.TeamColors
import kotlinx.coroutines.delay

/**
 * 16.dp rather than 24.dp: the rematch label ("Nova igra (isti timovi)") is the longest button
 * string in the app and [GlowButton] adds 24.dp of its own padding on each side, so the extra
 * 16.dp of line width is what keeps it off the ellipsis at 360.dp width.
 */
private val ScreenPadding = 16.dp

private val WinnerAvatarSize = 96.dp

/** Glow radius as a multiple of the avatar radius; drawn outside the avatar's own bounds. */
private const val WinnerGlowRadiusRatio = 2.4f
private const val WinnerGlowAlpha = 0.35f

private const val MaxPodiumTeams = 8
private val PodiumSpacing = 12.dp
private val PodiumAvatarSize = 40.dp
private val PodiumAvatarGap = 8.dp
private val PodiumBarMaxHeight = 160.dp

/** A zero-score team still gets a visible stub so its column reads as part of the podium. */
private val PodiumBarMinHeight = 6.dp

/** Slack above the tallest bar so the bouncy spring's overshoot is not cut off. */
private val PodiumBounceHeadroom = 24.dp

private const val PodiumStaggerMillis = 120L
private const val PodiumBarWidthRatio = 0.8f

private val PodiumBarShape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 4.dp, bottomEnd = 4.dp)

/** Column width at which the score number still fits at the full `titleLarge` size. */
private val ScoreFullWidth = 48.dp
private const val MinScoreScale = 0.6f

/**
 * Final screen of a match: the winner, a podium of every team's score and a confetti burst.
 *
 * Podium bars animate up from nothing with a 120 ms stagger, so the bars arrive left to right,
 * tallest first. Their height is applied in the layout phase (see [barHeight]) so the springs do
 * not recompose the tree once per frame.
 */
@Composable
fun GameOverScreen(
    state: GameState,
    onRematch: () -> Unit,
    onHome: () -> Unit,
) {
    BackHandler { onHome() }

    // This destination is terminal, and the only two things that change the game state from here —
    // rematch (scores back to zero) and abandon (state cleared) — fire while this screen is still
    // fading out. Freezing the state on entry keeps the winner and the podium from flickering to a
    // reset game during that exit transition.
    val finalState = remember { state }

    val winner = GameEngine.winner(finalState)
    val podium = remember(finalState.teams) {
        finalState.teams.sortedByDescending { it.score }.take(MaxPodiumTeams)
    }

    Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenPadding, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.game_over),
                    style = MaterialTheme.typography.headlineMedium,
                    color = AliasColors.OnBackground,
                    textAlign = TextAlign.Center,
                )
                if (winner != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    WinnerHero(winner = winner)
                }
                Spacer(modifier = Modifier.height(28.dp))
                Podium(teams = podium)
            }

            Column(
                modifier = Modifier
                    .padding(horizontal = ScreenPadding)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlowButton(text = stringResource(R.string.rematch), onClick = onRematch)
                GlowButton(
                    text = stringResource(R.string.home),
                    onClick = onHome,
                    variant = GlowVariant.Ghost,
                )
            }
        }

        // Decorative and pointer-transparent (a bare Canvas), so it sits above the buttons without
        // stealing their taps. It stops itself after three seconds.
        Confetti(trigger = true)
    }
}

/** Label, glowing avatar and name of the winning team, popping in together on first composition. */
@Composable
private fun WinnerHero(winner: Team) {
    val teamColor = TeamColors[winner.colorIndex.mod(TeamColors.size)]
    // A transition state seeded false and immediately flipped, so the enter animation also runs the
    // very first time the screen is composed.
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = true

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stringResource(R.string.winner),
            style = MaterialTheme.typography.bodyLarge,
            color = AliasColors.Muted,
        )
        Spacer(modifier = Modifier.height(12.dp))
        AnimatedVisibility(
            visibleState = visibleState,
            enter = scaleIn(animationSpec = Motion.bouncy()) + fadeIn(tween(Motion.Normal)),
            exit = ExitTransition.None,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(WinnerAvatarSize)
                        // Drawn behind and well outside the avatar's own bounds; nothing clips here
                        // except the scroll viewport, which is far wider than the glow.
                        .drawBehind {
                            val radius = size.minDimension / 2f * WinnerGlowRadiusRatio
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(teamColor.copy(alpha = WinnerGlowAlpha), Color.Transparent),
                                    center = center,
                                    radius = radius,
                                ),
                                radius = radius,
                                center = center,
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    TeamAvatar(team = winner, size = WinnerAvatarSize)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = winner.name,
                    style = MaterialTheme.typography.displayMedium,
                    color = AliasColors.OnBackground,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** One bottom-aligned bar per team, tallest (the winner) first, heights relative to the top score. */
@Composable
private fun Podium(teams: List<Team>) {
    if (teams.isEmpty()) return
    val maxScore = teams.maxOf { it.score }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        // Mirrors what Row's weights will hand each column, so the avatar and the score number can
        // be sized down before they collide at six to eight teams.
        val columnWidth = (maxWidth - PodiumSpacing * (teams.size - 1)) / teams.size
        val avatarSize = columnWidth.coerceAtMost(PodiumAvatarSize)
        val stageHeight = avatarSize + PodiumAvatarGap + PodiumBarMaxHeight + PodiumBounceHeadroom

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PodiumSpacing),
            verticalAlignment = Alignment.Bottom,
        ) {
            teams.forEachIndexed { index, team ->
                PodiumColumn(
                    team = team,
                    index = index,
                    maxScore = maxScore,
                    avatarSize = avatarSize,
                    columnWidth = columnWidth,
                    stageHeight = stageHeight,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PodiumColumn(
    team: Team,
    index: Int,
    maxScore: Int,
    avatarSize: Dp,
    columnWidth: Dp,
    stageHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val teamColor = TeamColors[team.colorIndex.mod(TeamColors.size)]
    val fraction = if (maxScore > 0) (team.score.toFloat() / maxScore).coerceIn(0f, 1f) else 0f
    val targetHeight = (PodiumBarMaxHeight * fraction).coerceAtLeast(PodiumBarMinHeight)

    val grow = remember(team.id) { Animatable(0f) }
    LaunchedEffect(team.id, index, targetHeight) {
        delay(index * PodiumStaggerMillis)
        grow.animateTo(1f, animationSpec = Motion.bouncy())
    }

    val scoreStyle = MaterialTheme.typography.titleLarge
    val scoreScale = (columnWidth / ScoreFullWidth).coerceIn(MinScoreScale, 1f)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Fixed-height stage so the bars rise off a common baseline instead of pushing the labels
        // down as they grow.
        Box(
            modifier = Modifier.fillMaxWidth().height(stageHeight),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TeamAvatar(team = team, size = avatarSize)
                Spacer(modifier = Modifier.height(PodiumAvatarGap))
                Box(
                    modifier = Modifier
                        .width(avatarSize * PodiumBarWidthRatio)
                        .barHeight { targetHeight * grow.value }
                        .background(teamColor, PodiumBarShape),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${team.score}",
            style = scoreStyle.copy(
                fontSize = scoreStyle.fontSize * scoreScale,
                lineHeight = scoreStyle.lineHeight * scoreScale,
            ),
            color = AliasColors.OnBackground,
            maxLines = 1,
        )
        Text(
            text = team.name,
            style = MaterialTheme.typography.bodySmall,
            color = AliasColors.Muted,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Sizes the node to [heightProvider], evaluated during layout rather than composition so an
 * animated height re-lays out without recomposing. The result is clamped to the incoming
 * constraints, which is what keeps a bouncy spring's overshoot inside the podium stage.
 */
private fun Modifier.barHeight(heightProvider: Density.() -> Dp): Modifier = layout { measurable, constraints ->
    val height = heightProvider().roundToPx().coerceIn(0, constraints.maxHeight)
    val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
    layout(placeable.width, height) { placeable.placeRelative(0, 0) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E)
@Composable
private fun GameOverScreenPreview() {
    val teams = listOf(
        Team(id = "a", name = "Lisice", player1 = "Ana", player2 = "Marko", colorIndex = 0, emoji = "🦊", score = 52, turnsPlayed = 5),
        Team(id = "b", name = "Hobotnice", player1 = "Iva", player2 = "Luka", colorIndex = 1, emoji = "🐙", score = 38, turnsPlayed = 5),
        Team(id = "c", name = "Pčele", player1 = "Sara", player2 = "Petar", colorIndex = 2, emoji = "🐝", score = 27, turnsPlayed = 5),
        Team(id = "d", name = "Zmajevi", player1 = "Nina", player2 = "Bruno", colorIndex = 3, emoji = "🦄", score = 11, turnsPlayed = 5),
    )
    AliasTheme {
        GameOverScreen(
            state = GameState(
                teams = teams,
                settings = GameSettings(),
                currentTeamIndex = 0,
                phase = GamePhase.GAME_OVER,
                pool = emptyList(),
                deck = emptyList(),
                reshuffles = 0,
                seed = 1L,
                currentWord = null,
                roundWords = emptyList(),
            ),
            onRematch = {},
            onHome = {},
        )
    }
}
