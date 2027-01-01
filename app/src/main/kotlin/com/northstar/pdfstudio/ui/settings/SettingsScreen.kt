package com.northstar.pdfstudio.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.northstar.pdfstudio.R
import com.northstar.pdfstudio.core.model.AccentChoice
import com.northstar.pdfstudio.core.model.AppSettings
import com.northstar.pdfstudio.core.model.GestureAction
import com.northstar.pdfstudio.core.model.ReadingMode
import com.northstar.pdfstudio.core.model.ThemeMode
import com.northstar.pdfstudio.di.AppContainer
import com.northstar.pdfstudio.ui.theme.accentPalette

@Composable
fun SettingsRoute(container: AppContainer, onBack: () -> Unit) {
    val viewModel: SettingsViewModel = viewModel(
        factory = viewModelFactory {
            initializer { SettingsViewModel(container.settingsRepository) }
        },
    )
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    SettingsScreen(
        settings = settings,
        onUpdate = viewModel::update,
        onReset = viewModel::reset,
        onBack = onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    var confirmReset by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SettingsSection("Appearance") {
                ChoiceRow(
                    title = "Theme",
                    options = ThemeMode.entries.map { it.name } to ThemeMode.entries.map { themeLabel(it) },
                    selectedIndex = settings.themeMode.ordinal,
                    onSelect = { index -> onUpdate { it.copy(themeMode = ThemeMode.entries[index]) } },
                )
                ChoiceRow(
                    title = "Accent color",
                    options = AccentChoice.entries.map { it.name } to AccentChoice.entries.map { accentLabel(it) },
                    selectedIndex = settings.accent.ordinal,
                    onSelect = { index -> onUpdate { it.copy(accent = AccentChoice.entries[index]) } },
                    swatch = { index ->
                        val p = accentPalette(AccentChoice.entries[index])
                        p.lightPrimary
                    },
                )
                SwitchRow(
                    title = "Reduce motion",
                    subtitle = "Turn off screen and panel animations. System animation settings are always respected.",
                    checked = settings.reducedMotion,
                    onChange = { value -> onUpdate { it.copy(reducedMotion = value) } },
                )
            }

            SettingsSection("Writing & stylus") {
                SwitchRow(
                    title = "Palm rejection",
                    subtitle = "Ignore finger touches while a stylus is active, so your palm does not draw.",
                    checked = settings.palmRejection,
                    onChange = { value -> onUpdate { it.copy(palmRejection = value) } },
                )
                SwitchRow(
                    title = "One finger writes",
                    subtitle = "When off, one finger only moves the page and only a stylus draws. Two fingers always pan or zoom.",
                    checked = settings.oneFingerWrites,
                    onChange = { value -> onUpdate { it.copy(oneFingerWrites = value) } },
                )
                SliderRow(
                    title = "Pressure sensitivity",
                    valueText = "${(settings.pressureSensitivity * 100).toInt()}%",
                    value = settings.pressureSensitivity,
                    range = 0f..1f,
                    onChange = { value -> onUpdate { it.copy(pressureSensitivity = value) } },
                )
                SliderRow(
                    title = "Stroke smoothing",
                    valueText = "${(settings.strokeSmoothing * 100).toInt()}%",
                    value = settings.strokeSmoothing,
                    range = 0f..0.9f,
                    onChange = { value -> onUpdate { it.copy(strokeSmoothing = value) } },
                )
            }

            SettingsSection("Gestures") {
                ChoiceRow(
                    title = "Two-finger tap",
                    options = GestureAction.entries.map { it.name } to GestureAction.entries.map { gestureLabel(it) },
                    selectedIndex = settings.twoFingerTap.ordinal,
                    onSelect = { index -> onUpdate { it.copy(twoFingerTap = GestureAction.entries[index]) } },
                )
                ChoiceRow(
                    title = "Three-finger tap",
                    options = GestureAction.entries.map { it.name } to GestureAction.entries.map { gestureLabel(it) },
                    selectedIndex = settings.threeFingerTap.ordinal,
                    onSelect = { index -> onUpdate { it.copy(threeFingerTap = GestureAction.entries[index]) } },
                )
                Text(
                    "Tap shortcuts run in the reader when your fingers touch and lift without moving. Two fingers also pinch to zoom and move the page.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SettingsSection("Reading") {
                ChoiceRow(
                    title = "Default page view",
                    options = listOf("PAGED", "VERTICAL", "HORIZONTAL") to listOf("Paged", "Vertical scroll", "Horizontal scroll"),
                    selectedIndex = when (settings.defaultView) {
                        ReadingMode.PAGED -> 0
                        ReadingMode.VERTICAL -> 1
                        ReadingMode.HORIZONTAL -> 2
                        ReadingMode.OVERVIEW -> 0
                    },
                    onSelect = { index ->
                        val mode = when (index) {
                            1 -> ReadingMode.VERTICAL
                            2 -> ReadingMode.HORIZONTAL
                            else -> ReadingMode.PAGED
                        }
                        onUpdate { it.copy(defaultView = mode) }
                    },
                )
                ChoiceRow(
                    title = "Space between pages",
                    options = listOf("0", "8", "16") to listOf("None", "Small", "Large"),
                    selectedIndex = when (settings.pageSpacingDp) {
                        0 -> 0
                        16 -> 2
                        else -> 1
                    },
                    onSelect = { index ->
                        val spacing = when (index) {
                            0 -> 0
                            2 -> 16
                            else -> 8
                        }
                        onUpdate { it.copy(pageSpacingDp = spacing) }
                    },
                )
                SwitchRow(
                    title = "Full-screen reading",
                    subtitle = "Start the reader in full screen with the status and navigation bars hidden. Tap the page or use Back to show them again.",
                    checked = settings.fullScreenReading,
                    onChange = { value -> onUpdate { it.copy(fullScreenReading = value) } },
                )
            }

            SettingsSection("Saving & export") {
                ChoiceRow(
                    title = "Autosave delay",
                    options = listOf("100", "250", "800") to listOf("Fast", "Normal", "Relaxed"),
                    selectedIndex = when (settings.autosaveDelayMs) {
                        100 -> 0
                        800 -> 2
                        else -> 1
                    },
                    onSelect = { index ->
                        val delay = when (index) {
                            0 -> 100
                            2 -> 800
                            else -> 250
                        }
                        onUpdate { it.copy(autosaveDelayMs = delay) }
                    },
                )
                Text(
                    "Finished strokes are saved right away. This delay is used for reading position and continuous edits.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SwitchRow(
                    title = "Remove metadata by default",
                    subtitle = "Start the export dialog with anonymous export selected. It removes title, author and dates; it does not encrypt the PDF.",
                    checked = settings.exportAnonymousByDefault,
                    onChange = { value -> onUpdate { it.copy(exportAnonymousByDefault = value) } },
                )
                SwitchRow(
                    title = "Flatten pages by default",
                    subtitle = "Render each exported page as an image so it looks the same in every viewer. Turn off to keep the original PDF text.",
                    checked = settings.exportFlattenByDefault,
                    onChange = { value -> onUpdate { it.copy(exportFlattenByDefault = value) } },
                )
            }

            SettingsSection("Timer") {
                ChoiceRow(
                    title = "Timer duration",
                    options = listOf("15", "25", "45", "60") to listOf("15 min", "25 min", "45 min", "60 min"),
                    selectedIndex = when (settings.timerDurationMinutes) {
                        15 -> 0
                        45 -> 2
                        60 -> 3
                        else -> 1
                    },
                    onSelect = { index ->
                        val minutes = listOf(15, 25, 45, 60)[index]
                        onUpdate { it.copy(timerDurationMinutes = minutes) }
                    },
                )
                Text(
                    "The timer keeps its state when you close the panel, rotate the device, or move between screens. It stops if Android ends the app process.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedButton(
                onClick = { confirmReset = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Reset all settings")
            }
            Spacer(Modifier.padding(bottom = 12.dp))
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset all settings?") },
            text = { Text("Theme, gestures, writing and export defaults go back to their original values. Your PDFs, notes and tabs are not changed.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    onReset()
                }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.semantics { contentDescription = "$title: $valueText" },
        )
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    options: Pair<List<String>, List<String>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    swatch: ((Int) -> Color)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.second.forEachIndexed { index, label ->
                FilterChip(
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    label = { Text(label) },
                    leadingIcon = swatch?.let { colorFor ->
                        {
                            Box(
                                Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(colorFor(index)),
                            )
                        }
                    },
                )
            }
        }
    }
}

private fun themeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "Follow system"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
}

private fun accentLabel(choice: AccentChoice): String = when (choice) {
    AccentChoice.FOREST -> "Forest"
    AccentChoice.INDIGO -> "Indigo"
    AccentChoice.CLAY -> "Clay"
    AccentChoice.PLUM -> "Plum"
    AccentChoice.OCEAN -> "Ocean"
}

private fun gestureLabel(action: GestureAction): String = when (action) {
    GestureAction.NONE -> "No action"
    GestureAction.UNDO -> "Undo"
    GestureAction.REDO -> "Redo"
    GestureAction.NEXT_PAGE -> "Next page"
    GestureAction.PREVIOUS_PAGE -> "Previous page"
    GestureAction.CLEAR_SELECTION -> "Clear selection"
}
