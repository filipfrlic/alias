package com.filipfrlic.alias.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCode2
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.filipfrlic.alias.R
import com.filipfrlic.alias.ui.components.GlowButton
import com.filipfrlic.alias.ui.components.GlowVariant
import com.filipfrlic.alias.ui.share.InviteSheet
import com.filipfrlic.alias.ui.theme.AliasColors
import com.filipfrlic.alias.ui.theme.AliasTheme
import com.filipfrlic.alias.ui.theme.Motion

/** Radius of each corner glow, as a fraction of the screen's larger dimension. */
private const val GlowRadiusFraction = 0.75f
private const val GlowAlpha = 0.2f

/** Kept low so the glow reads as a halo around the wordmark rather than a drop shadow. */
private const val WordmarkShadowAlpha = 0.6f
private const val WordmarkShadowBlurRadius = 32f

/** Delay applied to "Nova igra" so it lands 80 ms after "Nastavi igru" (which has no delay). */
private const val NewGameStaggerMillis = 80

/** The invite link arrives last: it is an extra, not the next step. */
private const val InviteStaggerMillis = 240

/**
 * The first screen: wordmark, tagline, and one or two entrance-animated [GlowButton]s.
 *
 * Takes plain state and lambdas so it stays previewable; the caller ([AliasNavHost]) owns the
 * [HomeViewModel] and all navigation decisions.
 */
@Composable
fun HomeScreen(
    hasSavedGame: Boolean,
    onNewGame: () -> Unit,
    onResume: () -> Unit,
) {
    // Starts false regardless of hasSavedGame so AnimatedVisibility below actually animates on
    // mount: a boolean AnimatedVisibility does not animate if its target already equals its
    // initial value on first composition. Flipping this a beat later runs the whole entrance.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    var inviteVisible by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AliasColors.Background)
            .drawBehind { drawHomeGlows() }
            .safeDrawingPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AnimatedVisibility(
                        visible = entered,
                        enter = scaleIn(initialScale = 0.8f, animationSpec = Motion.bouncy()) + fadeIn(),
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displayLarge.copy(
                                shadow = Shadow(
                                    color = AliasColors.PrimaryGlow.copy(alpha = WordmarkShadowAlpha),
                                    offset = Offset.Zero,
                                    blurRadius = WordmarkShadowBlurRadius,
                                ),
                            ),
                            color = AliasColors.OnBackground,
                            textAlign = TextAlign.Center,
                        )
                    }

                    AnimatedVisibility(visible = entered, enter = fadeIn()) {
                        Text(
                            text = stringResource(R.string.tagline),
                            style = MaterialTheme.typography.titleLarge,
                            color = AliasColors.Muted,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
            ) {
                // Sits above "Nova igra"; toggles in/out on its own whenever hasSavedGame changes,
                // not just at entrance (e.g. after abandoning a game while Home stays composed).
                AnimatedVisibility(
                    visible = entered && hasSavedGame,
                    enter = slideInVertically { it / 2 } + fadeIn(),
                    exit = slideOutVertically { it / 2 } + fadeOut(),
                ) {
                    GlowButton(
                        text = stringResource(R.string.resume_game),
                        onClick = onResume,
                        variant = GlowVariant.Ghost,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }

                AnimatedVisibility(
                    visible = entered,
                    enter = slideInVertically(
                        animationSpec = tween(delayMillis = NewGameStaggerMillis),
                    ) { it / 2 } + fadeIn(animationSpec = tween(delayMillis = NewGameStaggerMillis)),
                ) {
                    GlowButton(
                        text = stringResource(R.string.new_game),
                        onClick = onNewGame,
                    )
                }

                AnimatedVisibility(
                    visible = entered,
                    enter = fadeIn(animationSpec = tween(delayMillis = InviteStaggerMillis)),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    TextButton(
                        onClick = { inviteVisible = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = AliasColors.PrimaryGlow),
                        modifier = Modifier.padding(top = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.invite_friends),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }

    if (inviteVisible) InviteSheet(onDismiss = { inviteVisible = false })
}

/**
 * Two soft radial glows peeking in from the top-left and bottom-right corners. `Modifier.blur`
 * needs API 31, so this relies on the gradient's own falloff to transparent instead.
 */
private fun DrawScope.drawHomeGlows() {
    val radius = size.maxDimension * GlowRadiusFraction
    val color = AliasColors.Primary.copy(alpha = GlowAlpha)
    listOf(Offset(0f, 0f), Offset(size.width, size.height)).forEach { center ->
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color, Color.Transparent),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E)
@Composable
private fun HomeScreenWithSavedGamePreview() {
    AliasTheme {
        HomeScreen(hasSavedGame = true, onNewGame = {}, onResume = {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0F0A1E)
@Composable
private fun HomeScreenNoSavedGamePreview() {
    AliasTheme {
        HomeScreen(hasSavedGame = false, onNewGame = {}, onResume = {})
    }
}
