package com.northstar.pdfstudio.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val ANNOTATION_SCHEMA_VERSION = 1

@Serializable
data class StrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1f,
)

@Serializable
enum class PenKind { FOUNTAIN, BALLPOINT, PENCIL, MARKER, HIGHLIGHTER }

/** Tools the reader can activate. Pen variants are selected with [PenKind]. */
enum class EditorTool { HAND, PEN, ERASER, SELECT }

/**
 * An annotation in PDF page space (points, origin at the top-left of the displayed page).
 * Adding a new subtype needs a new @SerialName and a bump of ANNOTATION_SCHEMA_VERSION
 * only if older readers would misinterpret the stored data.
 */
@Serializable
sealed interface Annotation {
    val id: String
    val opacity: Float
}

@Serializable
@SerialName("stroke")
data class StrokeAnnotation(
    override val id: String,
    override val opacity: Float = 1f,
    val pen: PenKind = PenKind.BALLPOINT,
    val colorArgb: Long = 0xFF111111,
    val width: Float = 2.5f,
    val points: List<StrokePoint>,
    /** Width factor per point, computed from pressure when the stroke was written. Empty for legacy data. */
    val widths: List<Float> = emptyList(),
) : Annotation

@Serializable
@SerialName("image")
data class ImageAnnotation(
    override val id: String,
    override val opacity: Float = 1f,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val fileName: String,
    val isGif: Boolean,
) : Annotation

@Serializable
data class PageAnnotationsPayload(
    val schemaVersion: Int = ANNOTATION_SCHEMA_VERSION,
    val annotations: List<Annotation> = emptyList(),
)

data class AnnotationBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    fun intersects(other: AnnotationBounds): Boolean =
        left <= other.right && right >= other.left && top <= other.bottom && bottom >= other.top

    fun contains(x: Float, y: Float): Boolean = x in left..right && y in top..bottom
}
