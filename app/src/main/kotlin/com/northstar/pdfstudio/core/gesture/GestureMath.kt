package com.northstar.pdfstudio.core.gesture

import com.northstar.pdfstudio.core.model.GestureAction

data class Point2(val x: Float, val y: Float)

data class ZoomPanResult(
    val zoom: Float,
    val panX: Float,
    val panY: Float,
)

/** Pure gesture math so zoom/pan and tap decisions can be unit tested without a device. */
object GestureMath {

    /**
     * Keeps [focal] (viewport pixels) over the same page point while zoom changes and the
     * gesture also moves by [panDelta]. The page is centered when pan is zero.
     */
    fun zoomAroundFocal(
        oldZoom: Float,
        newZoom: Float,
        panX: Float,
        panY: Float,
        focalX: Float,
        focalY: Float,
        panDeltaX: Float,
        panDeltaY: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        pageBaseWidth: Float,
        pageBaseHeight: Float,
    ): ZoomPanResult {
        val safeOld = oldZoom.coerceAtLeast(0.001f)
        val z = newZoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val oldPageW = pageBaseWidth * safeOld
        val oldPageH = pageBaseHeight * safeOld
        val oldLeft = (viewportWidth - oldPageW) / 2f + panX
        val oldTop = (viewportHeight - oldPageH) / 2f + panY
        val baseX = (focalX - oldLeft) / safeOld
        val baseY = (focalY - oldTop) / safeOld
        val newLeft = focalX + panDeltaX - baseX * z
        val newTop = focalY + panDeltaY - baseY * z
        val newPageW = pageBaseWidth * z
        val newPageH = pageBaseHeight * z
        val centeredLeft = (viewportWidth - newPageW) / 2f
        val centeredTop = (viewportHeight - newPageH) / 2f
        return ZoomPanResult(z, newLeft - centeredLeft, newTop - centeredTop)
    }

    /**
     * Clamps pan to the part of the page that extends past the viewport. A page that fits
     * stays centered (pan 0), and a zoomed page can move until one of its edges meets the viewport.
     */
    fun clampPan(
        panX: Float,
        panY: Float,
        zoom: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        pageBaseWidth: Float,
        pageBaseHeight: Float,
    ): Pair<Float, Float> {
        val pageW = pageBaseWidth * zoom
        val pageH = pageBaseHeight * zoom
        val halfRangeX = ((pageW - viewportWidth) / 2f).coerceAtLeast(0f)
        val halfRangeY = ((pageH - viewportHeight) / 2f).coerceAtLeast(0f)
        return panX.coerceIn(-halfRangeX, halfRangeX) to panY.coerceIn(-halfRangeY, halfRangeY)
    }

    fun fitZoom(
        pageWidthPoints: Float,
        pageHeightPoints: Float,
        viewportWidth: Float,
        viewportHeight: Float,
    ): Float {
        if (pageWidthPoints <= 0f || pageHeightPoints <= 0f || viewportWidth <= 0f || viewportHeight <= 0f) return 1f
        return minOf(viewportWidth / pageWidthPoints, viewportHeight / pageHeightPoints)
    }

    fun isTap(pointerCount: Int, maxTravelPx: Float, durationMs: Long, touchSlop: Float): Boolean =
        pointerCount in 2..3 && maxTravelPx <= touchSlop * 2f && durationMs <= 350L

    fun actionForTap(pointerCount: Int, twoFinger: GestureAction, threeFinger: GestureAction): GestureAction = when (pointerCount) {
        2 -> twoFinger
        3 -> threeFinger
        else -> GestureAction.NONE
    }

    const val MIN_ZOOM = 0.5f
    const val MAX_ZOOM = 6f
}
