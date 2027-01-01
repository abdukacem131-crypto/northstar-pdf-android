package com.northstar.pdfstudio.ui.reader

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import com.northstar.pdfstudio.core.model.AppSettings
import com.northstar.pdfstudio.core.model.EditorTool

/** Remembers the last stylus lift so palm rejection keeps working between gestures. */
class StylusTracker {
    private var lastStylusUpUptime: Long = Long.MIN_VALUE

    fun markStylusDown(uptimeMillis: Long) {
        lastStylusUpUptime = uptimeMillis
    }

    fun markStylusUp(uptimeMillis: Long) {
        lastStylusUpUptime = uptimeMillis
    }

    fun isRecent(nowUptimeMillis: Long): Boolean {
        if (lastStylusUpUptime == Long.MIN_VALUE) return false
        val delta = nowUptimeMillis - lastStylusUpUptime
        return delta in 0..PALM_WINDOW_MS
    }

    companion object {
        const val PALM_WINDOW_MS = 1200L
    }
}

/**
 * Callbacks and configuration for the page input handler. Lambdas receive PDF page points
 * (except pan/transform, which receive viewport pixels).
 */
data class PageGestureConfig(
    val tool: EditorTool,
    val settings: AppSettings,
    val paged: Boolean,
    val tracker: StylusTracker,
    /** Screen coordinates local to the page's pointer input area -> PDF page points. */
    val screenToPage: (Offset) -> Offset,
    /** Single-finger pan in viewport pixels (paged pan, or list scroll after a pinch). */
    val onPan: (Offset) -> Unit,
    val onTransform: (centroid: Offset, panDelta: Offset, zoomChange: Float, pointerCount: Int) -> Unit,
    val onMultiFingerTap: (Int) -> Unit,
    val onDrawStart: (Offset, Float) -> Unit,
    val onDrawMove: (Offset, Float) -> Unit,
    val onDrawEnd: () -> Unit,
    val onDrawCancel: () -> Unit,
    val onEraseStart: (Offset) -> Unit,
    val onEraseMove: (Offset) -> Unit,
    val onEraseEnd: () -> Unit,
    val onSelectTap: (Offset) -> Unit,
    val onSelectDragStart: () -> Unit,
    val onSelectDrag: (Offset) -> Unit,
    val onSelectDragEnd: () -> Unit,
)

private enum class InputMode { DRAW, SELECT, NAV, TRANSFORM, IGNORE }

/**
 * One unified pointer loop for drawing, erasing, selecting, pinch zoom and two/three-finger taps.
 *
 * Rules:
 *  - A stylus (or the stylus eraser button) draws when a drawing tool is active, regardless of
 *    [AppSettings.oneFingerWrites].
 *  - With palm rejection on, finger touches are ignored while a stylus is down or was just up.
 *  - With one-finger writing on, one finger draws; adding a second finger cancels the draft and
 *    turns the gesture into pan/zoom.
 *  - Movement under touch slop with 2 or 3 fingers and no long hold is reported as a tap shortcut.
 */
