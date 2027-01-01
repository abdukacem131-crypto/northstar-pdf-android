package com.northstar.pdfstudio.core.annotation

import com.northstar.pdfstudio.core.model.PenKind
import com.northstar.pdfstudio.core.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokeProcessingTest {

    @Test
    fun `touch pressure acts as full pressure`() {
        assertEquals(1f, StrokeProcessing.pressureFactor(0f, 1f), 0.001f)
        assertEquals(1f, StrokeProcessing.pressureFactor(1f, 1f), 0.001f)
        assertEquals(0.5f, StrokeProcessing.pressureFactor(0.5f, 1f), 0.001f)
    }

    @Test
    fun `zero sensitivity ignores pressure`() {
        assertEquals(1f, StrokeProcessing.pressureFactor(0.1f, 0f), 0.001f)
        assertEquals(2f, StrokeProcessing.widthForSample(PenKind.BALLPOINT, 2f, 0.1f, 0f), 0.001f)
    }

    @Test
    fun `fountain pen is more pressure sensitive than ballpoint`() {
        val fountain = StrokeProcessing.widthForSample(PenKind.FOUNTAIN, 3f, 0.2f, 1f)
        val ballpoint = StrokeProcessing.widthForSample(PenKind.BALLPOINT, 3f, 0.2f, 1f)
        assertTrue(fountain < ballpoint)
        assertEquals(3f * 0.88f, StrokeProcessing.widthForSample(PenKind.MARKER, 3f, 0.2f, 1f), 0.001f)
        assertEquals(14f, StrokeProcessing.widthForSample(PenKind.HIGHLIGHTER, 14f, 0.2f, 1f), 0.001f)
    }

    @Test
    fun `highlighter is translucent`() {
        assertEquals(0.38f, StrokeProcessing.strokeAlpha(PenKind.HIGHLIGHTER, 1f), 0.001f)
        assertEquals(1f, StrokeProcessing.strokeAlpha(PenKind.BALLPOINT, 1f), 0.001f)
        assertEquals(0.5f, StrokeProcessing.strokeAlpha(PenKind.BALLPOINT, 0.5f), 0.001f)
    }

    @Test
    fun `stabilizer pulls a new point toward the last point`() {
        val previous = listOf(StrokePoint(0f, 0f, 1f))
        val next = StrokePoint(10f, 0f, 1f)
        val stable = StrokeProcessing.stabilize(previous, next, 0.5f)
        assertEquals(5f, stable.x, 0.001f)
        assertEquals(10f, StrokeProcessing.stabilize(previous, next, 0f).x, 0.001f)
        assertEquals(next, StrokeProcessing.stabilize(emptyList(), next, 0.8f))
    }

    @Test
    fun `append drops points closer than the minimum distance`() {
        val points = mutableListOf(StrokePoint(0f, 0f, 1f), StrokePoint(5f, 0f, 1f))
        StrokeProcessing.appendIfFarEnough(points, StrokePoint(5.1f, 0f, 1f))
        assertEquals(2, points.size)
        StrokeProcessing.appendIfFarEnough(points, StrokePoint(6f, 0f, 1f))
        assertEquals(3, points.size)
    }

    @Test
    fun `smoothing keeps endpoints and moves interior points toward neighbors`() {
        val points = listOf(StrokePoint(0f, 0f), StrokePoint(10f, 10f), StrokePoint(20f, 0f))
        val smoothed = StrokeProcessing.smooth(points, 1f)
        assertEquals(points.first(), smoothed.first())
        assertEquals(points.last(), smoothed.last())
        assertEquals(10f, smoothed[1].x, 0.001f)
        assertEquals(0f, smoothed[1].y, 0.001f)
        assertEquals(points, StrokeProcessing.smooth(points, 0f))
    }
}
