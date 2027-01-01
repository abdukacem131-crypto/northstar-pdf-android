package com.northstar.pdfstudio.ui.reader

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.northstar.pdfstudio.core.model.EditorTool
import com.northstar.pdfstudio.core.model.ReadingMode
import com.northstar.pdfstudio.di.AppContainer
import java.io.File

@Composable
fun ReaderRoute(
    container: AppContainer,
    documentId: String,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTimer: () -> Unit,
) {
    val viewModel: ReaderViewModel = viewModel(
        key = "reader-$documentId",
        factory = viewModelFactory {
            initializer {
                ReaderViewModel(
                    documentId = documentId,
                    repository = container.documentRepository,
                    annotationRepository = container.annotationRepository,
                    pdfEngine = container.pdfEngine,
                    documentStore = container.documentStore,
                    settingsRepository = container.settingsRepository,
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(viewModel, documentId) {
        viewModel.events.collect { event ->
            when (event) {
                is ReaderEvent.OpenDocument -> onOpenDocument(event.documentId)
                ReaderEvent.CloseReader -> onBack()
                is ReaderEvent.ShareExported -> shareExportedPdf(context, event.file)
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) viewModel.flushNow()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    ReaderScreen(
        state = state,
        viewModel = viewModel,
        onBack = onBack,
        onOpenDocument = onOpenDocument,
        onOpenSettings = onOpenSettings,
        onOpenTimer = onOpenTimer,
    )
}

@Composable
fun ReaderScreen(
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    onBack: () -> Unit,
    onOpenDocument: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTimer: () -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var presentation by rememberSaveable { mutableStateOf(false) }
    val toolBeforePresentation = remember { mutableStateOf(EditorTool.HAND) }
    var jumpDialog by remember { mutableStateOf(false) }
    var exportDialog by rememberSaveable { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<ExportOptions?>(null) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    ImmersiveModeEffect(enabled = presentation || state.settings.fullScreenReading)

    val exportSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val options = pendingExport
        pendingExport = null
        if (uri == null) {
            viewModel.showMessage("Export cancelled.")
        } else if (options != null) {
            viewModel.startExport(uri, share = false, options = options)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            viewModel.insertImage(uri, mime)
        }
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearMessage()
    }

    val enterPresentation: () -> Unit = {
        toolBeforePresentation.value = if (state.tool == EditorTool.SELECT) EditorTool.HAND else state.tool
        viewModel.setTool(EditorTool.HAND)
        if (state.mode == ReadingMode.OVERVIEW) viewModel.setMode(ReadingMode.PAGED)
        presentation = true
    }
    val exitPresentation: () -> Unit = {
        presentation = false
        viewModel.setTool(toolBeforePresentation.value)
    }

    BackHandler(enabled = jumpDialog || exportDialog || presentation || state.passwordPrompt || state.searchOpen || state.navigateOpen) {
        when {
            jumpDialog -> jumpDialog = false
            exportDialog -> exportDialog = false
            presentation -> exitPresentation()
            state.passwordPrompt -> viewModel.dismissPasswordPrompt()
            state.searchOpen -> viewModel.closeSearchSheet()
            state.navigateOpen -> viewModel.closeNavigateSheet()
        }
    }

    if (presentation && state.pageCount > 0) {
        PresentationContent(
            state = state,
            viewModel = viewModel,
            onViewportChanged = { viewportSize = it },
            onExit = exitPresentation,
        )
        if (state.passwordPrompt) {
            PasswordDialog(error = state.passwordError, onSubmit = viewModel::submitPassword, onDismiss = viewModel::dismissPasswordPrompt)
        }
        return
    }

    Box(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        Scaffold(
            topBar = {
                Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
                    ReaderTopBar(
                        state = state,
                        viewModel = viewModel,
                        onBack = onBack,
                        onStartPresentation = enterPresentation,
                        onOpenSettings = onOpenSettings,
        onOpenTimer = onOpenTimer,
                        onExport = { exportDialog = true },
                    )
                    ReaderTabRow(state = state, onSelect = onOpenDocument, onClose = viewModel::closeTab)
                }
            },
            bottomBar = {
                if (state.pageCount > 0 && !state.opening && !state.loading && state.openError == null) {
                    ReaderBottomBar(
                        state = state,
                        viewModel = viewModel,
                        viewportSize = viewportSize,
                        onJumpClick = { jumpDialog = true },
                        onOpenImagePicker = {
                            imagePicker.launch(arrayOf("image/gif", "image/png", "image/jpeg", "image/webp"))
                        },
                    )
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { padding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                when {
                    state.loading -> ReaderStateMessage(title = "Loading…", loading = true)
                    state.missing || state.document == null -> ReaderStateMessage(
                        icon = Icons.Filled.ErrorOutline,
                        title = "This PDF is not available",
                        body = "It may have been removed from the library or moved to trash.",
                        primaryLabel = "Back to library",
                        onPrimary = onBack,
                    )
                    state.opening -> ReaderStateMessage(
                        title = "Opening PDF…",
                        body = state.document?.title.orEmpty(),
                        loading = true,
                    )
                    state.openError != null -> ReaderStateMessage(
                        icon = Icons.Filled.ErrorOutline,
                        title = "Could not open this PDF",
                        body = state.openError,
                        primaryLabel = "Try again",
                        onPrimary = viewModel::retryOpen,
                        secondaryLabel = "Back to library",
                        onSecondary = onBack,
                    )
                    state.pageCount <= 0 -> ReaderStateMessage(
                        icon = Icons.Filled.Lock,
                        title = "This PDF is locked",
                        body = "Enter the password to open it. The password is kept only for this session and is never saved.",
                        primaryLabel = "Enter password",
                        onPrimary = viewModel::requestPassword,
                        secondaryLabel = "Back to library",
                        onSecondary = onBack,
                    )
                    else -> ReaderContent(state = state, viewModel = viewModel, onViewportChanged = { viewportSize = it })
                }
            }
        }
    }

    if (jumpDialog && state.pageCount > 0) {
        JumpToPageDialog(
            pageCount = state.pageCount,
            currentPage = state.currentPage,
            onGo = { page ->
                jumpDialog = false
                viewModel.goToPage(page)
            },
            onDismiss = { jumpDialog = false },
        )
    }
    if (state.passwordPrompt) {
        PasswordDialog(
            error = state.passwordError,
            onSubmit = viewModel::submitPassword,
            onDismiss = viewModel::dismissPasswordPrompt,
        )
    }
    if (state.searchOpen) {
        SearchSheet(
            state = state,
            viewModel = viewModel,
            onOpenPage = { page ->
                viewModel.closeSearchSheet()
                viewModel.goToPage(page)
            },
        )
    }
    if (state.navigateOpen) {
        NavigateSheet(
            state = state,
            viewModel = viewModel,
            onOpenPage = { page ->
                viewModel.closeNavigateSheet()
                viewModel.goToPage(page)
            },
        )
    }
    if (exportDialog && state.pageCount > 0) {
        ExportPdfDialog(
            state = state,
            onDismiss = { exportDialog = false },
            onSaveToDevice = { options ->
                exportDialog = false
                pendingExport = options
                exportSaver.launch(suggestedExportName(state.document?.title))
            },
            onShare = { options ->
                exportDialog = false
                viewModel.startExport(destination = null, share = true, options = options)
            },
        )
    }
    if (state.exporting) {
        ExportProgressDialog(state = state, onCancel = viewModel::cancelExport)
    }
}

private fun shareExportedPdf(context: Context, file: File) {
    runCatching {
        if (!file.isFile) throw IllegalStateException("missing export")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share exported PDF"))
    }.onFailure {
        Toast.makeText(context, "No app is available to share the exported PDF.", Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun ReaderContent(
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    onViewportChanged: (IntSize) -> Unit,
) {
    when (state.mode) {
        ReadingMode.PAGED -> PagedReaderContent(
            state = state,
            viewModel = viewModel,
            onViewportChanged = onViewportChanged,
            modifier = Modifier.fillMaxSize(),
        )
        ReadingMode.VERTICAL -> ContinuousReaderContent(
            state = state,
            viewModel = viewModel,
            horizontal = false,
            onViewportChanged = onViewportChanged,
            modifier = Modifier.fillMaxSize(),
        )
        ReadingMode.HORIZONTAL -> ContinuousReaderContent(
            state = state,
            viewModel = viewModel,
            horizontal = true,
            onViewportChanged = onViewportChanged,
            modifier = Modifier.fillMaxSize(),
        )
        ReadingMode.OVERVIEW -> OverviewContent(
            state = state,
            viewModel = viewModel,
            onViewportChanged = onViewportChanged,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ReaderStateMessage(
    title: String,
    body: String = "",
    loading: Boolean = false,
    icon: ImageVector? = null,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (loading) {
            CircularProgressIndicator()
            Spacer(Modifier.height(16.dp))
        } else if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(52.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(12.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        if (body.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (primaryLabel != null && onPrimary != null) {
            Spacer(Modifier.height(18.dp))
            Button(onClick = onPrimary) { Text(primaryLabel) }
        }
        if (secondaryLabel != null && onSecondary != null) {
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onSecondary) { Text(secondaryLabel) }
        }
    }
}

/** Reading or streaming view with minimal controls and a clear exit. */
@Composable
private fun PresentationContent(
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    onViewportChanged: (IntSize) -> Unit,
    onExit: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0D0E))
            .safeDrawingPadding(),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(top = 52.dp, bottom = 60.dp),
        ) {
            ReaderContent(state = state, viewModel = viewModel, onViewportChanged = onViewportChanged)
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(onClick = onExit) {
                Icon(Icons.Filled.Close, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Exit presentation")
            }
            Spacer(Modifier.weight(1f))
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.62f),
            ) {
                Text(
                    "Page ${state.currentPage + 1} of ${state.pageCount}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.62f)) {
                IconButton(onClick = viewModel::previousPage, enabled = state.currentPage > 0) {
                    Icon(
                        Icons.Filled.ChevronLeft,
                        contentDescription = "Previous page",
                        tint = if (state.currentPage > 0) Color.White else Color.White.copy(alpha = 0.35f),
                    )
                }
            }
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.62f)) {
                IconButton(onClick = viewModel::nextPage, enabled = state.currentPage < state.pageCount - 1) {
                    Icon(
                        Icons.Filled.ChevronRight,
                        contentDescription = "Next page",
                        tint = if (state.currentPage < state.pageCount - 1) Color.White else Color.White.copy(alpha = 0.35f),
                    )
                }
            }
        }
    }
}
