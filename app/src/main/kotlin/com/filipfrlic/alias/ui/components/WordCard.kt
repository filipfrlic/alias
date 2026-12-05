package com.filipfrlic.alias.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme
import kotlin.math.abs
import kotlin.math.min

private val CardShape = RoundedCornerShape(28.dp)

/**
 * Drag distance, in px, at which the card is fully tinted. Internal because a card sent away by a
 * button tap rather than a swipe is pinned exactly this far out, so that it leaves fully tinted:
 * PlayScreen has to pin it to the same number the card tints against.
 */
internal const val FullTintOffset = 300f

/** Drag distance, in px, that corresponds to one degree of tilt. */
private const val PxPerDegree = 40f

private const val MaxFontSizeSp = 64f
private const val MinFontSizeSp = 28f
private const val FontStepSp = 4f
private const val LineHeightRatio = 1.1f
private const val MaxWordLines = 2

/**
 * The swipeable word card.
 *
 * [offsetX] is the live horizontal drag in px, owned by the caller (typically an `Animatable`); the
 * card translates, tilts and tints itself from it. The word shrinks from [MaxFontSizeSp] in
 * [FontStepSp] steps until it fits on [MaxWordLines] lines without a line break inside a word
 * ("organizirat / i"), never below [MinFontSizeSp].
 */
@Composable
fun WordCard(
    word: String,
    tint: Color,
    offsetX: Float,
    modifier: Modifier = Modifier,
) {
    val tintFraction = min(1f, abs(offsetX) / FullTintOffset)
    val surface = lerp(AliasColors.Surface, tint, tintFraction)

    // Reset the search whenever the word changes; each word measures its own best size.
    var fontSizeSp by remember(word) { mutableFloatStateOf(MaxFontSizeSp) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = offsetX
                rotationZ = offsetX / PxPerDegree
            }
            .background(surface, CardShape)
            .defaultMinSize(minHeight = 200.dp)
            .padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = word,
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp * LineHeightRatio).sp,
            ),
            color = AliasColors.OnBackground,
            textAlign = TextAlign.Center,
            maxLines = MaxWordLines,
            onTextLayout = { result ->
                val lineEnds = (0 until result.lineCount - 1).map { result.getLineEnd(it) }
                val tooBig = result.hasVisualOverflow || breaksInsideWord(word, lineEnds)
                if (tooBig && fontSizeSp > MinFontSizeSp) {
                    fontSizeSp = (fontSizeSp - FontStepSp).coerceAtLeast(MinFontSizeSp)
                }
            },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E)
@Composable
private fun WordCardPreview() {
    AliasTheme {
        Column(
            modifier = Modifier
                .background(AliasColors.Background)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            WordCard(word = "Slon", tint = AliasColors.Correct, offsetX = 0f)
            WordCard(word = "Točno", tint = AliasColors.Correct, offsetX = 180f)
            WordCard(word = "Neprikosnoveno", tint = AliasColors.Skip, offsetX = -120f)
        }
    }
}

/**
 * True when a soft line break (at one of [lineEnds], the exclusive end offset of every line but
 * the last) splits a word rather than falling on a space or after a hyphen. A word card must never
 * read "organizirat / i": the explainer has to take the word in at a glance.
 */
internal fun breaksInsideWord(text: String, lineEnds: List<Int>): Boolean = lineEnds.any { end ->
    end in 1 until text.length && !text[end - 1].isWhitespace() && text[end - 1] != '-' && !text[end].isWhitespace()
}
