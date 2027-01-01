package com.northstar.pdfstudio.ui.reader

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.northstar.pdfstudio.core.annotation.AnnotationEditing
import com.northstar.pdfstudio.core.annotation.StrokeProcessing
import com.northstar.pdfstudio.core.model.Annotation
import com.northstar.pdfstudio.core.model.AppSettings
import com.northstar.pdfstudio.core.model.Bookmark
import com.northstar.pdfstudio.core.model.Document
import com.northstar.pdfstudio.core.model.EditorTool
import com.northstar.pdfstudio.core.model.GestureAction
import com.northstar.pdfstudio.core.model.ImageAnnotation
import com.northstar.pdfstudio.core.model.OpenTab
import com.northstar.pdfstudio.core.model.OutlineEntry
import com.northstar.pdfstudio.core.model.PdfPageInfo
import com.northstar.pdfstudio.core.model.PenKind
import com.northstar.pdfstudio.core.model.ReadingMode
import com.northstar.pdfstudio.core.model.SearchHit
import com.northstar.pdfstudio.core.model.StrokeAnnotation
import com.northstar.pdfstudio.core.util.toUserMessage
import com.northstar.pdfstudio.domain.pdf.ExportException
import com.northstar.pdfstudio.domain.pdf.ExportMode
import com.northstar.pdfstudio.domain.pdf.ExportRequest
import com.northstar.pdfstudio.domain.pdf.PdfEngine
import com.northstar.pdfstudio.domain.pdf.PdfOpenException
import com.northstar.pdfstudio.domain.pdf.PdfSession
import com.northstar.pdfstudio.domain.repository.AnnotationRepository
import com.northstar.pdfstudio.domain.repository.DocumentRepository
import com.northstar.pdfstudio.domain.repository.SettingsRepository
import com.northstar.pdfstudio.domain.storage.DocumentStore
import com.northstar.pdfstudio.domain.storage.InvalidPdfFileException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class SaveStatus { SAVED, SAVING, ERROR }

sealed interface ReaderEvent {
    data class OpenDocument(val documentId: String) : ReaderEvent
    data object CloseReader : ReaderEvent
    data class ShareExported(val file: File) : ReaderEvent
}

data class ReaderUiState(
    val document: Document? = null,
    val loading: Boolean = true,
    val opening: Boolean = false,
    val missing: Boolean = false,
    val passwordPrompt: Boolean = false,
    val passwordError: String? = null,
    val openError: String? = null,
    val pageCount: Int = 0,
    val currentPage: Int = 0,
    val mode: ReadingMode = ReadingMode.PAGED,
    val zoom: Float = 1f,
    val generation: Int = 0,
    val scrollNonce: Int = 0,
    val outline: List<OutlineEntry> = emptyList(),
    val tabs: List<OpenTab> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
    val annotations: Map<Int, List<Annotation>> = emptyMap(),
    val selectedIds: Set<String> = emptySet(),
    val tool: EditorTool = EditorTool.HAND,
    val pen: PenKind = PenKind.BALLPOINT,
    val colorArgb: Long = 0xFF1F2A44,
    val strokeWidth: Float = 2.2f,
    val settings: AppSettings = AppSettings(),
    val saveStatus: SaveStatus = SaveStatus.SAVED,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val searchOpen: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<SearchHit> = emptyList(),
    val searching: Boolean = false,
    val searchDone: Int = 0,
    val searchTotal: Int = 0,
    val searchError: String? = null,
    val navigateOpen: Boolean = false,
    val exporting: Boolean = false,
    val exportDone: Int = 0,
    val exportTotal: Int = 0,
    val message: String? = null,
)

/**
 * Owns one reader session. A PDF password is passed directly to the engine and is never put in
 * [ReaderUiState], persisted, or logged. Closing this ViewModel closes the PDF session, so an
 * encrypted document asks for its password again next time.
 */
