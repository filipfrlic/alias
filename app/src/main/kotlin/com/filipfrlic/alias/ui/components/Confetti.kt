package com.filipfrlic.alias.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme
import com.filipfrlic.alias.ui.theme.TeamColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val ParticleCount = 120
private const val MinParticleDp = 6f
private const val MaxParticleDp = 12f

/** Downward acceleration, in dp per second squared. */
private const val GravityDpPerSecond2 = 1800f

private const val MinSpeedDp = 700f
private const val MaxSpeedDp = 1500f

/** Launch angles, degrees, screen coordinates (negative is upward). A fan around straight up. */
private const val FanStartDegrees = -158.0
private const val FanEndDegrees = -22.0

private const val MinRotationSpeed = -540f
private const val MaxRotationSpeed = 540f

/** Per-second fraction of horizontal speed bled off to air resistance. */
private const val HorizontalDrag = 0.9f

private const val MinSwayFrequency = 1.5f
private const val MaxSwayFrequency = 4.5f
private const val MinSwayAmplitudeDp = 10f
private const val MaxSwayAmplitudeDp = 45f

/** Progress at which particles start fading; the last 30 % of the run. */
private const val FadeStart = 0.7f

/** Sentinel meaning "not running"; nothing is drawn. */
private const val IdleProgress = -1f

private const val NanosPerSecond = 1_000_000_000.0
private const val NanosPerMilli = 1_000_000L

/**
 * Full-bleed confetti burst. Particles spawn at the top centre when [trigger] flips to true, fan
 * upward, fall under gravity and fade away over the last 30 % of [durationMillis].
 *
 * The simulation is driven by [withFrameNanos] and the particle store is a plain list; only the
 * `progress` state is read from the draw lambda, which is what invalidates the canvas each frame.
 */
@Composable
fun Confetti(
    trigger: Boolean,
    modifier: Modifier = Modifier,
    durationMillis: Int = 3000,
) {
    val pxPerDp = with(LocalDensity.current) { 1.dp.toPx() }
    val particles = remember { mutableListOf<ConfettiParticle>() }
    var progress by remember { mutableFloatStateOf(IdleProgress) }

    LaunchedEffect(trigger, durationMillis, pxPerDp) {
        if (!trigger || durationMillis <= 0) {
            particles.clear()
            progress = IdleProgress
            return@LaunchedEffect
        }
        particles.clear()
        particles.addAll(spawnParticles(pxPerDp))
        progress = 0f

        val startNanos = withFrameNanos { it }
        var previousNanos = startNanos
        while (true) {
            val nowNanos = withFrameNanos { it }
            val deltaSeconds = ((nowNanos - previousNanos) / NanosPerSecond).toFloat()
            previousNanos = nowNanos
            val elapsedMillis = (nowNanos - startNanos) / NanosPerMilli
            if (elapsedMillis >= durationMillis) break
            particles.forEach { particle -> particle.advance(deltaSeconds, pxPerDp) }
            progress = (elapsedMillis.toFloat() / durationMillis).coerceIn(0f, 1f)
        }
        particles.clear()
        progress = IdleProgress
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val current = progress
        if (current < 0f) return@Canvas
        val fade = if (current > FadeStart) {
            ((1f - current) / (1f - FadeStart)).coerceIn(0f, 1f)
        } else {
            1f
        }
        val originX = size.width / 2f
        particles.forEach { particle ->
            val centerX = originX + particle.x
            val centerY = particle.y
            val offscreen = centerY - particle.height > size.height ||
                centerX + particle.width < 0f ||
                centerX - particle.width > size.width
            if (!offscreen) {
                rotate(degrees = particle.rotation, pivot = Offset(centerX, centerY)) {
                    drawRect(
                        color = particle.color,
                        topLeft = Offset(centerX - particle.width / 2f, centerY - particle.height / 2f),
                        size = Size(particle.width, particle.height),
                        alpha = fade,
                    )
                }
            }
        }
    }
}

/** One paper rectangle. Positions are in px; [x] is relative to the horizontal centre. */
private class ConfettiParticle(
    val color: Color,
    val width: Float,
    val height: Float,
    var x: Float,
    var y: Float,
    private var velocityX: Float,
    private var velocityY: Float,
    var rotation: Float,
    private val rotationSpeed: Float,
    private val swayFrequency: Float,
    private val swayAmplitude: Float,
) {
    private var age = 0f

    fun advance(deltaSeconds: Float, pxPerDp: Float) {
        age += deltaSeconds
        velocityY += GravityDpPerSecond2 * pxPerDp * deltaSeconds
        velocityX -= velocityX * HorizontalDrag * deltaSeconds
        val sway = sin(age * swayFrequency) * swayAmplitude * pxPerDp
        x += (velocityX + sway) * deltaSeconds
        y += velocityY * deltaSeconds
        rotation += rotationSpeed * deltaSeconds
    }
}

private fun spawnParticles(pxPerDp: Float): List<ConfettiParticle> = List(ParticleCount) {
    val radians = (Random.nextDouble(FanStartDegrees, FanEndDegrees) * PI / 180.0).toFloat()
    val speed = Random.nextFloat(MinSpeedDp, MaxSpeedDp) * pxPerDp
    ConfettiParticle(
        color = TeamColors[Random.nextInt(TeamColors.size)],
        width = Random.nextFloat(MinParticleDp, MaxParticleDp) * pxPerDp,
        height = Random.nextFloat(MinParticleDp, MaxParticleDp) * pxPerDp,
        x = 0f,
        y = 0f,
        velocityX = cos(radians) * speed,
        velocityY = sin(radians) * speed,
        rotation = Random.nextFloat() * 360f,
        rotationSpeed = Random.nextFloat(MinRotationSpeed, MaxRotationSpeed),
        swayFrequency = Random.nextFloat(MinSwayFrequency, MaxSwayFrequency),
        swayAmplitude = Random.nextFloat(MinSwayAmplitudeDp, MaxSwayAmplitudeDp),
    )
}

private fun Random.nextFloat(from: Float, until: Float): Float =
    from + nextFloat() * (until - from)

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E)
@Composable
private fun ConfettiPreview() {
    AliasTheme {
        Box(
            modifier = Modifier
                .background(AliasColors.Background)
                .fillMaxWidth()
                .height(320.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Igra je gotova!",
                style = MaterialTheme.typography.headlineMedium,
                color = AliasColors.OnBackground,
                modifier = Modifier.padding(16.dp),
            )
            Confetti(trigger = true)
        }
    }
}
