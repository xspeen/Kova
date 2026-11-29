package com.kova.app.ui.theme

import androidx.compose.ui.graphics.Color

/** Brand accent: bold indigo/violet (the default expressive accent). */
val KovaIndigo = Color(0xFF6C5CE7)
val KovaIndigoContainer = Color(0xFFE4DEFF)
val KovaIndigoDark = Color(0xFFC5B9FF)

/** Pastel note card palette (indices 1..8 in NoteEntity.colorIndex). */
val NotePalette = listOf(
    Color(0xFFFFF7B0), // Sunlight
    Color(0xFFD6E7FF), // Sky
    Color(0xFFE2F6E3), // Mint
    Color(0xFFFFE0DB), // Coral
    Color(0xFFEADCF8), // Lilac
    Color(0xFFFFE7F0), // Blush
    Color(0xFFFFE3C0), // Peach
    Color(0xFFE3E3E3)  // Stone
)

/** Text color used on top of pastel note colors (light and dark theme alike). */
val OnNoteColor = Color(0xFF1D1B20)

fun noteContainerColor(colorIndex: Int, defaultColor: Color): Color =
    if (colorIndex in 1..NotePalette.size) NotePalette[colorIndex - 1] else defaultColor

/**
 * A user-selectable accent: full primary/container pairs for both light and
 * dark schemes so every screen stays legible in either mode.
 */
data class AccentOption(
    val id: String,
    val label: String,
    val lightPrimary: Color,
    val lightContainer: Color,
    val onLightContainer: Color,
    val darkPrimary: Color,
    val darkContainer: Color,
    val onDarkContainer: Color
)

/** The five expressive accents offered in Settings. */
val KovaAccents = listOf(
    AccentOption(
        id = "kova", label = "Kova Purple",
        lightPrimary = Color(0xFF6C5CE7), lightContainer = Color(0xFFE4DEFF),
        onLightContainer = Color(0xFF1B1063),
        darkPrimary = Color(0xFFC5B9FF), darkContainer = Color(0xFF4B3AB5),
        onDarkContainer = Color(0xFFE4DEFF)
    ),
    AccentOption(
        id = "orchid", label = "Orchid",
        lightPrimary = Color(0xFFA34EC2), lightContainer = Color(0xFFF3DCFF),
        onLightContainer = Color(0xFF3A0E55),
        darkPrimary = Color(0xFFE4B7FF), darkContainer = Color(0xFF6A2E8F),
        onDarkContainer = Color(0xFFF3DCFF)
    ),
    AccentOption(
        id = "coral", label = "Coral",
        lightPrimary = Color(0xFFE8654F), lightContainer = Color(0xFFFFDAD3),
        onLightContainer = Color(0xFF5C0F05),
        darkPrimary = Color(0xFFFFB4A3), darkContainer = Color(0xFFA63723),
        onDarkContainer = Color(0xFFFFDAD3)
    ),
    AccentOption(
        id = "sky", label = "Sky",
        lightPrimary = Color(0xFF3E7EC0), lightContainer = Color(0xFFD3E5FF),
        onLightContainer = Color(0xFF003355),
        darkPrimary = Color(0xFFA5C9F7), darkContainer = Color(0xFF004971),
        onDarkContainer = Color(0xFFD3E5FF)
    ),
    AccentOption(
        id = "mint", label = "Mint",
        lightPrimary = Color(0xFF2E9B60), lightContainer = Color(0xFFC9F2D8),
        onLightContainer = Color(0xFF00391C),
        darkPrimary = Color(0xFF8FD9AC), darkContainer = Color(0xFF0E6D3C),
        onDarkContainer = Color(0xFFC9F2D8)
    )
)

/** Resolves a persisted accent id to its palette, defaulting to brand. */
fun accentById(id: String): AccentOption =
    KovaAccents.firstOrNull { it.id == id } ?: KovaAccents[0]
