package com.northstar.pdfstudio.ui.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.northstar.pdfstudio.core.model.PdfPageInfo
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Vertical or horizontal continuous scrolling. Pages fit the cross axis; zooming is done in
 * paged mode so scroll position stays stable. Two fingers pan and scroll with momentum of drag.
 */
@Composable
fun ContinuousReaderContent(
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    horizontal: Boolean,
    onViewportChanged: (IntSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val count = state.pageCount
    val spacing = state.settings.pageSpacingDp.dp
    val padding = 8.dp
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLow

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(surfaceColor)
            .onSizeChanged(onViewportChanged)
            .clipToBounds(),
    ) {
        if (count <= 0) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
            return@BoxWithConstraints
        }
        val horizontalPaddingPx = with(density) { (padding * 2).toPx() }
        val initialPage = state.currentPage.coerceIn(0, count - 1)

        if (horizontal) {
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialPage)
            val scope = rememberCoroutineScope()
            LaunchedEffect(state.scrollNonce) {
                if (state.scrollNonce > 0) listState.scrollToItem(state.currentPage.coerceIn(0, count - 1))
            }
            LaunchedEffect(listState) {
                snapshotFlow { listState.firstVisibleItemIndex }.distinctUntilChanged().collect { viewModel.onVisiblePageChanged(it) }
            }
            val pageHeightPx = (constraints.maxHeight.toFloat() - horizontalPaddingPx).coerceAtLeast(64f)
            LazyRow(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(padding),
                horizontalArrangement = Arrangement.spacedBy(spacing),
            ) {
                items(count = count, key = { it }) { pageIndex ->
                    ContinuousPageItem(
                        state = state,
                        viewModel = viewModel,
                        pageIndex = pageIndex,
                        horizontal = true,
                        availableDimensionPx = pageHeightPx,
                        onScrollBy = { delta -> scope.launch { listState.scrollBy(delta.x) } },
                    )
                }
            }
        } else {
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialPage)
            val scope = rememberCoroutineScope()
            LaunchedEffect(state.scrollNonce) {
                if (state.scrollNonce > 0) listState.scrollToItem(state.currentPage.coerceIn(0, count - 1))
            }
            LaunchedEffect(listState) {
                snapshotFlow { listState.firstVisibleItemIndex }.distinctUntilChanged().collect { viewModel.onVisiblePageChanged(it) }
            }
            val pageWidthPx = (constraints.maxWidth.toFloat() - horizontalPaddingPx).coerceAtLeast(64f)
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(padding),
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                items(count = count, key = { it }) { pageIndex ->
                    ContinuousPageItem(
                        state = state,
                        viewModel = viewModel,
                        pageIndex = pageIndex,
                        horizontal = false,
                        availableDimensionPx = pageWidthPx,
                        onScrollBy = { delta -> scope.launch { listState.scrollBy(delta.y) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinuousPageItem(
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    pageIndex: Int,
    horizontal: Boolean,
    availableDimensionPx: Float,
    onScrollBy: (Offset) -> Unit,
) {
    val generation = state.generation
    var info by remember(pageIndex, generation) { mutableStateOf<PdfPageInfo?>(null) }
    LaunchedEffect(pageIndex, generation) { info = viewModel.pageInfo(pageIndex) }
    val density = LocalDensity.current
    val currentInfo = info
    if (currentInfo == null) {
        Box(
            modifier = if (horizontal) {
                Modifier.size(width = 220.dp, height = 300.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.707f)
            }.background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 2.5.dp)
        }
        return
    }

    val displayW: Float
    val displayH: Float
    if (horizontal) {
        displayH = availableDimensionPx
        displayW = displayH * currentInfo.aspectRatio
    } else {
        displayW = availableDimensionPx
        displayH = displayW / currentInfo.aspectRatio.coerceAtLeast(0.01f)
    }
    val widthDp = with(density) { displayW.toDp() }
    val heightDp = with(density) { displayH.toDp() }
    val bucket = remember(displayW) { ReaderViewModel.bucketWidth(displayW.toInt()) }
    var bitmap by remember(pageIndex, generation, bucket) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(pageIndex, generation, bucket) { bitmap = viewModel.renderPage(pageIndex, bucket) }
    val pxPerPoint = if (currentInfo.displayWidthPoints > 0f) displayW / currentInfo.displayWidthPoints else 1f
    val tracker = remember { StylusTracker() }
    val eraserRadiusPx = with(density) { 14.dp.toPx() }
    var draft by remember(pageIndex, generation) { mutableStateOf<DraftStroke?>(null) }
    val selectionColor = MaterialTheme.colorScheme.primary

    val config = buildPageGestureConfig(
        state = state,
        pageIndex = pageIndex,
        viewModel = viewModel,
        info = currentInfo,
        scalePxPerPoint = pxPerPoint,
        tracker = tracker,
        paged = false,
        eraserRadiusPx = eraserRadiusPx,
        screenToPage = { pos -> Offset(pos.x / pxPerPoint, pos.y / pxPerPoint) },
        onPan = { delta -> onScrollBy(delta) },
        onTransform = { _, panDelta, _, _ -> onScrollBy(panDelta) },
        getDraft = { draft },
        setDraft = { draft = it },
    )
    val latestConfig by rememberUpdatedState(config)

    Box(
        Modifier
            .size(widthDp, heightDp)
            .background(Color.White)
            .pointerInput(pageIndex, generation, currentInfo) {
                detectPageGestures { latestConfig }
            },
    ) {
        val currentBitmap = bitmap
        if (currentBitmap != null) {
            Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1} of ${state.pageCount}",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        AnnotationOverlay(
            annotations = state.annotations[pageIndex].orEmpty(),
            selectedIds = state.selectedIds,
            draft = draft,
            pageDisplayWidthPx = displayW,
            pageWidthPoints = currentInfo.displayWidthPoints,
            mediaFile = viewModel::mediaFile,
            selectionColor = selectionColor,
            pressureSensitivity = state.settings.pressureSensitivity,
            modifier = Modifier.matchParentSize(),
        )
    }
}
