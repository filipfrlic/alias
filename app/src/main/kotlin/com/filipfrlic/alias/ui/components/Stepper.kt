package com.filipfrlic.alias.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme
import com.filipfrlic.alias.ui.theme.Motion

/**
 * Label + [-] value [+] row for an integer setting.
 *
 * [decreaseContentDescription] / [increaseContentDescription] should be given localised strings by
 * the caller; the defaults are the bare glyphs so the buttons are never unlabelled.
 */
@Composable
fun Stepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    step: Int,
    label: String,
    format: (Int) -> String = { it.toString() },
    decreaseContentDescription: String = "−",
    increaseContentDescription: String = "+",
    modifier: Modifier = Modifier,
) {
    // Enabled whenever there is any headroom left, not a whole step: a value that sits off-step
    // still has somewhere to go, and the click coerces it back into range.
    val canDecrease = value > range.first
    val canIncrease = value < range.last

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = AliasColors.OnBackground,
            modifier = Modifier.weight(1f),
        )

        FilledTonalIconButton(
            onClick = { onValueChange((value - step).coerceIn(range)) },
            enabled = canDecrease,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = AliasColors.SurfaceHigh,
                contentColor = AliasColors.OnBackground,
            ),
        ) {
            Icon(Icons.Rounded.Remove, contentDescription = decreaseContentDescription)
        }

        AnimatedContent(
            targetState = value,
            transitionSpec = {
                // Increasing: the new number rises in from below and the old one leaves upward.
                val increasing = targetState > initialState
                val direction = if (increasing) 1 else -1
                val enter = slideInVertically { height -> height * direction } +
                    fadeIn(tween(Motion.Fast))
                val exit = slideOutVertically { height -> -height * direction } +
                    fadeOut(tween(Motion.Fast))
                (enter togetherWith exit) using SizeTransform(clip = false)
            },
            label = "StepperValue",
        ) { animatedValue ->
            Text(
                text = format(animatedValue),
                style = MaterialTheme.typography.titleLarge,
                color = AliasColors.OnBackground,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.widthIn(min = 72.dp),
            )
        }

        FilledTonalIconButton(
            onClick = { onValueChange((value + step).coerceIn(range)) },
            enabled = canIncrease,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = AliasColors.SurfaceHigh,
                contentColor = AliasColors.OnBackground,
            ),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = increaseContentDescription)
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E)
@Composable
private fun StepperPreview() {
    AliasTheme {
        var points by remember { mutableIntStateOf(50) }
        var seconds by remember { mutableIntStateOf(60) }
        Column(
            modifier = Modifier
                .background(AliasColors.Background)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Stepper(
                value = points,
                onValueChange = { points = it },
                range = 10..200,
                step = 5,
                label = "Bodovi za pobjedu",
                decreaseContentDescription = "Smanji bodove",
                increaseContentDescription = "Povećaj bodove",
            )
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
            // Both ends of the range: buttons disable themselves.
            Box {
                Stepper(
                    value = 200,
                    onValueChange = {},
                    range = 10..200,
                    step = 5,
                    label = "Na gornjoj granici",
                )
            }
        }
    }
}
