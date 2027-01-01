package com.northstar.pdfstudio.ui.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.northstar.pdfstudio.core.util.PageRange
import com.northstar.pdfstudio.core.util.PageSelection

/** Options chosen in the export dialog. [password] lives only as long as this export. */
data class ExportOptions(
    val pages: List<Int>,
    val flattened: Boolean,
    val anonymous: Boolean,
    val password: String?,
)

fun suggestedExportName(title: String?): String {
    val base = title.orEmpty()
        .replace(Regex("[\\\\/:*?\"<>|]"), "")
        .trim()
        .replace(Regex("\\s+"), " ")
        .take(60)
        .ifBlank { "document" }
    return "$base-export.pdf"
}

@Composable
fun ExportPdfDialog(
    state: ReaderUiState,
    onDismiss: () -> Unit,
    onSaveToDevice: (ExportOptions) -> Unit,
    onShare: (ExportOptions) -> Unit,
) {
    var flattened by remember { mutableStateOf(state.settings.exportFlattenByDefault) }
    var anonymous by remember { mutableStateOf(state.settings.exportAnonymousByDefault) }
    var protect by remember { mutableStateOf(false) }
    // Passwords are kept in plain remember (not saveable) so they are not written to saved state.
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var pageSpec by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun validated(): ExportOptions? {
        val selection = PageRange.parse(pageSpec, state.pageCount)
        if (selection is PageSelection.Invalid) {
            error = selection.message
            return null
        }
        val pages = (selection as PageSelection.Valid).pages
        if (protect) {
            if (password.length < 4) {
                error = "Use at least 4 characters for the password, or turn protection off."
                return null
            }
            if (password != confirm) {
                error = "The passwords do not match."
                return null
            }
        }
        error = null
        return ExportOptions(pages = pages, flattened = flattened, anonymous = anonymous, password = if (protect) password else null)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export PDF") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Pages", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = pageSpec,
                    onValueChange = { pageSpec = it.take(200); error = null },
                    singleLine = true,
                    placeholder = { Text("All pages, or e.g. 1-3, 5") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text("Content", style = MaterialTheme.typography.labelLarge)
                ExportChoice(
                    label = "Flattened pages",
                    detail = "Each page is written as an image. Looks the same in every PDF viewer, but text cannot be selected.",
                    selected = flattened,
                    onSelect = { flattened = true },
                )
                ExportChoice(
                    label = "Keep original text",
                    detail = "Pages keep selectable text. Annotations are added as an image layer on top.",
                    selected = !flattened,
                    onSelect = { flattened = false },
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { anonymous = !anonymous },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = anonymous, onCheckedChange = null)
                    Text("Anonymous export", modifier = Modifier.padding(start = 8.dp))
                }
                Text(
                    "Removes title, author, creator, producer, dates, XMP and custom metadata, and source page comments. It does not encrypt the PDF.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { protect = !protect; error = null },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = protect, onCheckedChange = null)
                    Text("Protect with a password", modifier = Modifier.padding(start = 8.dp))
                }
                if (protect) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it.take(128); error = null },
                        singleLine = true,
                        label = { Text("New password") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it.take(128); error = null },
                        singleLine = true,
                        label = { Text("Repeat password") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "AES-256 encryption. The password is used for this export only and is never saved.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "GIFs export as their first frame, not as animation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                error?.let { message ->
                    Text(
                        message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { validated()?.let(onShare) }) { Text("Share") }
                Button(onClick = { validated()?.let(onSaveToDevice) }) { Text("Save to device…") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun ExportChoice(label: String, detail: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
        verticalAlignment = Alignment.Top,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.padding(start = 8.dp, top = 10.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ExportProgressDialog(state: ReaderUiState, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Exporting PDF") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.exportTotal > 0 && state.exportDone > 0) {
                    LinearProgressIndicator(
                        progress = { (state.exportDone.toFloat() / state.exportTotal.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Page ${state.exportDone.coerceAtMost(state.exportTotal)} of ${state.exportTotal}")
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text("Preparing export…")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCancel) { Text("Cancel export") }
        },
    )
}
