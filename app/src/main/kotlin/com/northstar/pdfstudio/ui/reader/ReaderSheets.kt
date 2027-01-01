package com.northstar.pdfstudio.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchSheet(
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    onOpenPage: (Int) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = viewModel::closeSearchSheet, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .imePadding(),
        ) {
            Text("Search this PDF", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::setSearchQuery,
                    singleLine = true,
                    placeholder = { Text("Word or phrase") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { viewModel.runSearch() }),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Button(onClick = viewModel::runSearch, enabled = !state.searching) {
                    Text("Search")
                }
            }
            Spacer(Modifier.height(10.dp))
            when {
                state.searching -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Searching page ${state.searchDone} of ${state.searchTotal}…",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                state.searchError != null -> Text(
                    state.searchError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                state.searchResults.isEmpty() -> Text(
                    if (state.searchDone > 0) "No matches found in this PDF."
                    else "Type a word and tap Search. Only PDFs with a text layer can be searched. Scanned pages without a text layer are not matched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> {
                    Text(
                        "${state.searchResults.size} ${if (state.searchResults.size == 1) "match" else "matches"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(state.searchResults, key = { index, hit -> "${hit.pageIndex}:$index" }) { _, hit ->
                            Surface(
                                onClick = { onOpenPage(hit.pageIndex) },
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(
                                        "Page ${hit.pageIndex + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        hit.snippet.ifBlank { "Match on this page" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class NavigateTab(val label: String) { PAGES("Pages"), OUTLINE("Outline"), BOOKMARKS("Bookmarks") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavigateSheet(
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    onOpenPage: (Int) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tabName by rememberSaveable { mutableStateOf(NavigateTab.PAGES.name) }
    val tab = NavigateTab.valueOf(tabName)

    ModalBottomSheet(onDismissRequest = viewModel::closeNavigateSheet, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tab == NavigateTab.PAGES,
                    onClick = { tabName = NavigateTab.PAGES.name },
                    label = { Text("Pages (${state.pageCount})") },
                )
                FilterChip(
                    selected = tab == NavigateTab.OUTLINE,
                    onClick = { tabName = NavigateTab.OUTLINE.name },
                    label = { Text("Outline (${state.outline.size})") },
                )
                FilterChip(
                    selected = tab == NavigateTab.BOOKMARKS,
                    onClick = { tabName = NavigateTab.BOOKMARKS.name },
                    label = { Text("Bookmarks (${state.bookmarks.size})") },
                )
            }
            Spacer(Modifier.height(10.dp))
            when (tab) {
                NavigateTab.PAGES -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 104.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 220.dp, max = 480.dp),
                        contentPadding = PaddingValues(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(count = state.pageCount, key = { it }) { pageIndex ->
                            val selected = pageIndex == state.currentPage
                            Surface(
                                onClick = { onOpenPage(pageIndex) },
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(0.72f)
                                            .background(Color.White),
                                    ) {
                                        PageThumbnail(
                                            pageIndex = pageIndex,
                                            state = state,
                                            viewModel = viewModel,
                                            modifier = Modifier.fillMaxSize(),
                                            targetWidthPx = 200,
                                        )
                                    }
                                    Text(
                                        "Page ${pageIndex + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                NavigateTab.OUTLINE -> {
                    if (state.outline.isEmpty()) {
                        SheetHint("This PDF has no outline. Use Pages, or add bookmarks to return to a page quickly.")
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 440.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            itemsIndexed(state.outline, key = { index, entry -> "$index:${entry.pageIndex}:${entry.title}" }) { _, entry ->
                                Surface(
                                    onClick = { onOpenPage(entry.pageIndex) },
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = (12 + entry.level.coerceAtMost(6) * 14).dp, top = 10.dp, bottom = 10.dp, end = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            entry.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "Page ${entry.pageIndex + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                NavigateTab.BOOKMARKS -> {
                    if (state.bookmarks.isEmpty()) {
                        SheetHint("No bookmarks yet. Open More → Bookmark this page to add one.")
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 440.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            itemsIndexed(state.bookmarks, key = { _, bookmark -> bookmark.pageIndex }) { _, bookmark ->
                                Surface(
                                    onClick = { onOpenPage(bookmark.pageIndex) },
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text("Page ${bookmark.pageIndex + 1}", style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                bookmark.label,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(onClick = { viewModel.removeBookmark(bookmark.pageIndex) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Remove bookmark on page ${bookmark.pageIndex + 1}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 18.dp),
    )
}