class ReaderViewModel(
    private val documentId: String,
    private val repository: DocumentRepository,
    private val annotationRepository: AnnotationRepository,
    private val pdfEngine: PdfEngine,
    private val documentStore: DocumentStore,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ReaderUiState())
    val state: StateFlow<ReaderUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<ReaderEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<ReaderEvent> = _events.asSharedFlow()

    @Volatile
    private var session: PdfSession? = null

    private val infoCache = ConcurrentHashMap<Int, PdfPageInfo>()

    private val bitmapCache = object : LruCache<String, Bitmap>(cacheSizeKb()) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val undoStack = ArrayDeque<PageSnapshot>()
    private val redoStack = ArrayDeque<PageSnapshot>()
    private var eraserUndoPushed = false

    private var readingSaveJob: Job? = null
    private var searchJob: Job? = null
    private var exportJob: Job? = null
    private var exportWorkFile: File? = null
    private var saveTicket = 0L
    private var lastSaveRequested = 0L
    private var completedSave = 0L

    init {
        viewModelScope.launch {
            repository.observeOpenTabs().collect { tabs -> _state.update { it.copy(tabs = tabs) } }
        }
        viewModelScope.launch {
            repository.observeBookmarks(documentId).collect { bookmarks -> _state.update { it.copy(bookmarks = bookmarks) } }
        }
        viewModelScope.launch {
            settingsRepository.settings.collect { settings -> _state.update { it.copy(settings = settings) } }
        }
        viewModelScope.launch { loadDocument() }
    }

    private suspend fun loadDocument() {
        val document = repository.getDocument(documentId)
        if (document == null) {
            _state.update { it.copy(loading = false, missing = true) }
            return
        }
        val settings = settingsRepository.settings.first()
        _state.update {
            it.copy(
                document = document,
                loading = false,
                settings = settings,
                mode = document.lastMode ?: settings.defaultView,
                zoom = document.lastZoom.coerceIn(MIN_ZOOM, MAX_ZOOM),
                currentPage = document.lastPage.coerceAtLeast(0),
            )
        }
        runCatching { repository.markOpened(documentId) }
        runCatching { repository.openTab(documentId) }
        if (document.isEncrypted) {
            _state.update { it.copy(passwordPrompt = true, passwordError = null) }
        } else {
            openSession(password = null)
        }
    }

    /** Opens (or retries opening) the PDF. [password] stays in memory for this call only. */
    private fun openSession(password: String?) {
        val document = _state.value.document ?: return
        viewModelScope.launch {
            _state.update { it.copy(opening = true, passwordPrompt = false, passwordError = null, openError = null) }
            try {
                val newSession = withContext(Dispatchers.IO) { pdfEngine.open(repository.pdfFile(document), password) }
                session?.let { old -> runCatching { old.close() } }
                session = newSession
                bitmapCache.evictAll()
                infoCache.clear()
                val count = newSession.pageCount
                if (count <= 0) {
                    runCatching { newSession.close() }
                    session = null
                    _state.update { it.copy(opening = false, openError = "This PDF has no pages.") }
                    return@launch
                }
                runCatching { repository.updatePageCount(documentId, count) }
                val startPage = _state.value.currentPage.coerceIn(0, count - 1)
                val outline = runCatching { newSession.outline }.getOrDefault(emptyList())
                val annotations = runCatching { annotationRepository.loadAll(documentId) }.getOrDefault(emptyMap())
                val info = runCatching { withContext(Dispatchers.Default) { newSession.pageInfo(startPage) } }.getOrNull()
                if (info != null) infoCache[startPage] = info
                undoStack.clear()
                redoStack.clear()
                _state.update {
                    it.copy(
                        opening = false,
                        passwordPrompt = false,
                        passwordError = null,
                        openError = null,
                        pageCount = count,
                        currentPage = startPage,
                        outline = outline,
                        annotations = annotations,
                        selectedIds = emptySet(),
                        generation = it.generation + 1,
                        canUndo = false,
                        canRedo = false,
                        saveStatus = SaveStatus.SAVED,
                    )
                }
            } catch (e: PdfOpenException.WrongPassword) {
                _state.update { it.copy(opening = false, passwordPrompt = true, passwordError = e.message) }
            } catch (e: PdfOpenException.PasswordRequired) {
                _state.update { it.copy(opening = false, passwordPrompt = true, passwordError = null) }
            } catch (e: PdfOpenException.NoPages) {
                _state.update { it.copy(opening = false, openError = e.message) }
            } catch (t: Throwable) {
                _state.update { it.copy(opening = false, openError = t.toUserMessage()) }
            }
        }
    }

    /** Called by the password dialog. The string is not stored in state or saved anywhere. */
    fun submitPassword(password: String) {
        if (_state.value.opening) return
        openSession(password.ifEmpty { null })
    }

    fun dismissPasswordPrompt() {
        _state.update { it.copy(passwordPrompt = false, passwordError = null) }
    }

    fun requestPassword() {
        _state.update { it.copy(passwordPrompt = true, passwordError = null) }
    }

    fun retryOpen() {
        val document = _state.value.document ?: return
        if (document.isEncrypted) {
            _state.update { it.copy(passwordPrompt = true, passwordError = null, openError = null) }
        } else {
            openSession(null)
        }
    }

    /* ───────────── reading session ───────────── */

    suspend fun pageInfo(pageIndex: Int): PdfPageInfo? {
        infoCache[pageIndex]?.let { return it }
        val currentSession = session ?: return null
        val generation = _state.value.generation
        val info = runCatching { withContext(Dispatchers.Default) { currentSession.pageInfo(pageIndex) } }.getOrNull() ?: return null
        if (generation == _state.value.generation) infoCache[pageIndex] = info
        return info
    }

    /** Renders a page at a width bucket. Safe to call from multiple page composables. */
    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): Bitmap? {
        val currentSession = session ?: return null
        val generation = _state.value.generation
        val bucket = bucketWidth(targetWidthPx)
        val key = "$generation:$pageIndex:$bucket"
        bitmapCache.get(key)?.let { return it }
        val bitmap = runCatching {
            withContext(Dispatchers.Default) { currentSession.renderPage(pageIndex, bucket) }
        }.getOrNull() ?: return null
        if (generation == _state.value.generation) bitmapCache.put(key, bitmap)
        return bitmap
    }

    fun mediaFile(fileName: String): File? = documentStore.mediaFile(documentId, fileName)

    fun goToPage(index: Int) {
        val count = _state.value.pageCount
        if (count <= 0) return
        val target = index.coerceIn(0, count - 1)
        _state.update {
            it.copy(
                currentPage = target,
                selectedIds = if (target == it.currentPage) it.selectedIds else emptySet(),
                scrollNonce = it.scrollNonce + 1,
            )
        }
        viewModelScope.launch {
            pageInfo(target)
            persistReadingStateNow()
        }
    }

    fun nextPage() = goToPage(_state.value.currentPage + 1)

    fun previousPage() = goToPage(_state.value.currentPage - 1)

    /** Used by continuous scrolling. Does not force a scroll back to this page. */
    fun onVisiblePageChanged(index: Int) {
        val count = _state.value.pageCount
        if (index !in 0 until count) return
        if (_state.value.currentPage == index) return
        _state.update { it.copy(currentPage = index, selectedIds = emptySet()) }
        scheduleReadingStateSave()
    }

    fun setMode(mode: ReadingMode) {
        _state.update {
            it.copy(
                mode = mode,
                selectedIds = emptySet(),
                tool = if (mode == ReadingMode.OVERVIEW) EditorTool.HAND else it.tool,
                scrollNonce = it.scrollNonce + 1,
            )
        }
        viewModelScope.launch { persistReadingStateNow() }
    }

    fun setZoom(zoom: Float) {
        val clamped = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        _state.update { it.copy(zoom = clamped) }
        scheduleReadingStateSave()
    }

    fun showMessage(message: String) = _state.update { it.copy(message = message) }

    fun clearMessage() = _state.update { it.copy(message = null) }

    fun applyGestureAction(action: GestureAction) {
        when (action) {
            GestureAction.NONE -> Unit
            GestureAction.UNDO -> undo()
            GestureAction.REDO -> redo()
            GestureAction.NEXT_PAGE -> nextPage()
            GestureAction.PREVIOUS_PAGE -> previousPage()
            GestureAction.CLEAR_SELECTION -> clearSelection()
        }
    }

    fun toggleFullScreenPreference(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.update { it.copy(fullScreenReading = enabled) } }
    }

    private fun scheduleReadingStateSave() {
        readingSaveJob?.cancel()
        readingSaveJob = viewModelScope.launch {
            delay(_state.value.settings.autosaveDelayMs.toLong())
            persistReadingStateNow()
        }
    }

    private suspend fun persistReadingStateNow() {
        val current = _state.value
        if (current.pageCount <= 0) return
        runCatching { repository.saveReadingState(documentId, current.currentPage, current.zoom, current.mode) }
    }

    /** Called when the reader goes to the background so the latest position and edits are stored. */
    fun flushNow() {
        viewModelScope.launch {
            persistReadingStateNow()
            saveCurrentPageIfLoaded()
        }
    }

    private fun saveCurrentPageIfLoaded() {
        val current = _state.value
        if (current.pageCount <= 0) return
        savePageNow(current.currentPage)
    }

    /* ───────────── tabs and bookmarks ───────────── */

    fun closeTab(tabDocumentId: String) {
        viewModelScope.launch {
            val tabs = _state.value.tabs
            val index = tabs.indexOfFirst { it.documentId == tabDocumentId }
            val wasCurrent = tabDocumentId == documentId
            runCatching { repository.closeTab(tabDocumentId) }
            if (wasCurrent) {
                val remaining = tabs.filterNot { it.documentId == tabDocumentId }
                val target = remaining.getOrNull(index)?.documentId ?: remaining.getOrNull(index - 1)?.documentId
                if (target != null) _events.emit(ReaderEvent.OpenDocument(target)) else _events.emit(ReaderEvent.CloseReader)
            }
        }
    }

    fun reopenLastClosedTab() {
        viewModelScope.launch {
            val reopened = runCatching { repository.reopenLastClosedTab() }.getOrNull()
            if (reopened != null) _events.emit(ReaderEvent.OpenDocument(reopened)) else showMessage("No closed tabs to reopen")
        }
    }

    fun toggleBookmark() {
        val page = _state.value.currentPage
        viewModelScope.launch {
            val exists = _state.value.bookmarks.any { it.pageIndex == page }
            val result = runCatching {
                if (exists) repository.removeBookmark(documentId, page)
                else repository.setBookmark(documentId, page, "Page ${page + 1}")
            }
            if (result.isFailure) showMessage("The bookmark could not be saved.")
        }
    }

    fun removeBookmark(pageIndex: Int) {
        viewModelScope.launch {
            runCatching { repository.removeBookmark(documentId, pageIndex) }
                .onFailure { showMessage("The bookmark could not be removed.") }
        }
    }

    /* ───────────── search ───────────── */

    fun openSearchSheet() = _state.update {
        it.copy(searchOpen = true, searchError = if (it.pageCount <= 0) "Open the PDF first to search it." else it.searchError)
    }

    fun closeSearchSheet() {
        searchJob?.cancel()
        searchJob = null
        _state.update { it.copy(searchOpen = false, searching = false) }
    }

    fun setSearchQuery(query: String) = _state.update { it.copy(searchQuery = query.take(120)) }

    fun runSearch() {
        val query = _state.value.searchQuery.trim()
        if (query.isEmpty()) {
            _state.update { it.copy(searchError = "Type a word or phrase to search for.", searchResults = emptyList()) }
            return
        }
        val currentSession = session
        if (currentSession == null) {
            _state.update { it.copy(searchError = "Open the PDF first to search it.") }
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    searching = true,
                    searchResults = emptyList(),
                    searchError = null,
                    searchDone = 0,
                    searchTotal = it.pageCount,
                )
            }
            try {
                val hits = withContext(Dispatchers.Default) {
                    currentSession.search(query) { done, total ->
                        _state.update { it.copy(searchDone = done, searchTotal = total) }
                    }
                }
                _state.update { it.copy(searching = false, searchResults = hits) }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                _state.update { it.copy(searching = false, searchError = "Search could not finish on this PDF.") }
            }
        }
    }

    fun openNavigateSheet() = _state.update { it.copy(navigateOpen = true) }

    fun closeNavigateSheet() = _state.update { it.copy(navigateOpen = false) }

    /* ───────────── tools and annotations ───────────── */

    fun setTool(tool: EditorTool) {
        _state.update {
            it.copy(
                tool = tool,
                selectedIds = if (tool == EditorTool.SELECT) it.selectedIds else emptySet(),
            )
        }
    }

    fun selectPen(pen: PenKind) {
        _state.update {
            val width = if (it.pen == pen) it.strokeWidth else defaultWidthFor(pen)
            val color = if (pen == PenKind.HIGHLIGHTER && it.colorArgb == INK_DEFAULT) HIGHLIGHTER_DEFAULT else if (pen != PenKind.HIGHLIGHTER && it.colorArgb == HIGHLIGHTER_DEFAULT) INK_DEFAULT else it.colorArgb
            it.copy(tool = EditorTool.PEN, pen = pen, strokeWidth = width, colorArgb = color, selectedIds = emptySet())
        }
    }

    fun setColor(colorArgb: Long) = _state.update { it.copy(colorArgb = colorArgb) }

    fun setStrokeWidth(width: Float) = _state.update { it.copy(strokeWidth = width.coerceIn(0.8f, 48f)) }

    fun clearSelection() = _state.update { it.copy(selectedIds = emptySet()) }

    /** Commits a finished stroke. Width factors are baked from the current pressure setting. */
    fun commitStroke(stroke: StrokeAnnotation) {
        if (stroke.points.isEmpty()) return
        val page = _state.value.currentPage
        val sensitivity = _state.value.settings.pressureSensitivity
        val widths = stroke.points.map { point ->
            StrokeProcessing.widthForSample(stroke.pen, 1f, point.pressure, sensitivity).coerceIn(0.2f, 1.3f)
        }
        val stored = stroke.copy(widths = widths)
        pushUndo(page)
        updatePage(page) { it + stored }
        savePageNow(page)
    }

    fun selectAt(pageIndex: Int, x: Float, y: Float) {
        val annotations = _state.value.annotations[pageIndex].orEmpty()
        val hit = AnnotationEditing.findAt(annotations, x, y, padding = 8f)
        _state.update { it.copy(selectedIds = if (hit != null) setOf(hit.id) else emptySet()) }
    }

    fun deleteSelected() {
        val page = _state.value.currentPage
        val selected = _state.value.selectedIds
        if (selected.isEmpty()) return
        pushUndo(page)
        updatePage(page) { AnnotationEditing.removeSelection(it, selected) }
        _state.update { it.copy(selectedIds = emptySet()) }
        savePageNow(page)
    }

    fun duplicateSelected() {
        val page = _state.value.currentPage
        val selected = _state.value.selectedIds
        if (selected.isEmpty()) return
        pushUndo(page)
        var newIds: Set<String> = emptySet()
        updatePage(page) { list ->
            val (copy, ids) = AnnotationEditing.duplicateSelection(list, selected, offset = 16f) { UUID.randomUUID().toString() }
            newIds = ids
            copy
        }
        _state.update { it.copy(selectedIds = newIds) }
        savePageNow(page)
    }

    fun beginMoveSelection() {
        val page = _state.value.currentPage
        if (_state.value.selectedIds.isEmpty()) return
        pushUndo(page)
    }

    fun moveSelectionBy(dxPage: Float, dyPage: Float) {
        val page = _state.value.currentPage
        val selected = _state.value.selectedIds
        if (selected.isEmpty()) return
        updatePage(page) { AnnotationEditing.moveSelection(it, selected, dxPage, dyPage) }
    }

    fun endMoveSelection() {
        savePageNow(_state.value.currentPage)
    }

    fun beginEraseGesture() {
        eraserUndoPushed = false
    }

    fun eraseAt(x: Float, y: Float, radius: Float) {
        val page = _state.value.currentPage
        val before = _state.value.annotations[page].orEmpty()
        val after = AnnotationEditing.eraseStrokesNear(before, x, y, radius)
        if (after.size == before.size) return
        if (!eraserUndoPushed) {
            pushUndo(page)
            eraserUndoPushed = true
        }
        updatePage(page) { after }
        val remainingIds = after.mapTo(mutableSetOf()) { it.id }
        _state.update { it.copy(selectedIds = it.selectedIds.filterTo(mutableSetOf()) { id -> id in remainingIds }) }
    }

    fun endEraseGesture() {
        if (eraserUndoPushed) {
            eraserUndoPushed = false
            savePageNow(_state.value.currentPage)
        }
    }

    fun undo() {
        val snapshot = undoStack.removeLastOrNull() ?: return
        val current = _state.value.annotations[snapshot.pageIndex].orEmpty()
        redoStack.addLast(PageSnapshot(snapshot.pageIndex, current))
        applyRestored(snapshot)
        refreshHistoryFlags()
    }

    fun redo() {
        val snapshot = redoStack.removeLastOrNull() ?: return
        val current = _state.value.annotations[snapshot.pageIndex].orEmpty()
        undoStack.addLast(PageSnapshot(snapshot.pageIndex, current))
        while (undoStack.size > MAX_HISTORY) undoStack.removeFirst()
        applyRestored(snapshot)
        refreshHistoryFlags()
    }

    fun retrySave() {
        viewModelScope.launch {
            _state.update { it.copy(saveStatus = SaveStatus.SAVING) }
            val result = runCatching {
                for ((page, list) in _state.value.annotations) {
                    annotationRepository.savePage(documentId, page, list)
                }
                persistReadingStateNow()
            }
            if (result.isSuccess) {
                _state.update { it.copy(saveStatus = SaveStatus.SAVED, message = "Changes saved") }
            } else {
                _state.update { it.copy(saveStatus = SaveStatus.ERROR, message = "Changes could not be saved. Check free storage.") }
            }
        }
    }

    /** Copies an image or GIF into app storage and places it on the current page. */
    fun insertImage(uri: Uri, mimeType: String?) {
        viewModelScope.launch {
            try {
                val fileName = documentStore.importMedia(uri, documentId, mimeType)
                val file = documentStore.mediaFile(documentId, fileName) ?: throw InvalidPdfFileException("The image could not be opened.")
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, options)
                if (options.outWidth <= 0 || options.outHeight <= 0) {
                    file.delete()
                    throw InvalidPdfFileException("This image is damaged or not supported.")
                }
                if (options.outWidth > MAX_IMAGE_SIDE || options.outHeight > MAX_IMAGE_SIDE) {
                    file.delete()
                    throw InvalidPdfFileException("This image is too large to insert. Use an image up to 4096 pixels per side.")
                }
                val page = _state.value.currentPage
                val info = pageInfo(page) ?: throw IllegalStateException("The page is not ready yet.")
                val pageW = info.displayWidthPoints
                val pageH = info.displayHeightPoints
                val aspect = options.outHeight.toFloat() / options.outWidth.toFloat()
                var width = minOf(pageW * 0.45f, 260f)
                var height = width * aspect
                if (height > pageH * 0.6f) {
                    height = pageH * 0.6f
                    width = height / aspect
                }
                val annotation = ImageAnnotation(
                    id = UUID.randomUUID().toString(),
                    x = (pageW - width) / 2f,
                    y = (pageH - height) / 2f,
                    width = width,
                    height = height,
                    fileName = fileName,
                    isGif = mimeType.equals("image/gif", ignoreCase = true) || fileName.endsWith(".gif"),
                )
                pushUndo(page)
                updatePage(page) { it + annotation }
                _state.update { it.copy(selectedIds = setOf(annotation.id), tool = EditorTool.SELECT) }
                savePageNow(page)
            } catch (t: Throwable) {
                showMessage(t.toUserMessage())
            }
        }
    }

    /* ───────────── export ───────────── */

    /**
     * Exports selected pages on the already-open session. [destination] is a document-provider URI
     * when saving to device and null when sharing. The export password lives only in [options]
     * for this call and is never written to state or storage.
     */
    fun startExport(destination: Uri?, share: Boolean, options: ExportOptions) {
        if (_state.value.exporting) return
        val currentSession = session
        val document = _state.value.document
        if (currentSession == null || document == null) {
            showMessage("Open the PDF before exporting it.")
            return
        }
        val annotations = _state.value.annotations
        val directory = documentStore.exportsDirectory()
        val workFile = if (share) {
            File(directory, "Northstar-${safeExportName(document.title)}-${System.currentTimeMillis()}.pdf")
        } else {
            File(directory, "export-${document.id.take(12)}.part")
        }
        runCatching { workFile.delete() }
        val mediaFiles = buildMap {
            annotations.values.flatten().filterIsInstance<ImageAnnotation>().forEach { image ->
                documentStore.mediaFile(documentId, image.fileName)?.let { file -> put(image.fileName, file) }
            }
        }
        val request = ExportRequest(
            outputFile = workFile,
            pages = options.pages,
            mode = if (options.flattened) ExportMode.FLATTENED else ExportMode.PRESERVE_TEXT,
            anonymous = options.anonymous,
            outputPassword = options.password,
            annotations = annotations,
            mediaFiles = mediaFiles,
        )
        exportWorkFile = workFile
        _state.update { it.copy(exporting = true, exportDone = 0, exportTotal = options.pages.size) }
        exportJob = viewModelScope.launch {
            try {
                currentSession.export(request) { done, total ->
                    _state.update { it.copy(exportDone = done, exportTotal = total) }
                }
                if (share) {
                    _state.update {
                        it.copy(
                            exporting = false,
                            exportDone = 0,
                            exportTotal = 0,
                            message = "Exported ${options.pages.size} page(s). Choose an app to share the PDF.",
                        )
                    }
                    _events.emit(ReaderEvent.ShareExported(workFile))
                } else {
                    val uri = destination ?: throw ExportException("Choose where to save the exported PDF.")
                    documentStore.copyToUri(workFile, uri)
                    workFile.delete()
                    _state.update {
                        it.copy(
                            exporting = false,
                            exportDone = 0,
                            exportTotal = 0,
                            message = "Exported ${options.pages.size} page(s) to the selected location.",
                        )
                    }
                }
            } catch (c: CancellationException) {
                cleanupExport(workFile)
                _state.update { it.copy(exporting = false, exportDone = 0, exportTotal = 0, message = "Export cancelled.") }
                throw c
            } catch (t: Throwable) {
                cleanupExport(workFile)
                val message = when (t) {
                    is ExportException -> t.message ?: "The PDF could not be exported."
                    else -> "Export failed. " + t.toUserMessage()
                }
                _state.update { it.copy(exporting = false, exportDone = 0, exportTotal = 0, message = message) }
            } finally {
                exportJob = null
                exportWorkFile = null
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
    }

    private fun cleanupExport(file: File) {
        runCatching { file.delete() }
    }

    private fun safeExportName(title: String): String =
        title.replace(Regex("[^A-Za-z0-9-_ ]"), "").trim().replace(Regex("\\s+"), "-").take(40).ifBlank { "document" }

    private fun applyRestored(snapshot: PageSnapshot) {
        _state.update { current ->
            current.copy(
                annotations = current.annotations + (snapshot.pageIndex to snapshot.annotations),
                selectedIds = emptySet(),
                currentPage = snapshot.pageIndex,
                scrollNonce = if (current.mode != ReadingMode.PAGED) current.scrollNonce + 1 else current.scrollNonce,
            )
        }
        savePageNow(snapshot.pageIndex)
        viewModelScope.launch { persistReadingStateNow() }
    }

    private fun updatePage(pageIndex: Int, transform: (List<Annotation>) -> List<Annotation>) {
        _state.update { current ->
            val before = current.annotations[pageIndex].orEmpty()
            val after = transform(before)
            current.copy(annotations = current.annotations + (pageIndex to after))
        }
    }

    private fun pushUndo(pageIndex: Int) {
        undoStack.addLast(PageSnapshot(pageIndex, _state.value.annotations[pageIndex].orEmpty()))
        while (undoStack.size > MAX_HISTORY) undoStack.removeFirst()
        redoStack.clear()
        refreshHistoryFlags()
    }

    private fun refreshHistoryFlags() {
        _state.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty()) }
    }

    private fun savePageNow(pageIndex: Int) {
        val annotations = _state.value.annotations[pageIndex].orEmpty()
        val ticket = ++saveTicket
        lastSaveRequested = ticket
        _state.update { it.copy(saveStatus = SaveStatus.SAVING) }
        viewModelScope.launch {
            try {
                annotationRepository.savePage(documentId, pageIndex, annotations)
                completedSave = maxOf(completedSave, ticket)
                if (completedSave >= lastSaveRequested) {
                    _state.update { it.copy(saveStatus = SaveStatus.SAVED) }
                }
            } catch (t: Throwable) {
                _state.update { it.copy(saveStatus = SaveStatus.ERROR, message = "Could not save your changes. Check free storage and tap Retry.") }
            }
        }
    }

    override fun onCleared() {
        readingSaveJob?.cancel()
        searchJob?.cancel()
        exportJob?.cancel()
        exportWorkFile?.let { runCatching { it.delete() } }
        session?.let { runCatching { it.close() } }
        session = null
        bitmapCache.evictAll()
        super.onCleared()
    }

    private data class PageSnapshot(val pageIndex: Int, val annotations: List<Annotation>)

    companion object {
        const val MIN_ZOOM = 1f
        const val MAX_ZOOM = 6f
        const val MAX_HISTORY = 60
        const val MAX_IMAGE_SIDE = 4096
        const val INK_DEFAULT = 0xFF1F2A44
        const val HIGHLIGHTER_DEFAULT = 0xFFFFD84D

        fun defaultWidthFor(pen: PenKind): Float = when (pen) {
            PenKind.FOUNTAIN -> 2.8f
            PenKind.BALLPOINT -> 2.2f
            PenKind.PENCIL -> 1.8f
            PenKind.MARKER -> 8f
            PenKind.HIGHLIGHTER -> 14f
        }

        /** Rounds a requested bitmap width up to the nearest 256 px so zooming reuses cached renders. */
        fun bucketWidth(targetWidthPx: Int): Int {
            val stepped = ((targetWidthPx.coerceAtLeast(1) + 255) / 256) * 256
            return stepped.coerceIn(256, 2048)
        }

        private fun cacheSizeKb(): Int {
            val maxKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
            return (maxKb / 6).coerceIn(16 * 1024, 96 * 1024)
        }
    }
}
