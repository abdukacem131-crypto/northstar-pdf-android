package com.northstar.pdfstudio.core.annotation

import com.northstar.pdfstudio.core.model.Annotation
import com.northstar.pdfstudio.core.model.AnnotationBounds
import com.northstar.pdfstudio.core.model.ImageAnnotation
import com.northstar.pdfstudio.core.model.StrokeAnnotation
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Pure annotation operations. Kept free of Android/Compose types so they can be unit tested. */
object AnnotationEditing {

    fun boundsOf(annotation: Annotation): AnnotationBounds? = when (annotation) {
        is StrokeAnnotation -> {
            if (annotation.points.isEmpty()) null else {
                val pad = annotation.width / 2f
                var left = Float.MAX_VALUE
                var top = Float.MAX_VALUE
                var right = -Float.MAX_VALUE
                var bottom = -Float.MAX_VALUE
                for (p in annotation.points) {
                    left = min(left, p.x)
                    top = min(top, p.y)
                    right = max(right, p.x)
                    bottom = max(bottom, p.y)
                }
                AnnotationBounds(left - pad, top - pad, right + pad, bottom + pad)
            }
        }
        is ImageAnnotation -> AnnotationBounds(annotation.x, annotation.y, annotation.x + annotation.width, annotation.y + annotation.height)
    }

    fun translate(annotation: Annotation, dx: Float, dy: Float): Annotation = when (annotation) {
        is StrokeAnnotation -> annotation.copy(points = annotation.points.map { it.copy(x = it.x + dx, y = it.y + dy) })
        is ImageAnnotation -> annotation.copy(x = annotation.x + dx, y = annotation.y + dy)
    }

    /** Removes whole strokes that come within [radius] of the eraser point. Images are not erased. */
    fun eraseStrokesNear(
        annotations: List<Annotation>,
        x: Float,
        y: Float,
        radius: Float,
    ): List<Annotation> {
        if (annotations.isEmpty()) return annotations
        return annotations.filterNot { annotation ->
            annotation is StrokeAnnotation && strokeTouchesCircle(annotation, x, y, radius)
        }
    }

    fun strokeTouchesCircle(stroke: StrokeAnnotation, x: Float, y: Float, radius: Float): Boolean {
        val hitRadius = radius + stroke.width / 2f
        val points = stroke.points
        if (points.isEmpty()) return false
        if (points.size == 1) {
            return hypot(points[0].x - x, points[0].y - y) <= hitRadius
        }
        for (i in 0 until points.size - 1) {
            if (distanceToSegment(x, y, points[i].x, points[i].y, points[i + 1].x, points[i + 1].y) <= hitRadius) return true
        }
        return false
    }

    /** Topmost annotation whose bounds contain the point. */
    fun findAt(annotations: List<Annotation>, x: Float, y: Float, padding: Float = 0f): Annotation? {
        for (annotation in annotations.asReversed()) {
            val b = boundsOf(annotation) ?: continue
            if (AnnotationBounds(b.left - padding, b.top - padding, b.right + padding, b.bottom + padding).contains(x, y)) {
                return annotation
            }
        }
        return null
    }

    fun selectWithin(annotations: List<Annotation>, selection: AnnotationBounds, requireFullContainment: Boolean = false): Set<String> {
        val out = linkedSetOf<String>()
        for (annotation in annotations) {
            val b = boundsOf(annotation) ?: continue
            val hit = if (requireFullContainment) {
                selection.left <= b.left && selection.top <= b.top && selection.right >= b.right && selection.bottom >= b.bottom
            } else {
                selection.intersects(b)
            }
            if (hit) out += annotation.id
        }
        return out
    }

    fun moveSelection(annotations: List<Annotation>, selectedIds: Set<String>, dx: Float, dy: Float): List<Annotation> {
        if (selectedIds.isEmpty()) return annotations
        return annotations.map { if (it.id in selectedIds) translate(it, dx, dy) else it }
    }

    fun removeSelection(annotations: List<Annotation>, selectedIds: Set<String>): List<Annotation> =
        if (selectedIds.isEmpty()) annotations else annotations.filterNot { it.id in selectedIds }

    fun duplicateSelection(
        annotations: List<Annotation>,
        selectedIds: Set<String>,
        offset: Float,
        newId: () -> String,
    ): Pair<List<Annotation>, Set<String>> {
        if (selectedIds.isEmpty()) return annotations to emptySet()
        val copies = mutableListOf<Annotation>()
        val newIds = linkedSetOf<String>()
        for (annotation in annotations) {
            if (annotation.id !in selectedIds) continue
            val id = newId()
            newIds += id
            val moved = translate(annotation, offset, offset)
            copies += when (moved) {
                is StrokeAnnotation -> moved.copy(id = id)
                is ImageAnnotation -> moved.copy(id = id)
            }
        }
        return (annotations + copies) to newIds
    }

    private fun distanceToSegment(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared == 0f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * dx + (py - ay) * dy) / lengthSquared).coerceIn(0f, 1f)
        return hypot(px - (ax + t * dx), py - (ay + t * dy))
    }
}
