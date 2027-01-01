package com.northstar.pdfstudio.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.northstar.pdfstudio.core.model.AccentChoice

data class AccentPalette(
    val lightPrimary: Color,
    val darkPrimary: Color,
    val lightContainer: Color,
    val darkContainer: Color,
)

fun accentPalette(choice: AccentChoice): AccentPalette = when (choice) {
    AccentChoice.FOREST -> AccentPalette(Color(0xFF2F6B57), Color(0xFF93D6BC), Color(0xFFD5E9DF), Color(0xFF1E3B33))
    AccentChoice.INDIGO -> AccentPalette(Color(0xFF4B5FBF), Color(0xFFB5C2FF), Color(0xFFDCE1FA), Color(0xFF252E5A))
    AccentChoice.CLAY -> AccentPalette(Color(0xFFB25B41), Color(0xFFF2AE97), Color(0xFFF8E0D7), Color(0xFF4A271D))
    AccentChoice.PLUM -> AccentPalette(Color(0xFF7A4E86), Color(0xFFD6B0E0), Color(0xFFEFDFF3), Color(0xFF36233D))
    AccentChoice.OCEAN -> AccentPalette(Color(0xFF246984), Color(0xFF8FD0E8), Color(0xFFD8EBF2), Color(0xFF163A4A))
}

fun northstarLightScheme(choice: AccentChoice): ColorScheme {
    val accent = accentPalette(choice)
    return lightColorScheme(
        primary = accent.lightPrimary,
        onPrimary = Color.White,
        primaryContainer = accent.lightContainer,
        onPrimaryContainer = Color(0xFF14201B),
        secondary = Color(0xFF58645C),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFDCE7DF),
        onSecondaryContainer = Color(0xFF17221C),
        tertiary = Color(0xFF8A5A2B),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFF5E0CC),
        onTertiaryContainer = Color(0xFF2F1B06),
        background = Color(0xFFF7F6F2),
        onBackground = Color(0xFF1C1D1B),
        surface = Color(0xFFFFFDF8),
        onSurface = Color(0xFF1C1D1B),
        surfaceVariant = Color(0xFFEAE8E0),
        onSurfaceVariant = Color(0xFF4C514D),
        outline = Color(0xFF737973),
        outlineVariant = Color(0xFFC6CBC4),
        error = Color(0xFFB3261E),
        onError = Color.White,
        errorContainer = Color(0xFFF9DEDC),
        onErrorContainer = Color(0xFF410E0B),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF3F1EB),
        surfaceContainer = Color(0xFFEEECE5),
        surfaceContainerHigh = Color(0xFFE8E6DF),
        surfaceContainerHighest = Color(0xFFE2E0D9),
        scrim = Color(0xFF000000),
    )
}

fun northstarDarkScheme(choice: AccentChoice): ColorScheme {
    val accent = accentPalette(choice)
    return darkColorScheme(
        primary = accent.darkPrimary,
        onPrimary = Color(0xFF0D1A15),
        primaryContainer = accent.darkContainer,
        onPrimaryContainer = Color(0xFFD5EFE4),
        secondary = Color(0xFFB8C7BD),
        onSecondary = Color(0xFF1D2A23),
        secondaryContainer = Color(0xFF2E3B34),
        onSecondaryContainer = Color(0xFFD5E5DB),
        tertiary = Color(0xFFE5BE98),
        onTertiary = Color(0xFF412B13),
        tertiaryContainer = Color(0xFF4C3520),
        onTertiaryContainer = Color(0xFFF8DFC8),
        background = Color(0xFF121416),
        onBackground = Color(0xFFE8EAE6),
        surface = Color(0xFF171A1C),
        onSurface = Color(0xFFE8EAE6),
        surfaceVariant = Color(0xFF272B2D),
        onSurfaceVariant = Color(0xFFBEC4BF),
        outline = Color(0xFF8A918B),
        outlineVariant = Color(0xFF3E4441),
        error = Color(0xFFF2B8B5),
        onError = Color(0xFF601410),
        errorContainer = Color(0xFF8C1D18),
        onErrorContainer = Color(0xFFF9DEDC),
        surfaceContainerLowest = Color(0xFF0D0F11),
        surfaceContainerLow = Color(0xFF171A1C),
        surfaceContainer = Color(0xFF1C2022),
        surfaceContainerHigh = Color(0xFF23272A),
        surfaceContainerHighest = Color(0xFF2B3032),
        scrim = Color(0xFF000000),
    )
}
