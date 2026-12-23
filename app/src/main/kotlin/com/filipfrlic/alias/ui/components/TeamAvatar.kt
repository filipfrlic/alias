package com.filipfrlic.alias.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import com.filipfrlic.alias.domain.model.Team
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme
import com.filipfrlic.alias.ui.theme.TeamColors

/** Fraction of the avatar diameter used for the emoji glyph. */
private const val EmojiSizeRatio = 0.48f

/** Circular team badge: the team colour as the disc, the team emoji as the glyph. */
@Composable
fun TeamAvatar(
    team: Team,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val color = TeamColors[team.colorIndex.mod(TeamColors.size)]
    // Converted through Density so the glyph keeps its proportion of the disc instead of growing
    // with the user's font scale and spilling out of the circle.
    val emojiSize = with(LocalDensity.current) { (size * EmojiSizeRatio).toSp() }
    Box(
        modifier = modifier
            .size(size)
            .background(color, CircleShape)
            .border(size * 0.05f, AliasColors.OnBackground.copy(alpha = 0.14f), CircleShape)
            // Decorative: the team name is always rendered next to it by the caller.
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = team.emoji,
            style = TextStyle(fontSize = emojiSize, textAlign = TextAlign.Center),
            maxLines = 1,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E)
@Composable
private fun TeamAvatarPreview() {
    val emojis = listOf("🦊", "🐙", "🐝", "🦄", "🐸", "🐳", "🦁", "🐧")
    AliasTheme {
        Row(
            modifier = Modifier
                .background(AliasColors.Background)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            emojis.forEachIndexed { index, emoji ->
                TeamAvatar(
                    team = Team(
                        id = "t$index",
                        name = "Tim ${index + 1}",
                        player1 = "Ana",
                        player2 = "Marko",
                        colorIndex = index,
                        emoji = emoji,
                    ),
                    size = if (index == 0) 64.dp else 40.dp,
                )
            }
        }
    }
}
