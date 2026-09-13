package com.filipfrlic.alias.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.filipfrlic.alias.R

// Variable font axes (wdth, wght) require API 26+; on API 24-25 the default
// static instance renders instead, which is acceptable.
val FredokaFamily: FontFamily = FontFamily(
    Font(
        R.font.fredoka,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        R.font.fredoka,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        R.font.fredoka,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

// Body copy uses the platform default sans (FontFamily.Default, left untouched below);
// Fredoka is reserved for display/headline/title styles.
private val defaultTypography = Typography()

val AliasTypography: Typography = defaultTypography.copy(
    displayLarge = defaultTypography.displayLarge.copy(
        fontFamily = FredokaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 64.sp,
    ),
    displayMedium = defaultTypography.displayMedium.copy(
        fontFamily = FredokaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
    ),
    headlineMedium = defaultTypography.headlineMedium.copy(
        fontFamily = FredokaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
    ),
    titleLarge = defaultTypography.titleLarge.copy(
        fontFamily = FredokaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
    ),
)
