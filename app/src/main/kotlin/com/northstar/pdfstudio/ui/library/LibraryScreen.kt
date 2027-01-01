package com.northstar.pdfstudio.ui.library

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.northstar.pdfstudio.R
import com.northstar.pdfstudio.core.model.Document
import com.northstar.pdfstudio.core.model.Folder
import com.northstar.pdfstudio.core.model.LibrarySort
import com.northstar.pdfstudio.core.model.OpenTab
import com.northstar.pdfstudio.core.util.Formatters
import com.northstar.pdfstudio.data.pdf.PdfThumbnailLoader
import com.northstar.pdfstudio.di.AppContainer

@Composable
fun LibraryRoute(
    container: AppContainer,
    onOpenDocument: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDonate: () -> Unit,
    onOpenTimer: () -> Unit,
) {
    val viewModel: LibraryViewModel = viewModel(
        factory = viewModelFactory {
            initializer { LibraryViewModel(container.documentRepository) }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LibraryScreen(
        state = state,
        thumbnailLoader = container.thumbnailLoader,
        onImport = viewModel::importPdf,
        onOpenDocument = onOpenDocument,
        onSetQuery = viewModel::setQuery,
        onSetSort = viewModel::setSort,
        onSetFilter = viewModel::setFilter,
        onSelectFolder = viewModel::selectFolder,
        onToggleFavorite = viewModel::toggleFavorite,
        onRename = viewModel::rename,
        onCreateFolder = viewModel::createFolder,
        onDeleteFolder = viewModel::deleteFolder,
        onMoveToFolder = viewModel::moveToFolder,
        onTrash = viewModel::trash,
        onRestore = viewModel::restore,
        onDeleteForever = viewModel::deleteForever,
        onEmptyTrash = viewModel::emptyTrash,
        onCloseTab = viewModel::closeTab,
        onOpenSettings = onOpenSettings,
        onOpenDonate = onOpenDonate,
        onOpenTimer = onOpenTimer,
        onClearMessage = viewModel::clearMessage,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    thumbnailLoader: PdfThumbnailLoader,
    onImport: (android.net.Uri) -> Unit,
    onOpenDocument: (String) -> Unit,
    onSetQuery: (String) -> Unit,
    onSetSort: (LibrarySort) -> Unit,
    onSetFilter: (LibraryFilter) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onToggleFavorite: (Document) -> Unit,
    onRename: (Document, String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (Folder) -> Unit,
    onMoveToFolder: (Document, String?) -> Unit,
    onTrash: (Document) -> Unit,
    onRestore: (Document) -> Unit,
    onDeleteForever: (Document) -> Unit,
    onEmptyTrash: () -> Unit,
    onCloseTab: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDonate: () -> Unit,
    onOpenTimer: () -> Unit,
    onClearMessage: () -> Unit,
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImport(uri)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    var sortExpanded by remember { mutableStateOf(false) }
    var newFolderOpen by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Document?>(null) }
    var moveTarget by remember { mutableStateOf<Document?>(null) }
    var deleteTarget by remember { mutableStateOf<Document?>(null) }
    var deleteFolderTarget by remember { mutableStateOf<Folder?>(null) }
    var confirmEmptyTrash by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onClearMessage()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Northstar", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "PDF reader & notes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { sortExpanded = true }) {
                            Icon(Icons.Filled.Sort, contentDescription = "Sort documents")
                        }
                        DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                            sortOptions().forEach { (sort, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        onSetSort(sort)
                                        sortExpanded = false
                                    },
                                    leadingIcon = {
                                        if (state.sort == sort) Icon(Icons.Filled.Star, contentDescription = "Selected", modifier = Modifier.size(16.dp)) else Spacer(Modifier.size(16.dp))
                                    },
                                )
                            }
                        }
                    }
                    IconButton(onClick = onOpenTimer) {
                        Icon(Icons.Filled.Timer, contentDescription = "Study timer")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                    IconButton(onClick = onOpenDonate) {
                        Icon(Icons.Filled.VolunteerActivism, contentDescription = "Donate and feedback")
                    }
                },
            )
        },
        floatingActionButton = {
            if (state.filter != LibraryFilter.TRASH) {
                ExtendedFloatingActionButton(
                    onClick = { picker.launch(arrayOf("application/pdf")) },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Import PDF") },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (state.importing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            OutlinedTextField(
                value = state.query,
                onValueChange = onSetQuery,
                singleLine = true,
                placeholder = { Text("Search PDFs") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { onSetQuery("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = state.filter == LibraryFilter.ALL && state.selectedFolderId == null,
                    onClick = { onSetFilter(LibraryFilter.ALL); onSelectFolder(null) },
                    label = { Text("All (${state.activeCount})") },
                )
                FilterChip(
                    selected = state.filter == LibraryFilter.FAVORITES,
                    onClick = { onSetFilter(LibraryFilter.FAVORITES) },
                    label = { Text("Favorites") },
                    leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                FilterChip(
                    selected = state.filter == LibraryFilter.TRASH,
                    onClick = { onSetFilter(LibraryFilter.TRASH) },
                    label = { Text("Trash (${state.trashedCount})") },
                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                if (state.folders.isNotEmpty()) {
                    Box(
                        Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                }
                state.folders.forEach { folder ->
                    val selected = state.filter == LibraryFilter.ALL && state.selectedFolderId == folder.id
                    FilterChip(
                        selected = selected,
                        onClick = {
                            onSetFilter(LibraryFilter.ALL)
                            onSelectFolder(if (selected) null else folder.id)
                        },
                        label = { Text(folder.name) },
                        leadingIcon = {
                            Icon(
                                if (selected) Icons.Filled.FolderOpen else Icons.Filled.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
                AssistChip(
                    onClick = { newFolderOpen = true },
                    label = { Text("New folder") },
                    leadingIcon = { Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
                val selectedFolder = state.folders.find { it.id == state.selectedFolderId }
                if (selectedFolder != null) {
                    AssistChip(
                        onClick = { deleteFolderTarget = selectedFolder },
                        label = { Text("Delete folder") },
                        leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    )
                }
            }

            if (state.openTabs.isNotEmpty() && state.filter == LibraryFilter.ALL && state.selectedFolderId == null) {
                Column(Modifier.padding(top = 2.dp)) {
                    Text(
                        "Open tabs",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    LazyRow(
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(state.openTabs, key = { it.documentId }) { tab ->
                            OpenTabPill(tab = tab, onOpen = { onOpenDocument(tab.documentId) }, onClose = { onCloseTab(tab.documentId) })
                        }
                    }
                }
            }

            if (state.loading) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else if (state.documents.isEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    EmptyLibrary(
                        state = state,
                        onImportClick = { picker.launch(arrayOf("application/pdf")) },
                        onClearSearch = { onSetQuery("") },
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 96.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.documents, key = { it.id }) { doc ->
                        DocumentCard(
                            document = doc,
                            filter = state.filter,
                            thumbnailLoader = thumbnailLoader,
                            onOpen = { onOpenDocument(doc.id) },
                            onToggleFavorite = { onToggleFavorite(doc) },
                            onRename = { renameTarget = doc },
                            onMove = { moveTarget = doc },
                            onTrash = { onTrash(doc) },
                            onRestore = { onRestore(doc) },
                            onDeleteForever = { deleteTarget = doc },
                        )
                    }
                }
            }

            if (state.filter == LibraryFilter.TRASH && state.trashedCount > 0) {
                Surface(tonalElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Deleted PDFs stay here until you remove them.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { confirmEmptyTrash = true }) {
                            Text("Empty trash")
                        }
                    }
                }
            }
        }
    }

    if (newFolderOpen) {
        TextInputDialog(
            title = "New folder",
            label = "Folder name",
            initial = "",
            confirmLabel = "Create",
            onDismiss = { newFolderOpen = false },
            onConfirm = { name ->
                newFolderOpen = false
                if (name.isNotBlank()) onCreateFolder(name)
            },
        )
    }

    renameTarget?.let { doc ->
        TextInputDialog(
            title = "Rename PDF",
            label = "Title",
            initial = doc.title,
            confirmLabel = "Save",
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                renameTarget = null
                onRename(doc, name)
            },
        )
    }

    moveTarget?.let { doc ->
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text("Move to folder") },
            text = {
                Column {
                    FolderChoiceRow(
                        label = "No folder",
                        selected = doc.folderId == null,
                        onClick = { moveTarget = null; onMoveToFolder(doc, null) },
                    )
                    state.folders.forEach { folder ->
                        FolderChoiceRow(
                            label = folder.name,
                            selected = doc.folderId == folder.id,
                            onClick = { moveTarget = null; onMoveToFolder(doc, folder.id) },
                        )
                    }
                    if (state.folders.isEmpty()) {
                        Text(
                            "No folders yet. Create one with New folder in the library.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveTarget = null }) { Text("Cancel") }
            },
        )
    }

    deleteTarget?.let { doc ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete permanently?") },
            text = { Text("\"${doc.title}\" and its notes, bookmarks and reading position will be removed from this device. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    onDeleteForever(doc)
                }) { Text("Delete permanently") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            },
        )
    }

    deleteFolderTarget?.let { folder ->
        AlertDialog(
            onDismissRequest = { deleteFolderTarget = null },
            title = { Text("Delete folder \"${folder.name}\"?") },
            text = { Text("The folder is removed. Its PDFs stay in your library and are not deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteFolderTarget = null
                    onDeleteFolder(folder)
                }) { Text("Delete folder") }
            },
            dismissButton = {
                TextButton(onClick = { deleteFolderTarget = null }) { Text("Cancel") }
            },
        )
    }

    if (confirmEmptyTrash) {
        AlertDialog(
            onDismissRequest = { confirmEmptyTrash = false },
            title = { Text("Empty trash?") },
            text = { Text("All ${state.trashedCount} PDFs in Trash, with their notes and bookmarks, will be removed from this device. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmEmptyTrash = false
                    onEmptyTrash()
                }) { Text("Empty trash") }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmptyTrash = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun OpenTabPill(tab: OpenTab, onOpen: () -> Unit, onClose: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 1.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onOpen) {
                Text(
                    text = tab.document.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 150.dp),
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Close tab ${tab.document.title}",
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

private sealed interface ThumbnailState {
    data object Loading : ThumbnailState
    data object Locked : ThumbnailState
    data object Unavailable : ThumbnailState
    data class Ready(val bitmap: Bitmap) : ThumbnailState
}

@Composable
private fun DocumentCard(
    document: Document,
    filter: LibraryFilter,
    thumbnailLoader: PdfThumbnailLoader,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var thumbnail by remember(document.id) {
        mutableStateOf<ThumbnailState>(if (document.isEncrypted) ThumbnailState.Locked else ThumbnailState.Loading)
    }
    LaunchedEffect(document.id) {
        thumbnail = when {
            document.isEncrypted -> ThumbnailState.Locked
            document.pageCount <= 0 -> ThumbnailState.Unavailable
            else -> {
                val bitmap = thumbnailLoader.load(document)
                if (bitmap != null) ThumbnailState.Ready(bitmap) else ThumbnailState.Unavailable
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                when (val t = thumbnail) {
                    is ThumbnailState.Ready -> Image(
                        bitmap = t.bitmap.asImageBitmap(),
                        contentDescription = "First page of ${document.title}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                    )
                    ThumbnailState.Loading -> CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                    ThumbnailState.Locked -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = "Password protected",
                            modifier = Modifier.size(34.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Password protected",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ThumbnailState.Unavailable -> Icon(
                        Icons.Filled.Description,
                        contentDescription = "No preview available",
                        modifier = Modifier.size(38.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (document.isFavorite && filter != LibraryFilter.TRASH) {
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = "Favorite",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .size(18.dp),
                    )
                }
                Box(Modifier.align(Alignment.TopEnd)) {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "Actions for ${document.title}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (filter == LibraryFilter.TRASH) {
                            DropdownMenuItem(
                                text = { Text("Restore") },
                                onClick = { menuOpen = false; onRestore() },
                                leadingIcon = { Icon(Icons.Filled.RestoreFromTrash, contentDescription = null) },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete permanently") },
                                onClick = { menuOpen = false; onDeleteForever() },
                                leadingIcon = { Icon(Icons.Filled.DeleteForever, contentDescription = null) },
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Open") },
                                onClick = { menuOpen = false; onOpen() },
                                leadingIcon = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
                            )
                            DropdownMenuItem(
                                text = { Text(if (document.isFavorite) "Remove from favorites" else "Add to favorites") },
                                onClick = { menuOpen = false; onToggleFavorite() },
                                leadingIcon = {
                                    Icon(
                                        if (document.isFavorite) Icons.Filled.StarBorder else Icons.Filled.Star,
                                        contentDescription = null,
                                    )
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Rename") },
                                onClick = { menuOpen = false; onRename() },
                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                            )
                            DropdownMenuItem(
                                text = { Text("Move to folder") },
                                onClick = { menuOpen = false; onMove() },
                                leadingIcon = { Icon(Icons.Filled.DriveFileMove, contentDescription = null) },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Move to trash") },
                                onClick = { menuOpen = false; onTrash() },
                                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                            )
                        }
                    }
                }
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    text = document.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = documentMeta(document),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
        }
    }
}

private fun documentMeta(document: Document): String {
    val pages = when {
        document.pageCount > 0 -> "${document.pageCount} ${if (document.pageCount == 1) "page" else "pages"}"
        document.isEncrypted -> "Locked PDF"
        else -> "No pages"
    }
    val size = Formatters.fileSize(document.sizeBytes)
    val progress = if (document.lastOpenedAt != null && document.pageCount > 0) {
        " · Page ${(document.lastPage + 1).coerceAtMost(document.pageCount)}"
    } else {
        ""
    }
    return "$pages · $size$progress"
}

@Composable
private fun EmptyLibrary(state: LibraryUiState, onImportClick: () -> Unit, onClearSearch: () -> Unit) {
    val hasQuery = state.query.isNotBlank()
    val title: String
    val body: String
    when {
        hasQuery -> {
            title = "No results"
            body = "No PDF matches \"${state.query.trim()}\"."
        }
        state.filter == LibraryFilter.TRASH -> {
            title = "Trash is empty"
            body = "PDFs you move to trash appear here. You can restore them at any time."
        }
        state.filter == LibraryFilter.FAVORITES -> {
            title = "No favorites yet"
            body = "Mark a PDF as a favorite from its card menu to keep it close."
        }
        state.selectedFolderId != null -> {
            title = "This folder is empty"
            body = "Move a PDF into this folder from its card menu."
        }
        else -> {
            title = "Your library is empty"
            body = "Import a PDF from this device. It stays on this device unless you share it."
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Filled.PictureAsPdf,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        if (hasQuery) {
            TextButton(onClick = onClearSearch) { Text("Clear search") }
        } else if (state.filter == LibraryFilter.ALL && state.activeCount == 0) {
            Button(onClick = onImportClick) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Import PDF")
            }
        }
    }
}

@Composable
private fun FolderChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    label: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember(title) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it.take(120) },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value.trim()) }, enabled = value.isNotBlank()) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun sortOptions(): List<Pair<LibrarySort, String>> = listOf(
    LibrarySort.RECENT to "Recent",
    LibrarySort.TITLE to "Title (A–Z)",
    LibrarySort.ADDED to "Date added",
    LibrarySort.SIZE to "File size",
)
