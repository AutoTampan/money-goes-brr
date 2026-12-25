package app.moneygoesbrr.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.moneygoesbrr.R

/** The colours of the approved screens in docs/screens. */
@Immutable
data class Palette(
    val dark: Boolean,
    val background: Color,
    val backgroundTop: Color,
    val card: Color,
    val raised: Color,
    val ink: Color,
    val muted: Color,
    val accentText: Color,
    val good: Color,
)

val Red = Color(0xFFDB2B2B)

val DarkPalette = Palette(
    dark = true,
    background = Color(0xFF1D2023), backgroundTop = Color(0xFF24282B),
    card = Color(0xFF2B2F33), raised = Color(0xFF373C41),
    ink = Color(0xFFF5F6F7), muted = Color(0xFFA6ACB2),
    accentText = Color(0xFFFF7069), good = Color(0xFF8CCB98),
)
val LightPalette = Palette(
    dark = false,
    background = Color(0xFFF3F3F4), backgroundTop = Color(0xFFFFFFFF),
    card = Color(0xFFFFFFFF), raised = Color(0xFFE8E9EB),
    ink = Color(0xFF1D2023), muted = Color(0xFF5F656B),
    accentText = Color(0xFFBF2020), good = Color(0xFF2C7440),
)

private val LocalPalette = compositionLocalOf { DarkPalette }

val palette: Palette
    @Composable get() = LocalPalette.current

@OptIn(ExperimentalTextApi::class)
private fun outfit(weight: FontWeight) = Font(
    R.font.outfit, weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val Outfit = FontFamily(outfit(FontWeight.Normal), outfit(FontWeight.Medium), outfit(FontWeight.SemiBold))

private val AppTypography = Typography().run {
    Typography(
        displayLarge.copy(fontFamily = Outfit), displayMedium.copy(fontFamily = Outfit),
        displaySmall.copy(fontFamily = Outfit), headlineLarge.copy(fontFamily = Outfit),
        headlineMedium.copy(fontFamily = Outfit), headlineSmall.copy(fontFamily = Outfit),
        titleLarge.copy(fontFamily = Outfit), titleMedium.copy(fontFamily = Outfit, letterSpacing = 0.sp),
        titleSmall.copy(fontFamily = Outfit, letterSpacing = 0.sp), bodyLarge.copy(fontFamily = Outfit, letterSpacing = 0.sp),
        bodyMedium.copy(fontFamily = Outfit, letterSpacing = 0.sp), bodySmall.copy(fontFamily = Outfit),
        labelLarge.copy(fontFamily = Outfit, letterSpacing = 0.sp), labelMedium.copy(fontFamily = Outfit),
        labelSmall.copy(fontFamily = Outfit),
    )
}

@Composable
fun AppTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = (if (dark) DarkPalette else LightPalette).animated()
    val scheme = if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(
        colorScheme = scheme.copy(
            primary = colors.accentText, background = colors.background, onBackground = colors.ink,
            surface = colors.card, onSurface = colors.ink, onSurfaceVariant = colors.muted,
            surfaceContainerHigh = colors.card, surfaceContainerHighest = colors.raised,
        ),
        typography = AppTypography,
    ) {
        CompositionLocalProvider(
            LocalPalette provides colors,
            LocalContentColor provides colors.ink,
            content = content,
        )
    }
}

/** Fades between light and dark instead of flashing. */
@Composable
private fun Palette.animated(): Palette {
    @Composable fun fade(color: Color) = animateColorAsState(color, tween(300), label = "theme").value
    return Palette(
        dark, fade(background), fade(backgroundTop), fade(card), fade(raised),
        fade(ink), fade(muted), fade(accentText), fade(good),
    )
}
