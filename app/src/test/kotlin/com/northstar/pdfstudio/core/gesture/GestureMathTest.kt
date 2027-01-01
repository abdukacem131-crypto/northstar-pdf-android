package com.northstar.pdfstudio.core.gesture

import com.northstar.pdfstudio.core.model.GestureAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureMathTest {

    @Test
    fun `fit zoom fits both axes`() {
        assertEquals(2f, GestureMath.fitZoom(100f, 200f, 300f, 400f), 0.001f)
        assertEquals(0.5f, GestureMath.fitZoom(200f, 100f, 100f, 200f), 0.001f)
        assertEquals(1f, GestureMath.fitZoom(0f, 100f, 100f, 100f), 0.001f)
    }

    @Test
    fun `zoom around an off-center focal point keeps that page point under the fingers`() {
        val result = GestureMath.zoomAroundFocal(
            oldZoom = 1f,
            newZoom = 2f,
            panX = 0f,
            panY = 0f,
            focalX = 200f,
            focalY = 250f,
            panDeltaX = 0f,
            panDeltaY = 0f,
            viewportWidth = 300f,
            viewportHeight = 400f,
            pageBaseWidth = 100f,
            pageBaseHeight = 200f,
        )
        assertEquals(2f, result.zoom, 0.001f)
        assertEquals(-50f, result.panX, 0.001f)
        assertEquals(-50f, result.panY, 0.001f)

        // Page top-left on screen = centered + pan = (50 + -50, 0 + -50) = (0, -50).
        // The focal point (200, 250) maps back to the same page point as before zoom: (100, 150).
        val pageX = (200f - (50f + result.panX)) / 2f
        val pageY = (250f - (0f + result.panY)) / 2f
        assertEquals(100f, pageX, 0.001f)
        assertEquals(150f, pageY, 0.001f)
    }

    @Test
    fun `zoom is limited to safe bounds`() {
        val result = GestureMath.zoomAroundFocal(1f, 100f, 0f, 0f, 150f, 200f, 0f, 0f, 300f, 400f, 100f, 200f)
        assertEquals(GestureMath.MAX_ZOOM, result.zoom, 0.001f)
        val zoomedOut = GestureMath.zoomAroundFocal(1f, 0.01f, 0f, 0f, 150f, 200f, 0f, 0f, 300f, 400f, 100f, 200f)
        assertEquals(GestureMath.MIN_ZOOM, zoomedOut.zoom, 0.001f)
    }

    @Test
    fun `pan is locked to center when the page fits`() {
        val (x, y) = GestureMath.clampPan(80f, -40f, 1f, 300f, 400f, 100f, 200f)
        assertEquals(0f, x, 0.001f)
        assertEquals(0f, y, 0.001f)
    }

    @Test
    fun `pan is limited to the overflow when zoomed`() {
        // Page is 400x800 at zoom 4 in a 300x400 viewport: x overflow 100 total, y overflow 400.
        val (x, y) = GestureMath.clampPan(500f, 500f, 4f, 300f, 400f, 100f, 200f)
        assertEquals(50f, x, 0.001f)
        assertEquals(200f, y, 0.001f)
        val (minX, minY) = GestureMath.clampPan(-500f, -500f, 4f, 300f, 400f, 100f, 200f)
        assertEquals(-50f, minX, 0.001f)
        assertEquals(-200f, minY, 0.001f)
        // At zoom 2 the page fits horizontally and stays centered.
        val (fittedX, _) = GestureMath.clampPan(500f, 0f, 2f, 300f, 400f, 100f, 200f)
        assertEquals(0f, fittedX, 0.001f)
    }

    @Test
    fun `tap detection requires short still touches`() {
        assertTrue(GestureMath.isTap(2, 4f, 150L, 8f))
        assertTrue(GestureMath.isTap(3, 10f, 300L, 8f))
        assertFalse(GestureMath.isTap(1, 0f, 100L, 8f))
        assertFalse(GestureMath.isTap(2, 30f, 100L, 8f))
        assertFalse(GestureMath.isTap(2, 1f, 500L, 8f))
    }

    @Test
    fun `tap actions map by finger count without conflicts`() {
        assertEquals(GestureAction.UNDO, GestureMath.actionForTap(2, GestureAction.UNDO, GestureAction.REDO))
        assertEquals(GestureAction.REDO, GestureMath.actionForTap(3, GestureAction.UNDO, GestureAction.REDO))
        assertEquals(GestureAction.NONE, GestureMath.actionForTap(1, GestureAction.UNDO, GestureAction.REDO))
        assertEquals(GestureAction.NONE, GestureMath.actionForTap(4, GestureAction.UNDO, GestureAction.REDO))
    }
}
