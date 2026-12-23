package com.filipfrlic.alias.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.filipfrlic.alias.domain.model.Team
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme

/**
 * Design-time gallery of every shared component. This file is preview-only: nothing here ships in
 * the running app, which is why it is the one place with literal Croatian copy.
 */
@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E, heightDp = 1800, widthDp = 400)
@Composable
private fun ComponentsGalleryPreview() {
    val teams = listOf(
        Team("a", "Lisice", "Ana", "Marko", colorIndex = 0, emoji = "🦊", score = 34),
        Team("b", "Hobotnice", "Iva", "Luka", colorIndex = 1, emoji = "🐙", score = 21),
        Team("c", "Pčele", "Sara", "Petar", colorIndex = 2, emoji = "🐝", score = 47),
    )

    AliasTheme {
        Box(modifier = Modifier.background(AliasColors.Background)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                GallerySection("GlowButton")
                GlowButton(text = "Nova igra", onClick = {})
                GlowButton(text = "Točno", onClick = {}, variant = GlowVariant.Correct)
                GlowButton(text = "Preskoči", onClick = {}, variant = GlowVariant.Skip)
                GlowButton(text = "Nastavi igru", onClick = {}, variant = GlowVariant.Ghost)
                GlowButton(text = "Pokreni igru", onClick = {}, enabled = false)

                GallerySection("Stepper")
                var points by remember { mutableIntStateOf(50) }
                Stepper(
                    value = points,
                    onValueChange = { points = it },
                    range = 10..200,
                    step = 5,
                    label = "Bodovi za pobjedu",
                    decreaseContentDescription = "Smanji bodove",
                    increaseContentDescription = "Povećaj bodove",
                )
                var seconds by remember { mutableIntStateOf(60) }
                Stepper(
                    value = seconds,
                    onValueChange = { seconds = it },
                    range = 30..180,
                    step = 10,
                    label = "Trajanje runde",
                    format = { "$it s" },
                    decreaseContentDescription = "Skrati rundu",
                    increaseContentDescription = "Produlji rundu",
                )

                GallerySection("CountdownRing")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CountdownRing(secondsLeft = 45, totalSeconds = 60, modifier = Modifier.size(120.dp))
                    CountdownRing(secondsLeft = 3, totalSeconds = 60, modifier = Modifier.size(120.dp))
                }

                GallerySection("TeamAvatar")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    teams.forEach { TeamAvatar(team = it) }
                    TeamAvatar(team = teams[0], size = 64.dp)
                }

                GallerySection("ScoreBoard")
                ScoreBoard(teams = teams, highlightTeamId = "b", target = 50)

                GallerySection("WordCard")
                WordCard(word = "Slon", tint = AliasColors.Correct, offsetX = 0f)
                WordCard(word = "Neprikosnoveno", tint = AliasColors.Skip, offsetX = -120f)

                GallerySection("Confetti")
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .background(AliasColors.Surface),
                ) {
                    Confetti(trigger = true)
                }
            }
        }
    }
}

@Composable
private fun GallerySection(title: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HorizontalDivider(color = AliasColors.SurfaceHigh)
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = AliasColors.Muted,
        )
    }
}
