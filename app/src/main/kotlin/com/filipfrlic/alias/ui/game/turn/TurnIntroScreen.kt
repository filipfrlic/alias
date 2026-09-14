package com.filipfrlic.alias.ui.game.turn

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.filipfrlic.alias.R
import com.filipfrlic.alias.domain.model.GamePhase
import com.filipfrlic.alias.domain.model.GameSettings
import com.filipfrlic.alias.domain.model.GameState
import com.filipfrlic.alias.domain.model.Team
import com.filipfrlic.alias.ui.components.ScoreBoard
import com.filipfrlic.alias.ui.components.TeamAvatar
import com.filipfrlic.alias.ui.components.GlowButton
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme
import com.filipfrlic.alias.ui.theme.Motion
import com.filipfrlic.alias.ui.theme.TeamColors

/** Height of the team-colour glow painted behind the top of the screen. */
private val GlowHeight = 280.dp

/** Alpha of the top glow, per brief. */
private const val GlowAlpha = 0.35f

/** Alpha of the full-screen scrim shown while the 3-2-1 countdown runs. */
private const val ScrimAlpha = 0.85f

/** Stagger between the "Objašnjava" and "Pogađa" rows sliding in from the left. */
private const val RoleRowStaggerMillis = 100

/**
 * The screen shown right before a team's turn: who is explaining, who is guessing, the current
 * standings and a "Kreni" button to start. While [preCountdown] is non-null a full-screen scrim
 * with the "3, 2, 1" lead-in covers everything and the button is disabled; [AliasNavHost] moves on
 * to [com.filipfrlic.alias.ui.navigation.PlayRoute] once the underlying phase reaches
 * [GamePhase.PLAYING].
 */
@Composable
fun TurnIntroScreen(
    state: GameState,
    preCountdown: Int?,
    onBegin: () -> Unit,
    onAbandon: () -> Unit,
) {
    var showAbandonDialog by remember { mutableStateOf(false) }
    // Disabled during the "3, 2, 1" lead-in: a back-press must not be able to interrupt it (the
    // full-screen scrim below independently blocks taps on the abandon icon and "Kreni").
    BackHandler(enabled = preCountdown == null) { showAbandonDialog = true }

    val team = state.currentTeam
    val teamColor = TeamColors[team.colorIndex.mod(TeamColors.size)]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AliasColors.Background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(GlowHeight)
                .align(Alignment.TopCenter)
                .background(
                    Brush.radialGradient(
                        colors = listOf(teamColor.copy(alpha = GlowAlpha), Color.Transparent),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp),
        ) {
            // Scrollable so a game with up to 8 teams (a tall ScoreBoard) never collapses the
            // avatar/name/role rows above it to zero height; only the "Kreni" button stays pinned.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                TopBar(
                    roundNumber = state.roundNumber,
                    abandonEnabled = preCountdown == null,
                    onAbandonClick = { showAbandonDialog = true },
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TeamAvatar(team = team, size = 88.dp)
                    Spacer(modifier = Modifier.height(12.dp))
                    TeamNameLabel(name = team.name)
                    Spacer(modifier = Modifier.height(28.dp))
                    RoleRow(label = stringResource(R.string.explains), name = team.explainer, delayMillis = 0)
                    Spacer(modifier = Modifier.height(10.dp))
                    RoleRow(
                        label = stringResource(R.string.guesses),
                        name = team.guesser,
                        delayMillis = RoleRowStaggerMillis,
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                ScoreBoard(
                    teams = state.teams,
                    highlightTeamId = team.id,
                    target = state.settings.pointsToWin,
                )
            }

            GlowButton(
                text = stringResource(R.string.go),
                onClick = onBegin,
                enabled = preCountdown == null,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }

        if (preCountdown != null) {
            PreCountdownScrim(number = preCountdown)
        }

        if (showAbandonDialog) {
            AbandonDialog(
                onConfirm = {
                    showAbandonDialog = false
                    onAbandon()
                },
                onDismiss = { showAbandonDialog = false },
            )
        }
    }
}

