package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class TalentVerseExtendedColors(
    val drawingAccent: Color,
    val singingAccent: Color,
    val storytellingAccent: Color,
    val voiceoverAccent: Color,
    val statusOpen: Color,
    val medalGold: Color,
    val medalSilver: Color,
    val medalBronze: Color,
    val heroScrimStart: Color,
    val heroScrimEnd: Color,
    val isDark: Boolean
)

val LocalTalentVerseColors = staticCompositionLocalOf {
    TalentVerseExtendedColors(
        drawingAccent = DrawingAccentDark,
        singingAccent = SingingAccentDark,
        storytellingAccent = StorytellingAccentDark,
        voiceoverAccent = VoiceoverAccentDark,
        statusOpen = StatusOpenDark,
        medalGold = MedalGold,
        medalSilver = MedalSilver,
        medalBronze = MedalBronze,
        heroScrimStart = Color(0x1A0B0D14),
        heroScrimEnd = Color(0xF00B0D14),
        isDark = true
    )
}

private val TalentVerseDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

private val TalentVerseLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

private val DarkExtendedColors = TalentVerseExtendedColors(
    drawingAccent = DrawingAccentDark,
    singingAccent = SingingAccentDark,
    storytellingAccent = StorytellingAccentDark,
    voiceoverAccent = VoiceoverAccentDark,
    statusOpen = StatusOpenDark,
    medalGold = MedalGold,
    medalSilver = MedalSilver,
    medalBronze = MedalBronze,
    heroScrimStart = Color(0x1A0B0D14),
    heroScrimEnd = Color(0xF20B0D14),
    isDark = true
)

private val LightExtendedColors = TalentVerseExtendedColors(
    drawingAccent = DrawingAccentLight,
    singingAccent = SingingAccentLight,
    storytellingAccent = StorytellingAccentLight,
    voiceoverAccent = VoiceoverAccentLight,
    statusOpen = StatusOpenLight,
    medalGold = MedalGold,
    medalSilver = MedalSilver,
    medalBronze = MedalBronze,
    heroScrimStart = Color(0x140E111A),
    heroScrimEnd = Color(0xE80E111A),
    isDark = false
)

val TalentVerseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

object TalentVerseThemeExtras {
    val colors: TalentVerseExtendedColors
        @Composable
        get() = LocalTalentVerseColors.current
}

@Composable
fun TalentVerseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) TalentVerseDarkColorScheme else TalentVerseLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalTalentVerseColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TalentVerseTypography,
            shapes = TalentVerseShapes,
            content = content
        )
    }
}
