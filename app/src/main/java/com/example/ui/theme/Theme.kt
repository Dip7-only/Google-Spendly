package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.domain.model.ThemePreference

@Immutable
data class SpendlySemanticColors(
    val income: Color,
    val expense: Color,
    val warning: Color,
    val primaryGreen: Color,
    val mintGreen: Color,
    val gold: Color,
    val goldContainer: Color,
    val goldBorder: Color,
    val secondarySurface: Color,
    val cardBorder: Color,
    val emeraldGradient: Brush,
    val goldGradient: Brush,
    val balanceCardGradient: Brush
) {
    val goldAccent: Color get() = gold
}

val LocalSpendlyColors = staticCompositionLocalOf {
    SpendlySemanticColors(
        income = SpendlyPrimaryGreen,
        expense = SpendlyExpenseRed,
        warning = SpendlyWarningAmber,
        primaryGreen = SpendlyPrimaryGreen,
        mintGreen = SpendlyMintGreen,
        gold = SpendlyGold,
        goldContainer = SpendlyGoldContainer,
        goldBorder = SpendlyGoldBorder,
        secondarySurface = SpendlySecondarySurface,
        cardBorder = SpendlyCardBorder,
        emeraldGradient = Brush.horizontalGradient(listOf(SpendlyPrimaryGreen, SpendlyMintGreen)),
        goldGradient = Brush.horizontalGradient(listOf(SpendlyGold, SpendlyGoldBright)),
        balanceCardGradient = Brush.linearGradient(
            listOf(Color(0xFF0D2624), SpendlyCardBackground, Color(0xFF1A1912))
        )
    )
}

private val SpendlyDarkColorScheme = darkColorScheme(
    primary = SpendlyPrimaryGreen,
    onPrimary = Color(0xFF031A12),
    primaryContainer = SpendlyGreenContainer,
    onPrimaryContainer = SpendlyOnGreenContainer,
    secondary = SpendlyGold,
    onSecondary = Color(0xFF1F1604),
    secondaryContainer = SpendlySecondarySurface,
    onSecondaryContainer = SpendlyPrimaryText,
    tertiary = SpendlyExpenseRed,
    onTertiary = Color.White,
    tertiaryContainer = SpendlyExpenseContainer,
    onTertiaryContainer = Color(0xFFFFB8C6),
    background = SpendlyBackground,
    onBackground = SpendlyPrimaryText,
    surface = SpendlyCardBackground,
    onSurface = SpendlyPrimaryText,
    surfaceVariant = SpendlySecondarySurface,
    onSurfaceVariant = SpendlySecondaryText,
    outline = SpendlyCardBorder,
    outlineVariant = SpendlyCardBorder,
    error = SpendlyExpenseRed,
    onError = Color.White
)

private val SpendlyLightColorScheme = lightColorScheme(
    primary = LightPrimaryGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2F7E7),
    onPrimaryContainer = Color(0xFF023824),
    secondary = LightGold,
    onSecondary = Color.White,
    secondaryContainer = LightSecondarySurface,
    onSecondaryContainer = LightPrimaryText,
    tertiary = LightExpenseRed,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE1E7),
    onTertiaryContainer = Color(0xFF4F0516),
    background = LightBackground,
    onBackground = LightPrimaryText,
    surface = LightCardBackground,
    onSurface = LightPrimaryText,
    surfaceVariant = LightSecondarySurface,
    onSurfaceVariant = LightSecondaryText,
    outline = LightCardBorder,
    outlineVariant = LightCardBorder,
    error = LightExpenseRed,
    onError = Color.White
)

private val SpendlyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SpendlyTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) SpendlyDarkColorScheme else SpendlyLightColorScheme
    val semanticColors = if (useDark) {
        SpendlySemanticColors(
            income = SpendlyPrimaryGreen,
            expense = SpendlyExpenseRed,
            warning = SpendlyWarningAmber,
            primaryGreen = SpendlyPrimaryGreen,
            mintGreen = SpendlyMintGreen,
            gold = SpendlyGold,
            goldContainer = SpendlyGoldContainer,
            goldBorder = SpendlyGoldBorder,
            secondarySurface = SpendlySecondarySurface,
            cardBorder = SpendlyCardBorder,
            emeraldGradient = Brush.horizontalGradient(listOf(SpendlyPrimaryGreen, SpendlyMintGreen)),
            goldGradient = Brush.horizontalGradient(listOf(SpendlyGold, SpendlyGoldBright)),
            balanceCardGradient = Brush.linearGradient(
                listOf(Color(0xFF0C2723), SpendlyCardBackground, Color(0xFF1C180E))
            )
        )
    } else {
        SpendlySemanticColors(
            income = LightPrimaryGreen,
            expense = LightExpenseRed,
            warning = LightWarningAmber,
            primaryGreen = LightPrimaryGreen,
            mintGreen = LightMintGreen,
            gold = LightGold,
            goldContainer = LightGoldContainer,
            goldBorder = LightGoldBorder,
            secondarySurface = LightSecondarySurface,
            cardBorder = LightCardBorder,
            emeraldGradient = Brush.horizontalGradient(listOf(LightPrimaryGreen, LightMintGreen)),
            goldGradient = Brush.horizontalGradient(listOf(LightGold, Color(0xFFD6A428))),
            balanceCardGradient = Brush.linearGradient(
                listOf(Color(0xFFE0F8EE), LightCardBackground, Color(0xFFFCF4DF))
            )
        )
    }

    CompositionLocalProvider(LocalSpendlyColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SpendlyTypography,
            shapes = SpendlyShapes,
            content = content
        )
    }
}
