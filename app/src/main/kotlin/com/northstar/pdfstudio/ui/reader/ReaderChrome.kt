package com.northstar.pdfstudio.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.northstar.pdfstudio.core.gesture.GestureMath
import com.northstar.pdfstudio.core.model.EditorTool
import com.northstar.pdfstudio.core.model.PenKind
import com.northstar.pdfstudio.core.model.ReadingMode
import com.northstar.pdfstudio.core.model.StrokeAnnotation
import kotlinx.coroutines.launch

private val INK_PALETTE = listOf(0xFF1F2A44, 0xFF111111, 0xFFB3261E, 0xFF1E7A4A, 0xFFB26A00)
private val HIGHLIGHTER_PALETTE = listOf(0xFFFFD84D, 0xFFFF8FA3, 0xFF7ED6A5, 0xFF7FC8F8, 0xFFC9A7FF)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderTopBar(
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    onBack: () -> Unit,
    onStartPresentation: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTimer: () -> Unit,
    onExport: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var viewMenuOpen by remember { mutableStateOf(false) }
    val isBookmarked = state.bookmarks.any { it.pageIndex == state.currentPage }
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to library")
            }
        },
        title = {
            Column {
                Text(
                    text = state.document?.title ?: "PDF",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (state.pageCount > 0) {
                    val status = when (state.saveStatus) {
                        SaveStatus.SAVED -> "Saved"
                        SaveStatus.SAVING -> "Saving…"
                        SaveStatus.ERROR -> "Save failed · Retry"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    ) {
                        Text(
                            text = "Page ${state.currentPage + 1} of ${state.pageCount} · ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = status,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.saveStatus == SaveStatus.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = if (state.saveStatus == SaveStatus.ERROR) {
                                Modifier.clickable { viewModel.retrySave() }
                            } else {
                                Modifier
                            },
                        )
                    }
                }
            }
        },
        actions = {
            IconButton(onClick = viewModel::openSearchSheet) {
                Icon(Icons.Filled.Search, contentDescription = "Search in PDF")
            }
            IconButton(onClick = viewModel::openNavigateSheet, enabled = state.pageCount > 0) {
                Icon(Icons.Filled.MenuBook, contentDescription = "Pages, outline and bookmarks")
            }
            Box {
                IconButton(onClick = { viewMenuOpen = true }) {
                    Icon(Icons.Filled.GridView, contentDescription = "Page view mode")
                }
                DropdownMenu(expanded = viewMenuOpen, onDismissRequest = { viewMenuOpen = false }) {
                    ReadingMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(readingModeLabel(mode)) },
                            onClick = {
                                viewMenuOpen = false
                                viewModel.setMode(mode)
                            },
                            leadingIcon = {
                                if (state.mode == mode) {
                                    Icon(Icons.Filled.Check, contentDescription = "Selected")
                                } else {
                                    Spacer(Modifier.size(24.dp))
                                }
                            },
                        )
                    }
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More actions")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(if (isBookmarked) "Remove bookmark" else "Bookmark this page") },
                        onClick = {
                            menuOpen = false
                            viewModel.toggleBookmark()
                        },
                        enabled = state.pageCount > 0,
                        leadingIcon = {
                            Icon(
                                if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                contentDescription = null,
                            )
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (state.settings.fullScreenReading) "Exit full screen" else "Full screen") },
                        onClick = {
                            menuOpen = false
                            viewModel.toggleFullScreenPreference(!state.settings.fullScreenReading)
                        },
                        leadingIcon = {
                            Icon(
                                if (state.settings.fullScreenReading) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                contentDescription = null,
                            )
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Presentation mode") },
                        onClick = {
                            menuOpen = false
                            onStartPresentation()
                        },
                        enabled = state.pageCount > 0,
                        leadingIcon = { Icon(Icons.Filled.Slideshow, contentDescription = null) },
                    )
                    DropdownMenuItem(
                        text = { Text("Export PDF…") },
                        onClick = {
                            menuOpen = false
                            onExport()
                        },
                        enabled = state.pageCount > 0 && !state.exporting,
                        leadingIcon = { Icon(Icons.Filled.FileDownload, contentDescription = null) },
                    )
                    DropdownMenuItem(
                        text = { Text("Study timer") },
                        onClick = {
                            menuOpen = false
                            onOpenTimer()
                        },
                        leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null) },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Close this tab") },
                        onClick = {
                            menuOpen = false
                            viewModel.closeTab(state.document?.id.orEmpty())
                        },
                        leadingIcon = { Icon(Icons.Filled.Close, contentDescription = null) },
                    )
                    DropdownMenuItem(
                        text = { Text("Reopen closed tab") },
                        onClick = {
                            menuOpen = false
                            viewModel.reopenLastClosedTab()
                        },
                        leadingIcon = { Icon(Icons.Filled.Restore, contentDescription = null) },
                    )
                    DropdownMenuItem(
                        text = { Text("Reader settings") },
                        onClick = {
                            menuOpen = false
                            onOpenSettings()
                        },
                        leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    )
                }
            }
        },
    )
}

