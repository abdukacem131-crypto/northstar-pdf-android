package com.northstar.pdfstudio.core.annotation

import com.northstar.pdfstudio.core.model.PenKind
import com.northstar.pdfstudio.core.model.StrokePoint
import com.northstar.pdfstudio.core.model.StrokeAnnotation
import kotlin.math.exp
import kotlin.math.hypot

/** Pure stroke helpers used by the drawing input loop and the renderer. */
object StrokeProcessing {

    const val MIN_POINT_DISTANCE = 0.35f

    /**
     * Applies an exponential moving average to incoming points. [stabilization] in 0..1:
     * 0 keeps raw input, higher values pull the cursor toward the previous smoothed point.
     */
    fun stabilize(previous: List<StrokePoint>, next: StrokePoint, stabilization: Float): StrokePoint {
        val last = previous.lastOrNull() ?: return next
        val k = stabilization.coerceIn(0f, 0.9f)
        if (k == 0f) return next
        return next.copy(
            x = last.x + (next.x - last.x) * (1f - k),
            y = last.y + (next.y - last.y) * (1f - k),
        )
    }

    /** Drops points that are too close to the previous point so strokes stay light in storage. */
    fun appendIfFarEnough(points: MutableList<StrokePoint>, point: StrokePoint) {
        val last = points.lastOrNull()
        if (last == null || hypot(point.x - last.x, point.y - last.y) >= MIN_POINT_DISTANCE || points.size < 2) {
            points += point
        }
    }

    /**
     * Smooths a finished stroke by averaging each interior point with its neighbors.
     * End points stay fixed. A strength of 0 returns the input unchanged.
     */
    fun smooth(points: List<StrokePoint>, strength: Float): List<StrokePoint> {
        val k = strength.coerceIn(0f, 1f)
        if (k == 0f || points.size < 3) return points
        val out = ArrayList<StrokePoint>(points.size)
        out += points.first()
        for (i in 1 until points.size - 1) {
            val prev = points[i - 1]
            val cur = points[i]
            val next = points[i + 1]
            out += cur.copy(
                x = cur.x + ((prev.x + next.x) / 2f - cur.x) * k,
                y = cur.y + ((prev.y + next.y) / 2f - cur.y) * k,
                pressure = cur.pressure + ((prev.pressure + next.pressure) / 2f - cur.pressure) * (k * 0.5f),
            )
        }
        out += points.last()
        return out
    }

    /** Pressure factor in 0..1 for a pointer pressure value. Touch and unknown pressure act as 1. */
    fun pressureFactor(pressure: Float, sensitivity: Float): Float {
        val p = if (pressure <= 0f) 1f else pressure.coerceIn(0f, 1f)
        return 1f - sensitivity.coerceIn(0f, 1f) * (1f - p)
    }

    /** Width in page points for one sample of a stroke. */
    fun widthForSample(pen: PenKind, baseWidth: Float, pressure: Float, sensitivity: Float): Float {
        val factor = pressureFactor(pressure, sensitivity)
        return when (pen) {
            PenKind.FOUNTAIN -> baseWidth * (0.25f + 0.75f * factor)
            PenKind.BALLPOINT -> baseWidth * (0.55f + 0.45f * factor)
            PenKind.PENCIL -> baseWidth * (0.6f + 0.35f * factor)
            PenKind.MARKER -> baseWidth * (0.85f + 0.15f * factor)
            PenKind.HIGHLIGHTER -> baseWidth
        }
    }

    /** Highlighter and marker strokes sit under the pen ink of the same page. */
    fun strokeAlpha(pen: PenKind, opacity: Float): Float = when (pen) {
        PenKind.HIGHLIGHTER -> (opacity.coerceIn(0f, 1f) * 0.38f)
        PenKind.PENCIL -> (opacity.coerceIn(0f, 1f) * 0.85f)
        else -> opacity.coerceIn(0f, 1f)
    }

    fun buildStroke(
        id: String,
        pen: PenKind,
        colorArgb: Long,
        width: Float,
        opacity: Float,
        points: List<StrokePoint>,
        smoothing: Float,
    ): StrokeAnnotation = StrokeAnnotation(
        id = id,
        opacity = opacity,
        pen = pen,
        colorArgb = colorArgb,
        width = width,
        points = smooth(points, smoothing),
    )

    /** Fallback width multiplier for a Gaussian-like pressure curve; kept for tuning tests. */
    fun curve(pressure: Float, sharpness: Float = 2f): Float {
        val p = pressure.coerceIn(0f, 1f)
        return (1f - exp(-sharpness * p)) / (1f - exp(-sharpness))
    }
}
