package com.kova.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    surface = Color(0xFFFFFBFE),
    surfaceVariant = Color(0xFFE7E0F3),
    onSurfaceVariant = Color(0xFF49454F)
)

private val DarkColors = darkColorScheme(
    surface = Color(0xFF141318),
    surfaceVariant = Color(0xFF2B2930),
    onSurfaceVariant = Color(0xFFCAC4D4)
)

/**
 * Material 3 Expressive shape set: generous squircles everywhere and a
 * true capsule for pills, chips and the primary call to action.
 */
val KovaShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

/** A fully rounded pill shape, used for chips, buttons and hero tiles. */
val KovaCapsule = RoundedCornerShape(50)

/**
 * Root theme: applies the user's chosen accent, theme mode and motion
 * preference to every screen through MaterialTheme and a composition local.
 */
@Composable
fun KovaTheme(
    themeMode: ThemeMode,
    accent: AccentOption = accentById("kova"),
    motionFull: Boolean = true,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val scheme = if (darkTheme) {
        DarkColors.copy(
            primary = accent.darkPrimary,
            primaryContainer = accent.darkContainer,
            onPrimaryContainer = accent.onDarkContainer,
            secondary = accent.darkPrimary,
            onSecondary = Color(0xFF1B1063),
            secondaryContainer = accent.darkContainer,
            onSecondaryContainer = accent.onDarkContainer,
            tertiary = accent.darkPrimary
        )
    } else {
        LightColors.copy(
            primary = accent.lightPrimary,
            onPrimary = Color.White,
            primaryContainer = accent.lightContainer,
            onPrimaryContainer = accent.onLightContainer,
            secondary = accent.lightPrimary,
            onSecondary = Color.White,
            secondaryContainer = accent.lightContainer,
            onSecondaryContainer = accent.onLightContainer,
            tertiary = accent.lightPrimary
        )
    }
    CompositionLocalProvider(LocalExpressiveMotion provides motionFull) {
        MaterialTheme(
            colorScheme = scheme,
            typography = KovaTypography,
            shapes = KovaShapes,
            content = content
        )
    }
}
