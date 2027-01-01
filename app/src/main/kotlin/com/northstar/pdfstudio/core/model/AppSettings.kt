package com.northstar.pdfstudio.core.model

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AccentChoice { FOREST, INDIGO, CLAY, PLUM, OCEAN }

/** Actions that a two-finger or three-finger tap can trigger in the reader. */
enum class GestureAction { NONE, UNDO, REDO, NEXT_PAGE, PREVIOUS_PAGE, CLEAR_SELECTION }

/**
 * Every field here is read by real app behavior. Do not add a field unless its control is wired.
 * Values persist in DataStore; new fields must supply defaults so older installs keep working.
 */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentChoice = AccentChoice.FOREST,
    val reducedMotion: Boolean = false,
    val palmRejection: Boolean = true,
    val pressureSensitivity: Float = 0.7f,
    val strokeSmoothing: Float = 0.35f,
    val oneFingerWrites: Boolean = true,
    val twoFingerTap: GestureAction = GestureAction.UNDO,
    val threeFingerTap: GestureAction = GestureAction.REDO,
    val defaultView: ReadingMode = ReadingMode.PAGED,
    val pageSpacingDp: Int = 8,
    val fullScreenReading: Boolean = false,
    val autosaveDelayMs: Int = 250,
    val exportAnonymousByDefault: Boolean = false,
    val exportFlattenByDefault: Boolean = true,
    val timerDurationMinutes: Int = 25,
)
