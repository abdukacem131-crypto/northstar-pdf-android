package com.northstar.pdfstudio.ui.timer

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.northstar.pdfstudio.core.util.Formatters
import com.northstar.pdfstudio.data.timer.TimerController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimerSheet(controller: TimerController, onDismiss: () -> Unit) {
    val state by controller.state.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Study timer", style = MaterialTheme.typography.titleLarge)
            val progress = if (state.durationMs > 0) 1f - (state.remainingMs.toFloat() / state.durationMs.toFloat()) else 0f
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = Formatters.clock(state.remainingMs),
                style = MaterialTheme.typography.displaySmall,
            )
            Text(
                text = when {
                    state.finished -> "Time is up"
                    state.running -> "Running"
                    state.elapsedMs > 0L -> "Paused"
                    else -> "Ready to start (${state.durationMs / 60_000L} min)"
                },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Row(Modifier.fillMaxWidth()) {
                Text("Elapsed ${Formatters.clock(state.elapsedMs)}", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.weight(1f))
                Text("Remaining ${Formatters.clock(state.remainingMs)}", style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { if (state.running) controller.pause() else controller.start() },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        when {
                            state.running -> "Pause"
                            state.finished || state.elapsedMs > 0L -> "Resume"
                            else -> "Start"
                        },
                    )
                }
                OutlinedButton(onClick = controller::reset, modifier = Modifier.weight(1f)) {
                    Text("Reset")
                }
            }
            Text("Duration", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(5, 10, 15, 25, 30, 45, 60).forEach { minutes ->
                    FilterChip(
                        selected = state.durationMs == minutes * 60_000L,
                        onClick = { controller.setDurationMinutes(minutes) },
                        label = { Text("$minutes min") },
                    )
                }
            }
            Text(
                "The timer keeps running while you move between screens, open or close this panel, or rotate the device. It ends if Android closes the app. No notification is sent when time is up while the app is in the background.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
