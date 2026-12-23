package com.filipfrlic.alias.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.filipfrlic.alias.domain.model.Team
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme
import com.filipfrlic.alias.ui.theme.Motion
import com.filipfrlic.alias.ui.theme.TeamColors

private val RowShape = RoundedCornerShape(20.dp)
private val BarHeight = 10.dp

/** One row per team: avatar, name, progress toward [target], score. */
@Composable
fun ScoreBoard(
    teams: List<Team>,
    highlightTeamId: String?,
    target: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        teams.forEach { team ->
            // Keyed so the bar's animation state follows the team across reorders instead of
            // staying pinned to the slot index.
            key(team.id) {
                ScoreBoardRow(
                    team = team,
                    target = target,
                    highlighted = team.id == highlightTeamId,
                )
            }
        }
    }
}

@Composable
private fun ScoreBoardRow(
    team: Team,
    target: Int,
    highlighted: Boolean,
) {
    val teamColor = TeamColors[team.colorIndex.mod(TeamColors.size)]
    val fraction = if (target > 0) (team.score.toFloat() / target.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = Motion.bouncy(),
        label = "ScoreBoardBar",
    )
    // The track has to stay visible against whichever background this row sits on.
    val trackColor = if (highlighted) AliasColors.Surface else AliasColors.SurfaceHigh

    Row(
        modifier = Modifier
            .fillMaxWidth()
            // One TalkBack stop per team, read as "name, score": the avatar clears its own
            // semantics and the progress bar carries none, so merging leaves exactly those two.
            .semantics(mergeDescendants = true) {}
            .background(
                color = if (highlighted) AliasColors.SurfaceHigh else Color.Transparent,
                shape = RowShape,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TeamAvatar(team = team, size = 40.dp)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = team.name,
                style = MaterialTheme.typography.bodyLarge,
                color = if (highlighted) AliasColors.OnBackground else AliasColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(BarHeight)
                    .background(trackColor, CircleShape),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        // Measured manually rather than with fillMaxWidth(fraction) because a bouncy
                        // spring overshoots past 1f, which fillMaxWidth(fraction) rejects.
                        .barWidth(animatedFraction)
                        .background(teamColor, CircleShape),
                )
            }
        }

        Text(
            text = "${team.score}",
            style = MaterialTheme.typography.titleLarge,
            color = if (highlighted) teamColor else AliasColors.OnBackground,
            maxLines = 1,
        )
    }
}

/**
 * Lays the fill out at [fraction] of the incoming max width, clamping so an overshooting bouncy
 * spring (which can swing past 1f and below 0f) never produces a negative or oversized bar.
 */
private fun Modifier.barWidth(fraction: Float): Modifier = layout { measurable, constraints ->
    val maxWidth = constraints.maxWidth
    val width = (maxWidth * fraction.coerceIn(0f, 1f)).toInt().coerceIn(0, maxWidth)
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(width, placeable.height) { placeable.placeRelative(0, 0) }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E)
@Composable
private fun ScoreBoardPreview() {
    val teams = listOf(
        Team(id = "a", name = "Lisice", player1 = "Ana", player2 = "Marko", colorIndex = 0, emoji = "🦊", score = 34),
        Team(id = "b", name = "Hobotnice", player1 = "Iva", player2 = "Luka", colorIndex = 1, emoji = "🐙", score = 21),
        Team(id = "c", name = "Pčele", player1 = "Sara", player2 = "Petar", colorIndex = 2, emoji = "🐝", score = 47),
    )
    AliasTheme {
        Box(
            modifier = Modifier
                .background(AliasColors.Background)
                .padding(16.dp),
        ) {
            ScoreBoard(teams = teams, highlightTeamId = "b", target = 50)
        }
    }
}