@Composable
fun ReaderTabRow(
    state: ReaderUiState,
    onSelect: (String) -> Unit,
    onClose: (String) -> Unit,
) {
    if (state.tabs.isEmpty()) return
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(state.tabs, key = { it.documentId }) { tab ->
            val active = tab.documentId == state.document?.id
            Surface(
                onClick = { if (!active) onSelect(tab.documentId) },
                shape = MaterialTheme.shapes.small,
                color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = tab.document.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp)
                            .widthIn(max = 140.dp),
                    )
                    IconButton(onClick = { onClose(tab.documentId) }, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Close tab ${tab.document.title}",
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReaderBottomBar(
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    viewportSize: IntSize,
    onJumpClick: () -> Unit,
    onOpenImagePicker: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            if (state.mode != ReadingMode.OVERVIEW) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = viewModel::previousPage, enabled = state.currentPage > 0) {
                        Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous page")
                    }
                    TextButton(onClick = onJumpClick) {
                        Text("Page ${state.currentPage + 1} / ${state.pageCount}")
                    }
                    IconButton(onClick = viewModel::nextPage, enabled = state.currentPage < state.pageCount - 1) {
                        Icon(Icons.Filled.ChevronRight, contentDescription = "Next page")
                    }
                    Spacer(Modifier.weight(1f))
                    if (state.mode == ReadingMode.PAGED) {
                        IconButton(onClick = { viewModel.setZoom(state.zoom / 1.25f) }) {
                            Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out")
                        }
                        Box {
                            TextButton(onClick = {
                                scope.launch {
                                    val info = viewModel.pageInfo(state.currentPage) ?: return@launch
                                    if (viewportSize.width > 0 && viewportSize.height > 0) {
                                        val fit = GestureMath.fitZoom(
                                            info.displayWidthPoints, info.displayHeightPoints,
                                            viewportSize.width.toFloat(), viewportSize.height.toFloat(),
                                        )
                                        val fitWidthFactor = if (fit > 0f) (viewportSize.width / info.displayWidthPoints) / fit else 1f
                                        viewModel.setZoom(fitWidthFactor)
                                    }
                                }
                            }) {
                                Text("${(state.zoom * 100).toInt()}%")
                            }
                        }
                        IconButton(onClick = { viewModel.setZoom(state.zoom * 1.25f) }) {
                            Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in")
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }

            if (state.mode != ReadingMode.OVERVIEW) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ToolButton(Icons.Filled.PanTool, "Hand tool: move the page", state.tool == EditorTool.HAND) {
                        viewModel.setTool(EditorTool.HAND)
                    }
                    ToolButton(Icons.Filled.Edit, "Pen tools", state.tool == EditorTool.PEN) {
                        viewModel.setTool(EditorTool.PEN)
                    }
                    ToolButton(Icons.Filled.DeleteSweep, "Eraser", state.tool == EditorTool.ERASER) {
                        viewModel.setTool(EditorTool.ERASER)
                    }
                    ToolButton(Icons.Filled.SelectAll, "Select and move annotations", state.tool == EditorTool.SELECT) {
                        viewModel.setTool(EditorTool.SELECT)
                    }
                    IconButton(onClick = onOpenImagePicker) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Insert image or GIF")
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = viewModel::undo, enabled = state.canUndo) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = viewModel::redo, enabled = state.canRedo) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                    }
                }
            }

            if (state.tool == EditorTool.SELECT && state.selectedIds.isNotEmpty() && state.mode != ReadingMode.OVERVIEW) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${state.selectedIds.size} selected",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::duplicateSelected) { Text("Duplicate") }
                    TextButton(onClick = viewModel::deleteSelected) { Text("Delete") }
                    TextButton(onClick = viewModel::clearSelection) { Text("Deselect") }
                }
            }

            if (state.tool == EditorTool.PEN && state.mode != ReadingMode.OVERVIEW) {
                PenOptions(state = state, viewModel = viewModel)
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun PenOptions(state: ReaderUiState, viewModel: ReaderViewModel) {
    Column(Modifier.padding(bottom = 2.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PenKind.entries.forEach { kind ->
                FilterChip(
                    selected = state.pen == kind,
                    onClick = { viewModel.selectPen(kind) },
                    label = { Text(penLabel(kind)) },
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val palette = if (state.pen == PenKind.HIGHLIGHTER) HIGHLIGHTER_PALETTE else INK_PALETTE
            palette.forEachIndexed { index, color ->
                val selected = state.colorArgb == color
                IconButton(onClick = { viewModel.setColor(color) }, modifier = Modifier.size(40.dp)) {
                    Box(
                        Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(color.toInt()))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                            ),
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            val base = ReaderViewModel.defaultWidthFor(state.pen)
            listOf("Fine" to base * 0.6f, "Medium" to base, "Bold" to base * 1.6f).forEach { (label, width) ->
                FilterChip(
                    selected = kotlin.math.abs(state.strokeWidth - width) < 0.08f,
                    onClick = { viewModel.setStrokeWidth(width) },
                    label = { Text(label) },
                )
            }
        }
    }
}

@Composable
private fun ToolButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.background(
            color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            shape = CircleShape,
        ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun penLabel(kind: PenKind): String = when (kind) {
    PenKind.FOUNTAIN -> "Fountain"
    PenKind.BALLPOINT -> "Ballpoint"
    PenKind.PENCIL -> "Pencil"
    PenKind.MARKER -> "Marker"
    PenKind.HIGHLIGHTER -> "Highlighter"
}

private fun readingModeLabel(mode: ReadingMode): String = when (mode) {
    ReadingMode.PAGED -> "Paged (fit page)"
    ReadingMode.VERTICAL -> "Vertical scroll"
    ReadingMode.HORIZONTAL -> "Horizontal scroll"
    ReadingMode.OVERVIEW -> "Multi-page overview"
}
