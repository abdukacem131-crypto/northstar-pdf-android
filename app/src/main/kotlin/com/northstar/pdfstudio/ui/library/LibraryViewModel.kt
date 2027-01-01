package com.northstar.pdfstudio.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.northstar.pdfstudio.core.model.ClosedTab
import com.northstar.pdfstudio.core.model.Document
import com.northstar.pdfstudio.core.model.Folder
import com.northstar.pdfstudio.core.model.LibrarySort
import com.northstar.pdfstudio.core.model.OpenTab
import com.northstar.pdfstudio.core.util.toUserMessage
import com.northstar.pdfstudio.domain.repository.DocumentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LibraryFilter { ALL, FAVORITES, TRASH }

data class LibraryUiState(
    val loading: Boolean = true,
    val documents: List<Document> = emptyList(),
    val activeCount: Int = 0,
    val trashedCount: Int = 0,
    val folders: List<Folder> = emptyList(),
    val openTabs: List<OpenTab> = emptyList(),
    val closedTabs: List<ClosedTab> = emptyList(),
    val query: String = "",
    val sort: LibrarySort = LibrarySort.RECENT,
    val filter: LibraryFilter = LibraryFilter.ALL,
    val selectedFolderId: String? = null,
    val importing: Boolean = false,
    val message: String? = null,
    val totalActiveBytes: Long = 0,
)

private data class LocalState(
    val query: String = "",
    val sort: LibrarySort = LibrarySort.RECENT,
    val filter: LibraryFilter = LibraryFilter.ALL,
    val selectedFolderId: String? = null,
    val importing: Boolean = false,
    val message: String? = null,
)

class LibraryViewModel(private val repository: DocumentRepository) : ViewModel() {

    private val local = MutableStateFlow(LocalState())

    private val libraryFlow = combine(
        repository.observeActiveDocuments(),
        repository.observeTrashedDocuments(),
        repository.observeFolders(),
    ) { active, trashed, folders -> Triple(active, trashed, folders) }

    private val sessionFlow = combine(
        repository.observeOpenTabs(),
        repository.observeClosedTabs(),
        local,
    ) { tabs, closed, localState -> Triple(tabs, closed, localState) }

    val uiState: StateFlow<LibraryUiState> = combine(libraryFlow, sessionFlow) { library, session ->
        val (active, trashed, folders) = library
        val (tabs, closed, localState) = session
        buildState(active, trashed, folders, tabs, closed, localState)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    private fun buildState(
        active: List<Document>,
        trashed: List<Document>,
        folders: List<Folder>,
        tabs: List<OpenTab>,
        closed: List<ClosedTab>,
        localState: LocalState,
    ): LibraryUiState {
        val filter = localState.filter
        val source = when (filter) {
            LibraryFilter.ALL -> active
            LibraryFilter.FAVORITES -> active.filter { it.isFavorite }
            LibraryFilter.TRASH -> trashed
        }
        val folderId = if (filter == LibraryFilter.ALL) localState.selectedFolderId else null
        val query = localState.query.trim()
        val filtered = source.filter { doc ->
            val inFolder = folderId == null || doc.folderId == folderId
            val matchesQuery = query.isEmpty() ||
                doc.title.contains(query, ignoreCase = true) ||
                doc.originalFileName.contains(query, ignoreCase = true)
            inFolder && matchesQuery
        }
        val sorted = when (localState.sort) {
            LibrarySort.RECENT -> filtered.sortedWith(
                compareByDescending<Document> { it.lastOpenedAt ?: it.addedAt }.thenByDescending { it.addedAt },
            )
            LibrarySort.TITLE -> filtered.sortedBy { it.title.lowercase() }
            LibrarySort.ADDED -> filtered.sortedByDescending { it.addedAt }
            LibrarySort.SIZE -> filtered.sortedByDescending { it.sizeBytes }
        }
        return LibraryUiState(
            loading = false,
            documents = sorted,
            activeCount = active.size,
            trashedCount = trashed.size,
            folders = folders,
            openTabs = tabs,
            closedTabs = closed,
            query = localState.query,
            sort = localState.sort,
            filter = filter,
            selectedFolderId = folderId,
            importing = localState.importing,
            message = localState.message,
            totalActiveBytes = active.sumOf { it.sizeBytes },
        )
    }

    fun setQuery(query: String) = local.update { it.copy(query = query.take(100)) }

    fun setSort(sort: LibrarySort) = local.update { it.copy(sort = sort) }

    fun setFilter(filter: LibraryFilter) = local.update {
        it.copy(filter = filter, selectedFolderId = if (filter == LibraryFilter.ALL) it.selectedFolderId else null)
    }

    fun selectFolder(folderId: String?) = local.update {
        it.copy(selectedFolderId = folderId, filter = LibraryFilter.ALL)
    }

    fun clearMessage() = local.update { it.copy(message = null) }

    fun importPdf(uri: Uri) {
        if (local.value.importing) return
        local.update { it.copy(importing = true) }
        viewModelScope.launch {
            try {
                val current = local.value
                val folderId = if (current.filter == LibraryFilter.ALL) current.selectedFolderId else null
                val document = repository.importPdf(uri, folderId)
                local.update { it.copy(message = "Imported \"${document.title}\"") }
            } catch (t: Throwable) {
                local.update { it.copy(message = t.toUserMessage()) }
            } finally {
                local.update { it.copy(importing = false) }
            }
        }
    }

    fun toggleFavorite(document: Document) = runAction(
        successMessage = if (document.isFavorite) "Removed from favorites" else "Added to favorites",
    ) {
        repository.setFavorite(document.id, !document.isFavorite)
    }

    fun rename(document: Document, newTitle: String) = runAction(null) {
        repository.renameDocument(document.id, newTitle)
    }

    fun createFolder(name: String) = runAction(null) {
        repository.createFolder(name)
    }

    fun deleteFolder(folder: Folder) = runAction("Folder deleted. Its PDFs are still in your library.") {
        repository.deleteFolder(folder.id)
        local.update { if (it.selectedFolderId == folder.id) it.copy(selectedFolderId = null) else it }
    }

    fun moveToFolder(document: Document, folderId: String?) = runAction(
        successMessage = if (folderId == null) "Removed from folder" else "Moved to folder",
    ) {
        repository.moveToFolder(document.id, folderId)
    }

    fun trash(document: Document) = runAction("Moved to trash. You can restore it from Trash.") {
        repository.trashDocument(document.id)
    }

    fun restore(document: Document) = runAction("Restored to library") {
        repository.restoreDocument(document.id)
    }

    fun deleteForever(document: Document) = runAction("Deleted permanently") {
        repository.deleteForever(document.id)
    }

    fun emptyTrash() = runAction("Trash is empty") {
        repository.emptyTrash()
    }

    fun closeTab(documentId: String) {
        viewModelScope.launch {
            runCatching { repository.closeTab(documentId) }
        }
    }

    private fun runAction(successMessage: String?, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                if (successMessage != null) local.update { it.copy(message = successMessage) }
            } catch (t: Throwable) {
                local.update { it.copy(message = t.toUserMessage()) }
            }
        }
    }
}
