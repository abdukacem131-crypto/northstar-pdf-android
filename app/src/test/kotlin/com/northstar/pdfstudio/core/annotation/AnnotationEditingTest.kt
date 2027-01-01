package com.northstar.pdfstudio.core.annotation

import com.northstar.pdfstudio.core.model.AnnotationBounds
import com.northstar.pdfstudio.core.model.ImageAnnotation
import com.northstar.pdfstudio.core.model.PenKind
import com.northstar.pdfstudio.core.model.StrokeAnnotation
import com.northstar.pdfstudio.core.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnotationEditingTest {

    private fun stroke(id: String, vararg points: Pair<Float, Float>, width: Float = 4f) = StrokeAnnotation(
        id = id,
        pen = PenKind.BALLPOINT,
        width = width,
        points = points.map { StrokePoint(it.first, it.second) },
    )

    @Test
    fun `bounds include half stroke width`() {
        val bounds = AnnotationEditing.boundsOf(stroke("a", 10f to 10f, 20f to 30f))!!
        assertEquals(8f, bounds.left, 0.001f)
        assertEquals(8f, bounds.top, 0.001f)
        assertEquals(22f, bounds.right, 0.001f)
        assertEquals(32f, bounds.bottom, 0.001f)
    }

    @Test
    fun `translate moves both strokes and images`() {
        val moved = AnnotationEditing.translate(stroke("a", 1f to 2f, 3f to 4f), 5f, -1f) as StrokeAnnotation
        assertEquals(6f, moved.points[0].x, 0.001f)
        assertEquals(1f, moved.points[0].y, 0.001f)
        assertEquals(8f, moved.points[1].x, 0.001f)
        assertEquals(3f, moved.points[1].y, 0.001f)

        val image = ImageAnnotation(id = "img", x = 10f, y = 20f, width = 30f, height = 40f, fileName = "a.png", isGif = false)
        val movedImage = AnnotationEditing.translate(image, -5f, 7f) as ImageAnnotation
        assertEquals(5f, movedImage.x, 0.001f)
        assertEquals(27f, movedImage.y, 0.001f)
        assertEquals(30f, movedImage.width, 0.001f)
    }

    @Test
    fun `eraser removes only strokes near the point`() {
        val list = listOf(
            stroke("near", 10f to 10f, 30f to 10f),
            stroke("far", 200f to 200f, 220f to 220f),
            ImageAnnotation(id = "img", x = 10f, y = 10f, width = 50f, height = 50f, fileName = "a.png", isGif = false),
        )
        val result = AnnotationEditing.eraseStrokesNear(list, 20f, 14f, radius = 5f)
        assertFalse(result.any { it.id == "near" })
        assertTrue(result.any { it.id == "far" })
        assertTrue(result.any { it.id == "img" })
    }

    @Test
    fun `eraser uses the nearest segment of a polyline`() {
        val line = stroke("line", 0f to 0f, 100f to 0f, 100f to 100f, width = 2f)
        assertTrue(AnnotationEditing.strokeTouchesCircle(line, 50f, 3f, radius = 3f))
        assertFalse(AnnotationEditing.strokeTouchesCircle(line, 50f, 20f, radius = 3f))
        assertTrue(AnnotationEditing.strokeTouchesCircle(line, 97f, 50f, radius = 3f))
    }

    @Test
    fun `findAt returns the topmost annotation`() {
        val bottom = stroke("bottom", 0f to 0f, 100f to 100f)
        val top = ImageAnnotation(id = "top", x = 40f, y = 40f, width = 40f, height = 40f, fileName = "a.png", isGif = false)
        assertEquals("top", AnnotationEditing.findAt(listOf(bottom, top), 50f, 50f)?.id)
        assertNull(AnnotationEditing.findAt(listOf(bottom, top), 500f, 500f))
        assertEquals("bottom", AnnotationEditing.findAt(listOf(bottom, top), 5f, 5f)?.id)
    }

    @Test
    fun `selection can use intersection or full containment`() {
        val small = stroke("small", 10f to 10f, 20f to 20f)
        val large = stroke("large", 0f to 0f, 100f to 100f)
        val box = AnnotationBounds(5f, 5f, 30f, 30f)
        assertEquals(setOf("small", "large"), AnnotationEditing.selectWithin(listOf(small, large), box))
        assertEquals(setOf("small"), AnnotationEditing.selectWithin(listOf(small, large), box, requireFullContainment = true))
    }

    @Test
    fun `moving and duplicating a selection keeps other annotations unchanged`() {
        val list = listOf(stroke("a", 0f to 0f, 10f to 10f), stroke("b", 50f to 50f, 60f to 60f))
        val moved = AnnotationEditing.moveSelection(list, setOf("a"), 5f, 6f)
        assertEquals(5f, (moved[0] as StrokeAnnotation).points[0].x, 0.001f)
        assertEquals(50f, (moved[1] as StrokeAnnotation).points[0].x, 0.001f)

        var counter = 0
        val (duplicated, newIds) = AnnotationEditing.duplicateSelection(list, setOf("a"), offset = 10f) { "copy-${counter++}" }
        assertEquals(3, duplicated.size)
        assertEquals(setOf("copy-0"), newIds)
        val copy = duplicated.last() as StrokeAnnotation
        assertEquals("copy-0", copy.id)
        assertEquals(10f, copy.points[0].x, 0.001f)
        assertEquals(10f, copy.points[0].y, 0.001f)
    }
}
