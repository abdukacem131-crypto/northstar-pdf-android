package com.northstar.pdfstudio.ui.reader

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.northstar.pdfstudio.core.model.PdfPageInfo
import com.northstar.pdfstudio.core.model.ReadingMode
import kotlin.math.min

/** Small page preview used in the overview grid and the page picker sheet. */
@Composable
fun PageThumbnail(
    pageIndex: Int,
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    modifier: Modifier = Modifier,
    targetWidthPx: Int = 220,
) {
    val generation = state.generation
    var bitmap by remember(pageIndex, generation, targetWidthPx) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(pageIndex, generation, targetWidthPx) { bitmap = viewModel.renderPage(pageIndex, targetWidthPx) }
    var info by remember(pageIndex, generation) { mutableStateOf<PdfPageInfo?>(null) }
    LaunchedEffect(pageIndex, generation) { info = viewModel.pageInfo(pageIndex) }
    val annotations = state.annotations[pageIndex].orEmpty()
    val selectionColor = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val selectionStrokePx = with(density) { 1.dp.toPx() }

    Box(modifier.background(Color.White), contentAlignment = Alignment.Center) {
        val currentBitmap = bitmap
        if (currentBitmap != null) {
            Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            val currentInfo = info
            if (currentInfo != null && annotations.isNotEmpty()) {
                Canvas(Modifier.fillMaxSize()) {
                    val scale = min(size.width / currentInfo.displayWidthPoints, size.height / currentInfo.displayHeightPoints)
                    val left = (size.width - currentInfo.displayWidthPoints * scale) / 2f
                    val top = (size.height - currentInfo.displayHeightPoints * scale) / 2f
                    translate(left, top) {
                        drawStrokes(
                            annotations = annotations,
                            selectedIds = emptySet(),
                            scale = scale,
                            selectionColor = selectionColor,
                            selectionStrokePx = selectionStrokePx,
                            draft = null,
                        )
                    }
                }
            }
        } else {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        }
    }
}

/** Multi-page overview. Tapping a page opens it in paged mode. */
@Composable
fun OverviewContent(
    state: ReaderUiState,
    viewModel: ReaderViewModel,
    onViewportChanged: (androidx.compose.ui.unit.IntSize) -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = state.pageCount
    if (count <= 0) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 118.dp),
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(count = count, key = { it }) { pageIndex ->
            val selected = pageIndex == state.currentPage
            var info by remember(pageIndex, state.generation) { mutableStateOf<PdfPageInfo?>(null) }
            LaunchedEffect(pageIndex, state.generation) { info = viewModel.pageInfo(pageIndex) }
            val aspect = remember(info) { info?.aspectRatio ?: 0.707f }
            Surface(
                onClick = {
                    viewModel.goToPage(pageIndex)
                    viewModel.setMode(ReadingMode.PAGED)
                },
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspect.coerceIn(0.3f, 3f))
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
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
                        text = "Page ${pageIndex + 1}",
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    )
                }
            }
        }
    }
}
