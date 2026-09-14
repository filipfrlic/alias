package com.filipfrlic.alias.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

private val AliasShapes = Shapes(
    large = RoundedCornerShape(28.dp),
    medium = RoundedCornerShape(20.dp),
    small = RoundedCornerShape(12.dp),
)

private val AliasDarkColorScheme = darkColorScheme(
    background = AliasColors.Background,
    surface = AliasColors.Background,
    surfaceVariant = AliasColors.Surface,
    surfaceContainer = AliasColors.Surface,
    surfaceContainerHigh = AliasColors.SurfaceHigh,
    primary = AliasColors.Primary,
    onPrimary = AliasColors.OnBackground,
    secondary = AliasColors.PrimaryGlow,
    tertiary = AliasColors.Correct,
    error = AliasColors.Skip,
    onBackground = AliasColors.OnBackground,
    onSurface = AliasColors.OnBackground,
    onSurfaceVariant = AliasColors.Muted,
    outline = AliasColors.Muted.copy(alpha = 0.4f),
)

@Composable
fun AliasTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AliasDarkColorScheme,
        typography = AliasTypography,
        shapes = AliasShapes,
    ) {
        // Without a Surface nothing provides LocalContentColor, so unstyled text would render in
        // Material's default black on the near-black background. This also paints that background.
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            content()
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ThemePreview() {
    AliasTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Display Large", style = MaterialTheme.typography.displayLarge)
                Text("Display Medium", style = MaterialTheme.typography.displayMedium)
                Text("Headline Medium", style = MaterialTheme.typography.headlineMedium)
                Text("Title Large", style = MaterialTheme.typography.titleLarge)
                Text("Body Large", style = MaterialTheme.typography.bodyLarge)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TeamColors.forEach { color ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(color, shape = AliasShapes.small),
                        )
                    }
                }
            }
        }
    }
}