@Composable
private fun TopBar(roundNumber: Int, abandonEnabled: Boolean, onAbandonClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .background(AliasColors.SurfaceHigh, RoundedCornerShape(percent = 50))
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Text(
                text = stringResource(R.string.round_n, roundNumber),
                style = MaterialTheme.typography.titleMedium,
                color = AliasColors.OnBackground,
            )
        }

        // Disabled during the pre-countdown so a tap cannot open the abandon dialog mid lead-in;
        // the full-screen scrim also blocks the tap, this is belt-and-suspenders for a11y taps.
        IconButton(onClick = onAbandonClick, enabled = abandonEnabled) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_abandon),
                tint = AliasColors.Muted,
            )
        }
    }
}

/** The team's name, scaling and fading in the moment this screen first appears. */
@Composable
private fun TeamNameLabel(name: String) {
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = visibleState,
        enter = scaleIn(animationSpec = Motion.bouncy()) + fadeIn(),
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.displayMedium,
            color = AliasColors.OnBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** One "Objašnjava" / "Pogađa" line, sliding in from the left after [delayMillis]. */
@Composable
private fun RoleRow(label: String, name: String, delayMillis: Int) {
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = visibleState,
        enter = slideInHorizontally(
            animationSpec = tween(durationMillis = Motion.Normal, delayMillis = delayMillis, easing = Motion.Emphasized),
            initialOffsetX = { -it },
        ) + fadeIn(animationSpec = tween(durationMillis = Motion.Normal, delayMillis = delayMillis)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            // fillMaxWidth bounds the row so the name below can actually be given a maxWidth to
            // ellipsize against; spacedBy(_, CenterHorizontally) keeps the short-name look centred.
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = AliasColors.Muted,
            )
            Text(
                text = name,
                style = MaterialTheme.typography.titleLarge,
                color = AliasColors.OnBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // fill = false: the name only claims the row's remaining width when it would
                // otherwise overflow, instead of stretching past its natural width for short names.
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/**
 * Full-screen "3, 2, 1" lead-in painted over the whole turn-intro layout. Blocks every tap so
 * nothing underneath (the abandon icon, "Kreni") reacts while it is up.
 */
@Composable
private fun PreCountdownScrim(number: Int) {
    // AnimatedContent only animates a transition, not the state it mounts with — starting this at
    // null and stepping it to `number` a moment later (rather than seeding it with `number`
    // directly) means even the very first digit ("3") plays the same pop-in as every digit after
    // it, instead of appearing fully formed.
    var shown by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(number) { shown = number }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AliasColors.Background.copy(alpha = ScrimAlpha))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = shown,
            transitionSpec = {
                (scaleIn(initialScale = 0.5f, animationSpec = Motion.bouncy()) + fadeIn())
                    .togetherWith(scaleOut(targetScale = 0.5f) + fadeOut())
            },
            label = "PreCountdown",
        ) { digit ->
            if (digit != null) {
                Text(
                    text = digit.toString(),
                    style = MaterialTheme.typography.displayLarge,
                    color = AliasColors.OnBackground,
                )
            }
        }
    }
}

@Composable
private fun AbandonDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AliasColors.Surface,
        title = { Text(stringResource(R.string.abandon_title)) },
        text = { Text(stringResource(R.string.abandon_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.abandon_confirm), color = AliasColors.Skip)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.abandon_cancel))
            }
        },
    )
}

private fun previewState(phase: GamePhase = GamePhase.TURN_INTRO): GameState = GameState(
    teams = listOf(
        Team(id = "a", name = "Lisice", player1 = "Ana", player2 = "Marko", colorIndex = 0, emoji = "🦊", score = 34),
        Team(id = "b", name = "Hobotnice", player1 = "Iva", player2 = "Luka", colorIndex = 1, emoji = "🐙", score = 21),
        Team(id = "c", name = "Pčele", player1 = "Sara", player2 = "Petar", colorIndex = 2, emoji = "🐝", score = 47),
    ),
    settings = GameSettings(),
    currentTeamIndex = 0,
    phase = phase,
    pool = emptyList(),
    deck = emptyList(),
    reshuffles = 0,
    seed = 0L,
    currentWord = null,
    roundWords = emptyList(),
)

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E)
@Composable
private fun TurnIntroScreenPreview() {
    AliasTheme {
        TurnIntroScreen(
            state = previewState(),
            preCountdown = null,
            onBegin = {},
            onAbandon = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E)
@Composable
private fun TurnIntroScreenCountdownPreview() {
    AliasTheme {
        TurnIntroScreen(
            state = previewState(),
            preCountdown = 3,
            onBegin = {},
            onAbandon = {},
        )
    }
}
