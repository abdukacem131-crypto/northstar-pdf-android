package com.northstar.pdfstudio.ui.reader

import androidx.compose.ui.geometry.Offset
import com.northstar.pdfstudio.core.annotation.StrokeProcessing
import com.northstar.pdfstudio.core.gesture.GestureMath
import com.northstar.pdfstudio.core.model.PdfPageInfo
import com.northstar.pdfstudio.core.model.StrokeAnnotation
import com.northstar.pdfstudio.core.model.StrokePoint
import java.util.UUID

/**
 * Builds the pointer configuration shared by the paged and continuous page views.
 * Geometry that changes during a gesture (pan, zoom) is read through [screenToPage] and
 * [onPan]/[onTransform], which the caller rebuilds with fresh values.
 */
internal fun buildPageGestureConfig(
    state: ReaderUiState,
    pageIndex: Int,
    viewModel: ReaderViewModel,
    info: PdfPageInfo,
    scalePxPerPoint: Float,
    tracker: StylusTracker,
    paged: Boolean,
    eraserRadiusPx: Float,
    screenToPage: (Offset) -> Offset,
    onPan: (Offset) -> Unit,
    onTransform: (Offset, Offset, Float, Int) -> Unit,
    getDraft: () -> DraftStroke?,
    setDraft: (DraftStroke?) -> Unit,
): PageGestureConfig {
    val settings = state.settings
    val eraseRadiusPage = if (scalePxPerPoint > 0f) eraserRadiusPx / scalePxPerPoint else 8f

    val onDrawStart: (Offset, Float) -> Unit = { pt, pressure ->
        setDraft(
            DraftStroke(
                pen = state.pen,
                colorArgb = state.colorArgb,
                width = state.strokeWidth,
                points = listOf(StrokePoint(pt.x, pt.y, pressure.coerceIn(0f, 1f))),
            ),
        )
    }
    val onDrawMove: (Offset, Float) -> Unit = { pt, pressure ->
        val current = getDraft()
        if (current != null) {
            val next = StrokePoint(pt.x, pt.y, pressure.coerceIn(0f, 1f))
            val points = current.points.toMutableList()
            val stabilized = StrokeProcessing.stabilize(points, next, settings.strokeSmoothing * 0.6f)
            StrokeProcessing.appendIfFarEnough(points, stabilized)
            if (points.size != current.points.size) setDraft(current.copy(points = points))
        }
    }
    val onDrawEnd: () -> Unit = {
        val current = getDraft()
        setDraft(null)
        if (current != null && current.points.isNotEmpty()) {
            val smoothed = StrokeProcessing.smooth(current.points, settings.strokeSmoothing)
            viewModel.commitStroke(
                StrokeAnnotation(
                    id = UUID.randomUUID().toString(),
                    pen = current.pen,
                    colorArgb = current.colorArgb,
                    width = current.width,
                    points = smoothed,
                ),
            )
        }
    }
    val onDrawCancel: () -> Unit = { setDraft(null) }
    val onEraseStart: (Offset) -> Unit = { pt ->
        viewModel.beginEraseGesture()
        viewModel.eraseAt(pt.x, pt.y, eraseRadiusPage)
    }
    val onEraseMove: (Offset) -> Unit = { pt -> viewModel.eraseAt(pt.x, pt.y, eraseRadiusPage) }
    val onEraseEnd: () -> Unit = { viewModel.endEraseGesture() }

    return PageGestureConfig(
        tool = state.tool,
        settings = settings,
        paged = paged,
        tracker = tracker,
        screenToPage = screenToPage,
        onPan = onPan,
        onTransform = onTransform,
        onMultiFingerTap = { count ->
            val action = GestureMath.actionForTap(count, settings.twoFingerTap, settings.threeFingerTap)
            viewModel.applyGestureAction(action)
        },
        onDrawStart = onDrawStart,
        onDrawMove = onDrawMove,
        onDrawEnd = onDrawEnd,
        onDrawCancel = onDrawCancel,
        onEraseStart = onEraseStart,
        onEraseMove = onEraseMove,
        onEraseEnd = onEraseEnd,
        onSelectTap = { pt -> viewModel.selectAt(pageIndex, pt.x, pt.y) },
        onSelectDragStart = { viewModel.beginMoveSelection() },
        onSelectDrag = { delta -> viewModel.moveSelectionBy(delta.x, delta.y) },
        onSelectDragEnd = { viewModel.endMoveSelection() },
    )
}
