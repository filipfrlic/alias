package com.filipfrlic.alias.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme
import com.filipfrlic.alias.ui.theme.Motion

/** Visual role of a [GlowButton]; picks the ring / glow colour. */
enum class GlowVariant { Primary, Correct, Skip, Ghost }

private val ButtonHeight = 56.dp
private val RingWidth = 3.dp
private val GlowSpread = 8.dp
private val GhostOutline = 1.dp

private const val RingRotationMillis = 4000
private const val PressedScale = 0.94f
private const val DisabledAlpha = 0.4f
private const val GlowAlpha = 0.35f

/** Number of concentric passes used to fake a blur for the outer glow. */
private const val GlowLayers = 6

/** Sum of the linear layer weights 1..[GlowLayers], used to normalise the glow alphas. */
private const val GlowWeightSum = GlowLayers * (GlowLayers + 1) / 2f

/**
 * Pill button with a rotating sweep-gradient ring and a soft outer glow.
 *
 * The ring is drawn as a full-bleed rotating sweep gradient that is clipped to the pill and then
 * covered by an inset solid fill, so only a [RingWidth] border of the gradient stays visible.
 */
@Composable
fun GlowButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: GlowVariant = GlowVariant.Primary,
) {
    val shape = RoundedCornerShape(percent = 50)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) PressedScale else 1f,
        animationSpec = Motion.bouncy(),
        label = "GlowButtonScale",
    )

    val ringed = variant != GlowVariant.Ghost
    // Held as State and only unwrapped inside drawBehind: reading .value here would make every
    // enabled button recompose once per frame. Disabled buttons subscribe to no transition at all.
    val angle: State<Float> = if (ringed && enabled) {
        rotatingRingAngle()
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val accent = variant.accentColor()
    val ringBrushColors = remember(variant) { variant.ringStops() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(ButtonHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else DisabledAlpha
            }
            .then(
                if (ringed) {
                    Modifier.drawBehind { drawOuterGlow(accent, GlowSpread.toPx()) }
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .then(
                if (ringed) {
                    Modifier.drawBehind {
                        drawRotatingRing(
                            colors = ringBrushColors,
                            angleDegrees = angle.value,
                            ringWidthPx = RingWidth.toPx(),
                            fill = AliasColors.Surface,
                        )
                    }
                } else {
                    Modifier.border(GhostOutline, AliasColors.Muted, shape)
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accent),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            color = AliasColors.OnBackground,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Ring / glow / ripple colour for a variant. Ghost borrows [AliasColors.Muted]. */
private fun GlowVariant.accentColor(): Color = when (this) {
    GlowVariant.Primary -> AliasColors.Primary
    GlowVariant.Correct -> AliasColors.Correct
    GlowVariant.Skip -> AliasColors.Skip
    GlowVariant.Ghost -> AliasColors.Muted
}

/**
 * Sweep-gradient stops for the ring. First and last stop are identical so the sweep has no seam at
 * the 0°/360° wrap. Primary sweeps Primary -> PrimaryGlow; the semantic variants stay single-hue.
 */
private fun GlowVariant.ringStops(): List<Color> {
    val base = accentColor()
    val highlight = if (this == GlowVariant.Primary) AliasColors.PrimaryGlow else base
    return listOf(base, highlight, Color.Transparent, highlight, base)
}

/**
 * 0..360° over [RingRotationMillis], linear, forever. Returns the [State] rather than the value so
 * the caller can defer the read to the draw phase.
 */
@Composable
private fun rotatingRingAngle(): State<Float> {
    val transition = rememberInfiniteTransition(label = "GlowButtonRing")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = RingRotationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "GlowButtonRingAngle",
    )
}

/**
 * Draws the rotating border. The sweep gradient is painted on a square big enough to cover the pill
 * at any rotation; the caller's clip keeps it inside the pill, and the inset [fill] rounded rect
 * leaves only the outer [ringWidthPx] visible.
 */
private fun DrawScope.drawRotatingRing(
    colors: List<Color>,
    angleDegrees: Float,
    ringWidthPx: Float,
    fill: Color,
) {
    val square = size.width + size.height
    rotate(degrees = angleDegrees) {
        drawRect(
            brush = Brush.sweepGradient(colors = colors, center = center),
            topLeft = Offset(center.x - square / 2f, center.y - square / 2f),
            size = Size(square, square),
        )
    }
    val innerHeight = (size.height - ringWidthPx * 2f).coerceAtLeast(0f)
    val innerWidth = (size.width - ringWidthPx * 2f).coerceAtLeast(0f)
    drawRoundRect(
        color = fill,
        topLeft = Offset(ringWidthPx, ringWidthPx),
        size = Size(innerWidth, innerHeight),
        cornerRadius = CornerRadius(innerHeight / 2f),
    )
}

/**
 * Soft halo behind the pill. `Modifier.blur` needs API 31, so the falloff is faked with a handful of
 * increasingly large, increasingly transparent rounded rects, drawn outermost first.
 *
 * Layer alphas are linear weights normalised by [GlowWeightSum], so they total [GlowAlpha] and no
 * layer is drawn fully transparent. Alpha composites multiplicatively rather than additively, so the
 * accumulated opacity nearest the pill lands a little under [GlowAlpha] — close enough for a glow.
 */
private fun DrawScope.drawOuterGlow(color: Color, spreadPx: Float) {
    for (layer in GlowLayers downTo 1) {
        val fraction = layer / GlowLayers.toFloat()
        val inflate = spreadPx * fraction
        val height = size.height + inflate * 2f
        // Outermost layer (largest inflate) gets the smallest weight.
        val weight = (GlowLayers - layer + 1).toFloat()
        drawRoundRect(
            color = color,
            topLeft = Offset(-inflate, -inflate),
            size = Size(size.width + inflate * 2f, height),
            cornerRadius = CornerRadius(height / 2f),
            alpha = GlowAlpha * weight / GlowWeightSum,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E)
@Composable
private fun GlowButtonPreview() {
    AliasTheme {
        Column(
            modifier = Modifier
                .background(AliasColors.Background)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GlowButton(text = "Nova igra", onClick = {})
            GlowButton(text = "Točno", onClick = {}, variant = GlowVariant.Correct)
            GlowButton(text = "Preskoči", onClick = {}, variant = GlowVariant.Skip)
            GlowButton(text = "Nastavi igru", onClick = {}, variant = GlowVariant.Ghost)
            GlowButton(text = "Pokreni igru", onClick = {}, enabled = false)
        }
    }
}
