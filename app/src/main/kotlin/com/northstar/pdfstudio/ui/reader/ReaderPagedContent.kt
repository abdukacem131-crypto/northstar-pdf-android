package com.northstar.pdfstudio.ui.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.northstar.pdfstudio.core.gesture.GestureMath
import com.northstar.pdfstudio.core.model.PdfPageInfo
import kotlin.math.roundToInt

/**
 * Single-page reading view with fit-to-page zoom, focal-point pinch zoom, panning and the
 * shared drawing input handler.
 */
@Composable
fun PagedReaderContent(
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    onViewportChanged: (IntSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    val page = state.currentPage
    val generation = state.generation
    var info by remember(page, generation, state.pageCount) { mutableStateOf<PdfPageInfo?>(null) }
    LaunchedEffect(page, generation, state.pageCount) { info = viewModel.pageInfo(page) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val tracker = remember { StylusTracker() }
    val density = LocalDensity.current
    val eraserRadiusPx = with(density) { 14.dp.toPx() }
    val selectionColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLow

    Box(
        modifier
            .fillMaxSize()
            .onSizeChanged {
                viewport = it
                onViewportChanged(it)
            }
            .clipToBounds()
            .background(surfaceColor),
    ) {
        val currentInfo = info
        if (currentInfo == null || viewport.width <= 0 || viewport.height <= 0 || state.pageCount <= 0) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
        } else {
            PagedPageBody(
                state = state,
                viewModel = viewModel,
                page = page,
                generation = generation,
                info = currentInfo,
                viewport = viewport,
                tracker = tracker,
                eraserRadiusPx = eraserRadiusPx,
                selectionColor = selectionColor,
            )
        }
    }
}

@Composable
private fun PagedPageBody(
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    page: Int,
    generation: Int,
    info: PdfPageInfo,
    viewport: IntSize,
    tracker: StylusTracker,
    eraserRadiusPx: Float,
    selectionColor: Color,
) {
    val density = LocalDensity.current
    val fitScale = GestureMath.fitZoom(
        info.displayWidthPoints,
        info.displayHeightPoints,
        viewport.width.toFloat(),
        viewport.height.toFloat(),
    )
    val baseW = info.displayWidthPoints * fitScale
    val baseH = info.displayHeightPoints * fitScale

    val zoomState = remember(page, generation) { mutableStateOf(state.zoom) }
    LaunchedEffect(state.zoom) {
        if (zoomState.value != state.zoom) zoomState.value = state.zoom
    }
    val zoom = zoomState.value
    val panState = remember(page, generation) { mutableStateOf(Offset.Zero) }
    val pan = panState.value

    LaunchedEffect(zoom, viewport, page, generation) {
        val (cx, cy) = GestureMath.clampPan(
            panState.value.x, panState.value.y, zoom,
            viewport.width.toFloat(), viewport.height.toFloat(), baseW, baseH,
        )
        if (cx != panState.value.x || cy != panState.value.y) panState.value = Offset(cx, cy)
    }

    val displayW = baseW * zoom
    val displayH = baseH * zoom
    val left = (viewport.width - displayW) / 2f + pan.x
    val top = (viewport.height - displayH) / 2f + pan.y
    val pxPerPoint = if (info.displayWidthPoints > 0f) displayW / info.displayWidthPoints else 1f
    val bucket = remember(displayW) { ReaderViewModel.bucketWidth(displayW.roundToInt()) }
    var bitmap by remember(page, generation, bucket) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(page, generation, bucket) { bitmap = viewModel.renderPage(page, bucket) }
    var draft by remember(page, generation) { mutableStateOf<DraftStroke?>(null) }

    val config = buildPageGestureConfig(
        state = state,
        pageIndex = page,
        viewModel = viewModel,
        info = info,
        scalePxPerPoint = pxPerPoint,
        tracker = tracker,
        paged = true,
        eraserRadiusPx = eraserRadiusPx,
        screenToPage = { pos ->
            val currentPan = panState.value
            val currentZoom = zoomState.value
            val l = (viewport.width - baseW * currentZoom) / 2f + currentPan.x
            val t = (viewport.height - baseH * currentZoom) / 2f + currentPan.y
            val scale = if (info.displayWidthPoints > 0f) (baseW * currentZoom) / info.displayWidthPoints else 1f
            Offset((pos.x - l) / scale, (pos.y - t) / scale)
        },
        onPan = { delta ->
            val moved = panState.value + delta
            val (cx, cy) = GestureMath.clampPan(
                moved.x, moved.y, zoomState.value,
                viewport.width.toFloat(), viewport.height.toFloat(), baseW, baseH,
            )
            panState.value = Offset(cx, cy)
        },
        onTransform = { centroid, panDelta, zoomChange, _ ->
            val oldZoom = zoomState.value
            val requested = (oldZoom * zoomChange).coerceIn(ReaderViewModel.MIN_ZOOM, ReaderViewModel.MAX_ZOOM)
            val result = GestureMath.zoomAroundFocal(
                oldZoom = oldZoom,
                newZoom = requested,
                panX = panState.value.x,
                panY = panState.value.y,
                focalX = centroid.x,
                focalY = centroid.y,
                panDeltaX = panDelta.x,
                panDeltaY = panDelta.y,
                viewportWidth = viewport.width.toFloat(),
                viewportHeight = viewport.height.toFloat(),
                pageBaseWidth = baseW,
                pageBaseHeight = baseH,
            )
            val (cx, cy) = GestureMath.clampPan(
                result.panX, result.panY, result.zoom,
                viewport.width.toFloat(), viewport.height.toFloat(), baseW, baseH,
            )
            panState.value = Offset(cx, cy)
            if (result.zoom != oldZoom) {
                zoomState.value = result.zoom
                viewModel.setZoom(result.zoom)
            }
        },
        getDraft = { draft },
        setDraft = { draft = it },
    )
    val latestConfig by rememberUpdatedState(config)
    val widthDp = with(density) { displayW.toDp() }
    val heightDp = with(density) { displayH.toDp() }

    Box(
        Modifier
            .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
            .size(widthDp, heightDp)
            .background(Color.White)
            .pointerInput(page, generation, info) {
                detectPageGestures { latestConfig }
            },
    ) {
        val currentBitmap = bitmap
        if (currentBitmap != null) {
            Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = "Page ${page + 1} of ${state.pageCount}",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        AnnotationOverlay(
            annotations = state.annotations[page].orEmpty(),
            selectedIds = state.selectedIds,
            draft = draft,
            pageDisplayWidthPx = displayW,
            pageWidthPoints = info.displayWidthPoints,
            mediaFile = viewModel::mediaFile,
            selectionColor = selectionColor,
            pressureSensitivity = state.settings.pressureSensitivity,
            modifier = Modifier.matchParentSize(),
        )
    }
}