suspend fun PointerInputScope.detectPageGestures(configProvider: () -> PageGestureConfig) {
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val firstDown = awaitFirstDown(requireUnconsumed = false)
        var config = configProvider()
        val tool = config.tool
        val settings = config.settings
        val tracker = config.tracker

        fun isStylusType(type: PointerType): Boolean = type == PointerType.Stylus || type == PointerType.Eraser

        val pointerTypes = mutableMapOf<PointerId, PointerType>()
        val downPositions = mutableMapOf<PointerId, Offset>()
        pointerTypes[firstDown.id] = firstDown.type
        downPositions[firstDown.id] = firstDown.position

        var stylusSeen = isStylusType(firstDown.type)
        if (stylusSeen) tracker.markStylusDown(firstDown.uptimeMillis)
        val recentStylus = settings.palmRejection && (stylusSeen || tracker.isRecent(firstDown.uptimeMillis))
        val drawingTool = tool == EditorTool.PEN || tool == EditorTool.ERASER
        val eraserPointer = firstDown.type == PointerType.Eraser
        val touchStart = firstDown.type == PointerType.Touch

        var mode: InputMode = when {
            tool == EditorTool.SELECT -> if (touchStart || isStylusType(firstDown.type)) InputMode.SELECT else InputMode.NAV
            drawingTool && (stylusSeen || (settings.oneFingerWrites && !recentStylus)) -> InputMode.DRAW
            else -> InputMode.NAV
        }
        val drawingPointer: PointerId? = if (mode == InputMode.DRAW) firstDown.id else null
        val activeIsEraser = eraserPointer || tool == EditorTool.ERASER
        val activeIsStylus = isStylusType(firstDown.type)

        var selectStart = Offset.Zero
        var selectLast = Offset.Zero
        var selectDragging = false
        var maxPointers = 1
        var maxTravel = 0f
        var lastUptime = firstDown.uptimeMillis
        var prevCentroid: Offset? = null
        var prevDistance = 0f
        var prevPointerCount = 0

        when (mode) {
            InputMode.DRAW -> {
                val pagePoint = config.screenToPage(firstDown.position)
                if (activeIsEraser) config.onEraseStart(pagePoint) else config.onDrawStart(pagePoint, firstDown.pressure)
                firstDown.consume()
            }
            InputMode.SELECT -> {
                selectStart = firstDown.position
                selectLast = firstDown.position
            }
            else -> Unit
        }

        while (true) {
            val event = awaitPointerEvent()
            config = configProvider()
            val changes = event.changes
            for (change in changes) {
                if (pointerTypes[change.id] == null) pointerTypes[change.id] = change.type
                if (change.pressed && downPositions[change.id] == null) downPositions[change.id] = change.position
                if (isStylusType(change.type)) {
                    stylusSeen = true
                    if (change.pressed) tracker.markStylusDown(change.uptimeMillis)
                    else if (change.previousPressed) tracker.markStylusUp(change.uptimeMillis)
                }
                val down = downPositions[change.id]
                if (change.pressed && down != null) {
                    maxTravel = maxOf(maxTravel, (change.position - down).getDistance())
                }
            }
            lastUptime = changes.firstOrNull()?.uptimeMillis ?: lastUptime
            val pressed = changes.filter { it.pressed }
            maxPointers = maxOf(maxPointers, pressed.size)

            if (pressed.isEmpty()) {
                when (mode) {
                    InputMode.DRAW -> if (activeIsEraser) config.onEraseEnd() else config.onDrawEnd()
                    InputMode.SELECT -> {
                        if (selectDragging) config.onSelectDragEnd()
                        else config.onSelectTap(config.screenToPage(selectLast))
                    }
                    InputMode.NAV, InputMode.TRANSFORM -> {
                        val duration = lastUptime - firstDown.uptimeMillis
                        if (maxPointers in 2..3 && maxTravel <= touchSlop * 2f && duration <= 350L) {
                            config.onMultiFingerTap(maxPointers)
                        }
                    }
                    else -> Unit
                }
                break
            }

            when (mode) {
                InputMode.DRAW -> {
                    val active = changes.firstOrNull { it.id == drawingPointer }
                    if (active == null || !active.pressed) {
                        if (activeIsEraser) config.onEraseEnd() else config.onDrawEnd()
                        mode = InputMode.IGNORE
                    } else {
                        val pagePoint = config.screenToPage(active.position)
                        if (activeIsEraser) config.onEraseMove(pagePoint) else config.onDrawMove(pagePoint, active.pressure)
                        active.consume()
                        val others = pressed.filter { it.id != drawingPointer }
                        val intentionalOther = others.any { other ->
                            !(activeIsStylus && settings.palmRejection && other.type == PointerType.Touch)
                        }
                        if (intentionalOther) {
                            if (activeIsEraser) config.onEraseEnd() else config.onDrawCancel()
                            mode = InputMode.TRANSFORM
                            prevCentroid = null
                            prevDistance = 0f
                            prevPointerCount = 0
                            pressed.forEach { it.consume() }
                        }
                    }
                }

                InputMode.SELECT -> {
                    val active = changes.firstOrNull { it.id == firstDown.id }
                    val others = pressed.count { it.id != firstDown.id }
                    if (others >= 1) {
                        if (selectDragging) config.onSelectDragEnd()
                        selectDragging = false
                        mode = InputMode.TRANSFORM
                        prevCentroid = null
                        prevDistance = 0f
                        prevPointerCount = 0
                    } else if (active != null && active.pressed) {
                        if (!selectDragging && (active.position - selectStart).getDistance() > touchSlop) {
                            selectDragging = true
                            config.onSelectDragStart()
                        }
                        if (selectDragging) {
                            val startPage = config.screenToPage(selectLast)
                            val endPage = config.screenToPage(active.position)
                            config.onSelectDrag(Offset(endPage.x - startPage.x, endPage.y - startPage.y))
                            active.consume()
                        }
                        selectLast = active.position
                    }
                }

                InputMode.NAV, InputMode.TRANSFORM -> {
                    val stylusPressed = pressed.any { isStylusType(it.type) }
                    // With palm rejection on, stylus input takes priority and touch contacts are ignored.
                    val active = if (settings.palmRejection && stylusPressed) pressed.filter { isStylusType(it.type) } else pressed
                    if (active.size >= 2) {
                        val a = active[0].position
                        val b = active[1].position
                        val centroid = (a + b) / 2f
                        val distance = (a - b).getDistance()
                        val previous = prevCentroid
                        if (previous != null && prevPointerCount >= 2) {
                            val zoomChange = if (prevDistance > 0.01f && distance > 1f) (distance / prevDistance).coerceIn(0.5f, 2f) else 1f
                            config.onTransform(centroid, centroid - previous, zoomChange, maxPointers)
                        }
                        prevCentroid = centroid
                        prevDistance = distance
                        prevPointerCount = active.size
                        pressed.forEach { it.consume() }
                    } else {
                        val only = active.firstOrNull()
                        if (only != null) {
                            val pos = only.position
                            val previous = prevCentroid
                            if (prevPointerCount >= 2) {
                                // A finger just lifted after a pinch. Keep the remaining finger as a pan anchor.
                                prevCentroid = pos
                                prevDistance = 0f
                                prevPointerCount = 1
                                only.consume()
                            } else {
                                val delta = if (previous != null) pos - previous else Offset.Zero
                                if (mode == InputMode.NAV) {
                                    if (config.paged) {
                                        if (delta != Offset.Zero) config.onPan(delta)
                                        only.consume()
                                    }
                                    // Continuous lists handle one-finger scrolling themselves. Do not consume.
                                } else {
                                    if (delta != Offset.Zero) config.onPan(delta)
                                    only.consume()
                                }
                                prevCentroid = pos
                                prevPointerCount = 1
                            }
                        }
                    }
                }

                InputMode.IGNORE -> Unit
            }
        }
    }
}

/** Small value type used by the page overlay. */
typealias PagePoint = Offset
