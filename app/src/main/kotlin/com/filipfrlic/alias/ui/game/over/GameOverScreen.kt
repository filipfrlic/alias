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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import com.filipfrlic.alias.ui.share.InviteSheet
import com.filipfrlic.alias.ui.share.ShareCampaign
import com.filipfrlic.alias.ui.share.playLink
import com.filipfrlic.alias.ui.share.scoreLines
import com.filipfrlic.alias.ui.share.shareText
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

/**
 * Only the top four teams get a bar. Beyond that the columns get too narrow at 360.dp to hold a
 * 40.dp avatar and a score side by side, so the rest of the field is listed underneath instead.
 */
private const val PodiumColumnCount = 4

private val PodiumSpacing = 12.dp
private val PodiumAvatarSize = 40.dp
private val PodiumAvatarGap = 8.dp
private val PodiumBarMaxHeight = 160.dp

/** A zero-score team still gets a visible stub so its column reads as part of the podium. */
private val PodiumBarMinHeight = 6.dp

/** Slack above the tallest bar so the bouncy spring's overshoot is not cut off. */
private val PodiumBounceHeadroom = 24.dp

/** Fixed, so the bars rise off a common baseline instead of pushing the labels down as they grow. */
private val PodiumStageHeight = PodiumAvatarSize + PodiumAvatarGap + PodiumBarMaxHeight + PodiumBounceHeadroom

private const val PodiumStaggerMillis = 120L
private const val PodiumBarWidthRatio = 0.8f

private val PodiumBarShape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 4.dp, bottomEnd = 4.dp)

private val RankAvatarSize = 28.dp
private val RankNumberWidth = 24.dp

/**
 * Final screen of a match: the winner, a podium of the leading teams' scores and a confetti burst.
 *
 * Podium bars animate up from nothing with a 120 ms stagger, so the bars arrive left to right,
 * tallest first. Their height is applied in the layout phase (see [barHeight]) so the springs do
 * not recompose the tree once per frame. Teams past the podium are listed underneath and fade in
 * once the bars have finished arriving.
 */
@Composable
fun GameOverScreen(
    state: GameState,
    onRematch: () -> Unit,
    onHome: () -> Unit,
) {
    BackHandler { onHome() }
    var inviteVisible by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    // rematch() resets every score to zero and pushes that state while this screen is still fading
    // out, which would collapse the bars and flip the winner's name mid-transition. Freezing the
    // state keeps the finished match on screen until it is gone. The key is the seed, which
    // startGame and rematch both regenerate, so a genuinely different game is never shown stale.
    val finalState = remember(state.seed) { state }

    val winner = GameEngine.winner(finalState)
    val ranked = remember(finalState.teams) { finalState.teams.sortedByDescending { it.score } }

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
                    // Lets TalkBack jump straight to the screen title with heading navigation.
                    modifier = Modifier.semantics { heading() },
                )
                if (winner != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    WinnerHero(winner = winner)
                }
                Spacer(modifier = Modifier.height(28.dp))
                Podium(teams = ranked)
            }

            Column(
                modifier = Modifier
                    .padding(horizontal = ScreenPadding)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val resultText = resultShareText(finalState, winner)
                val chooserTitle = stringResource(R.string.share_chooser)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ShareAction(
                        icon = Icons.Rounded.Share,
                        label = stringResource(R.string.share_result),
                        onClick = { context.shareText(resultText, chooserTitle) },
                    )
                    ShareAction(
                        icon = Icons.Rounded.QrCode2,
                        label = stringResource(R.string.invite_friends),
                        onClick = { inviteVisible = true },
                    )
                }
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

    if (inviteVisible) InviteSheet(onDismiss = { inviteVisible = false })
}

/** "🏆 Pobjednik …", the standings, and the Play link — what lands in the group chat. */
@Composable
private fun resultShareText(state: GameState, winner: Team?): String {
    val headline = if (winner != null) {
        stringResource(R.string.result_winner, winner.name)
    } else {
        stringResource(R.string.result_no_winner)
    }
    val footer = stringResource(R.string.result_footer, playLink(ShareCampaign.Result))
    return "$headline\n\n${scoreLines(state.teams)}\n\n$footer"
}

/** A quiet icon-and-label action, so the two big buttons below stay the obvious next step. */
@Composable
private fun ShareAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = AliasColors.PrimaryGlow),
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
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

/**
 * A bottom-aligned bar for each of the top [PodiumColumnCount] teams, tallest (the winner) first
 * and scaled against the top score, then a plain ranked list for everyone below them.
 *
 * [teams] must already be sorted by score, descending.
 */
@Composable
private fun Podium(teams: List<Team>) {
    if (teams.isEmpty()) return
    val maxScore = teams.maxOf { it.score }
    val columns = teams.take(PodiumColumnCount)
    val rest = teams.drop(PodiumColumnCount)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PodiumSpacing),
            verticalAlignment = Alignment.Bottom,
        ) {
            columns.forEachIndexed { index, team ->
                PodiumColumn(
                    team = team,
                    index = index,
                    maxScore = maxScore,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (rest.isNotEmpty()) {
            Spacer(modifier = Modifier.height(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                rest.forEachIndexed { index, team ->
                    RankRow(team = team, rank = PodiumColumnCount + index + 1, index = index)
                }
            }
        }
    }
}

@Composable
private fun PodiumColumn(
    team: Team,
    index: Int,
    maxScore: Int,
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

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(PodiumStageHeight),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TeamAvatar(team = team, size = PodiumAvatarSize)
                Spacer(modifier = Modifier.height(PodiumAvatarGap))
                Box(
                    modifier = Modifier
                        .width(PodiumAvatarSize * PodiumBarWidthRatio)
                        .barHeight { targetHeight * grow.value }
                        .background(teamColor, PodiumBarShape),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${team.score}",
            style = MaterialTheme.typography.titleLarge,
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
 * One line of the also-rans under the podium. No bar — just the placing — and it fades in after the
 * last podium column has been dealt, so the eye finishes on the bars before the list arrives.
 *
 * The alpha is held in an [Animatable] read inside [Modifier.graphicsLayer], so the fade runs in the
 * draw phase and the row keeps its layout slot from the start rather than popping into the column.
 */
@Composable
private fun RankRow(team: Team, rank: Int, index: Int) {
    val alpha = remember(team.id) { Animatable(0f) }
    LaunchedEffect(team.id, index) {
        delay((PodiumColumnCount + index) * PodiumStaggerMillis)
        alpha.animateTo(1f, animationSpec = tween(Motion.Normal))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { this.alpha = alpha.value },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$rank.",
            style = MaterialTheme.typography.bodyLarge,
            color = AliasColors.Muted,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(RankNumberWidth),
        )
        TeamAvatar(team = team, size = RankAvatarSize)
        Text(
            text = team.name,
            style = MaterialTheme.typography.bodyLarge,
            color = AliasColors.OnBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "${team.score}",
            style = MaterialTheme.typography.titleLarge,
            color = AliasColors.OnBackground,
            maxLines = 1,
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
        Team(id = "e", name = "Vukovi", player1 = "Maja", player2 = "Ivan", colorIndex = 4, emoji = "🐯", score = 9, turnsPlayed = 5),
        Team(id = "f", name = "Kornjače", player1 = "Lea", player2 = "Filip", colorIndex = 5, emoji = "🐧", score = 4, turnsPlayed = 5),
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
