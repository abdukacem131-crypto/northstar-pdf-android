package com.northstar.pdfstudio.core.model

/** How the reader lays out pages. Stored by name in Room and DataStore. */
enum class ReadingMode { PAGED, VERTICAL, HORIZONTAL, OVERVIEW }

/** A PDF imported into the app's private storage. The original user file is never modified. */
data class Document(
    val id: String,
    val title: String,
    val originalFileName: String,
    val storedFileName: String,
    val pageCount: Int,
    val sizeBytes: Long,
    val addedAt: Long,
    val lastOpenedAt: Long?,
    val folderId: String?,
    val isFavorite: Boolean,
    val isTrashed: Boolean,
    val trashedAt: Long?,
    val lastPage: Int,
    val lastZoom: Float,
    val lastMode: ReadingMode?,
    val isEncrypted: Boolean,
    val splitDocumentId: String?,
    val splitRatio: Float,
)

data class Folder(
    val id: String,
    val name: String,
    val createdAt: Long,
)

/** Size and rotation of one PDF page, in PDF points (1/72 inch) after page rotation is applied. */
data class PdfPageInfo(
    val pageIndex: Int,
    val widthPoints: Float,
    val heightPoints: Float,
    val rotationDegrees: Int,
) {
    private val quarterTurned: Boolean get() = rotationDegrees % 180 != 0
    val displayWidthPoints: Float get() = if (quarterTurned) heightPoints else widthPoints
    val displayHeightPoints: Float get() = if (quarterTurned) widthPoints else heightPoints
    val aspectRatio: Float get() = if (displayHeightPoints > 0f) displayWidthPoints / displayHeightPoints else 1f
}

data class OutlineEntry(
    val title: String,
    val pageIndex: Int,
    val level: Int,
)

data class PdfInspection(
    val pageCount: Int,
    val firstPage: PdfPageInfo?,
    val documentTitle: String?,
    val outline: List<OutlineEntry>,
    val isEncrypted: Boolean,
)

data class SearchHit(
    val pageIndex: Int,
    val snippet: String,
)

/** A tab as shown in the reader. Position is stable until the user closes or reopens tabs. */
data class OpenTab(
    val documentId: String,
    val position: Int,
    val openedAt: Long,
    val document: Document,
)

data class ClosedTab(
    val documentId: String,
    val position: Int,
    val closedAt: Long,
)

data class Bookmark(
    val pageIndex: Int,
    val label: String,
)

enum class LibrarySort { RECENT, TITLE, ADDED, SIZE }
