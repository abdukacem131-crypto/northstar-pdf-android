package com.northstar.pdfstudio.ui.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.northstar.pdfstudio.core.annotation.AnnotationEditing
import com.northstar.pdfstudio.core.annotation.StrokeProcessing
import com.northstar.pdfstudio.core.model.Annotation
import com.northstar.pdfstudio.core.model.ImageAnnotation
import com.northstar.pdfstudio.core.model.PenKind
import com.northstar.pdfstudio.core.model.StrokeAnnotation
import com.northstar.pdfstudio.core.model.StrokePoint
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

data class DraftStroke(
    val pen: PenKind,
    val colorArgb: Long,
    val width: Float,
    val points: List<StrokePoint>,
)

/** Draws every visible stroke on a page in PDF page points scaled by [scale] (pixels per point). */
fun DrawScope.drawStrokes(
    annotations: List<Annotation>,
    selectedIds: Set<String>,
    scale: Float,
    selectionColor: Color,
    selectionStrokePx: Float,
    draft: DraftStroke?,
    pressureSensitivity: Float = 0.7f,
) {
    for (annotation in annotations) {
        if (annotation is StrokeAnnotation) {
            drawSingleStroke(
                points = annotation.points,
                widths = annotation.widths,
                pen = annotation.pen,
                color = Color(annotation.colorArgb.toInt()).copy(alpha = StrokeProcessing.strokeAlpha(annotation.pen, annotation.opacity)),
                baseWidth = annotation.width,
                scale = scale,
            )
        }
    }
    if (draft != null) {
        val widths = draft.points.map { StrokeProcessing.widthForSample(draft.pen, 1f, it.pressure, pressureSensitivity) }
        drawSingleStroke(
            points = draft.points,
            widths = widths,
            pen = draft.pen,
            color = Color(draft.colorArgb.toInt()).copy(alpha = StrokeProcessing.strokeAlpha(draft.pen, 1f)),
            baseWidth = draft.width,
            scale = scale,
        )
    }
    if (selectedIds.isNotEmpty()) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        for (annotation in annotations) {
            if (annotation.id !in selectedIds) continue
            val bounds = AnnotationEditing.boundsOf(annotation) ?: continue
            val left = bounds.left * scale
            val top = bounds.top * scale
            drawRect(
                color = selectionColor,
                topLeft = Offset(left, top),
                size = Size(max(1f, bounds.width * scale), max(1f, bounds.height * scale)),
                style = Stroke(width = selectionStrokePx, pathEffect = dash),
            )
        }
    }
}

private fun DrawScope.drawSingleStroke(
    points: List<StrokePoint>,
    widths: List<Float>,
    pen: PenKind,
    color: Color,
    baseWidth: Float,
    scale: Float,
) {
    if (points.isEmpty()) return
    if (points.size == 1) {
        drawCircle(
            color = color,
            radius = max(0.8f, baseWidth * scale * (widths.firstOrNull() ?: 1f) / 2f),
            center = Offset(points[0].x * scale, points[0].y * scale),
        )
        return
    }
    val constantWidth = pen == PenKind.HIGHLIGHTER || pen == PenKind.MARKER || widths.isEmpty()
    if (constantWidth) {
        val path = Path()
        var px = points[0].x * scale
        var py = points[0].y * scale
        path.moveTo(px, py)
        for (i in 1 until points.size) {
            val cx = points[i].x * scale
            val cy = points[i].y * scale
            val midX = (px + cx) / 2f
            val midY = (py + cy) / 2f
            path.quadraticBezierTo(px, py, midX, midY)
            px = cx
            py = cy
        }
        path.lineTo(px, py)
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = max(0.8f, baseWidth * scale),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    } else {
        var prev = Offset(points[0].x * scale, points[0].y * scale)
        var prevWidth = baseWidth * (widths.getOrNull(0) ?: 1f) * scale
        for (i in 1 until points.size) {
            val cur = Offset(points[i].x * scale, points[i].y * scale)
            val curWidth = baseWidth * (widths.getOrNull(i) ?: 1f) * scale
            drawLine(
                color = color,
                start = prev,
                end = cur,
                strokeWidth = max(0.8f, (prevWidth + curWidth) / 2f),
                cap = StrokeCap.Round,
            )
            prev = cur
            prevWidth = curWidth
        }
    }
}

/**
 * Compose overlay for one page: strokes are drawn on a Canvas, image and GIF annotations use
 * Coil so GIFs animate inside the app. Exported PDFs use a static first frame instead.
 */
@Composable
fun AnnotationOverlay(
    annotations: List<Annotation>,
    selectedIds: Set<String>,
    draft: DraftStroke?,
    pageDisplayWidthPx: Float,
    pageWidthPoints: Float,
    mediaFile: (String) -> File?,
    selectionColor: Color,
    pressureSensitivity: Float,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val scale = if (pageWidthPoints > 0f) pageDisplayWidthPx / pageWidthPoints else 1f
    val selectionStrokePx = with(density) { 1.5.dp.toPx() }
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            drawStrokes(
                annotations = annotations,
                selectedIds = selectedIds,
                scale = scale,
                selectionColor = selectionColor,
                selectionStrokePx = selectionStrokePx,
                draft = draft,
                pressureSensitivity = pressureSensitivity,
            )
        }
        for (annotation in annotations) {
            if (annotation !is ImageAnnotation) continue
            val file = mediaFile(annotation.fileName) ?: continue
            val widthDp = with(density) { (annotation.width * scale).toDp() }
            val heightDp = with(density) { (annotation.height * scale).toDp() }
            val imageModifier = Modifier
                .offset { IntOffset((annotation.x * scale).roundToInt(), (annotation.y * scale).roundToInt()) }
                .size(widthDp, heightDp)
                .then(
                    if (annotation.id in selectedIds) {
                        Modifier.border(2.dp, selectionColor, RoundedCornerShape(4.dp))
                    } else {
                        Modifier
                    },
                )
            AsyncImage(
                model = file,
                contentDescription = if (annotation.isGif) "Animated GIF on the page" else "Image on the page",
                contentScale = ContentScale.FillBounds,
                modifier = imageModifier,
            )
        }
    }
}
