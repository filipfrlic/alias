package com.filipfrlic.alias.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme
import com.filipfrlic.alias.ui.theme.Motion

private val DefaultRingSize = 160.dp
private val RingStroke = 12.dp

/** Slightly under one second so the arc is still gliding when the next tick lands. */
private const val SweepAnimationMillis = 950
private const val UrgentPulseMillis = 520
private const val UrgentPulseScale = 1.06f
private const val StartAngleTop = -90f

/**
 * Circular round timer. The arc shrinks clockwise from 12 o'clock and is animated linearly so it
 * glides between whole-second ticks instead of stepping.
 *
 * The default [contentDescription] is just the number; callers are expected to override it with a
 * localised phrase via `Modifier.semantics`.
 */
@Composable
fun CountdownRing(
    secondsLeft: Int,
    totalSeconds: Int,
    modifier: Modifier = Modifier,
    urgent: Boolean = secondsLeft <= 5,
) {
    val fraction = if (totalSeconds > 0) {
        (secondsLeft.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val sweep by animateFloatAsState(
        targetValue = fraction * 360f,
        animationSpec = tween(durationMillis = SweepAnimationMillis, easing = LinearEasing),
        label = "CountdownSweep",
    )

    // Only subscribe to an infinite transition while it is actually needed.
    val pulse = if (urgent) urgentPulseScale() else 1f
    val progressColor = if (urgent) AliasColors.Skip else AliasColors.PrimaryGlow

    Box(
        modifier = Modifier
            .size(DefaultRingSize)
            .then(modifier)
            .graphicsLayer {
                scaleX = pulse
                scaleY = pulse
            }
            // Merged so the centre number is announced once, as this description.
            .semantics(mergeDescendants = true) { contentDescription = "$secondsLeft" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = RingStroke.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)

            drawArc(
                color = AliasColors.SurfaceHigh,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = stroke,
            )
            if (sweep > 0f) {
                drawArc(
                    color = progressColor,
                    startAngle = StartAngleTop,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = stroke,
                )
            }
        }

        AnimatedContent(
            targetState = secondsLeft,
            transitionSpec = {
                // Counting down: the new number drops in from above.
                (slideInVertically { height -> -height } + fadeIn(tween(Motion.Fast)))
                    .togetherWith(slideOutVertically { height -> height } + fadeOut(tween(Motion.Fast)))
            },
            label = "CountdownNumber",
        ) { value ->
            Text(
                text = "$value",
                style = MaterialTheme.typography.displayMedium,
                color = if (urgent) AliasColors.Skip else AliasColors.OnBackground,
                maxLines = 1,
            )
        }
    }
}

/** 1f..[UrgentPulseScale] heartbeat while the timer is running out. */
@Composable
private fun urgentPulseScale(): Float {
    val transition = rememberInfiniteTransition(label = "CountdownUrgentPulse")
    val scale by transition.animateFloat(
        initialValue = 1f,
        targetValue = UrgentPulseScale,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = UrgentPulseMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "CountdownUrgentPulseScale",
    )
    return scale
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E)
@Composable
private fun CountdownRingPreview() {
    AliasTheme {
        Row(
            modifier = Modifier
                .background(AliasColors.Background)
                .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CountdownRing(secondsLeft = 45, totalSeconds = 60)
            CountdownRing(secondsLeft = 3, totalSeconds = 60, modifier = Modifier.size(120.dp))
        }
    }
}
