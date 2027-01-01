package com.northstar.pdfstudio.data.repository

import com.northstar.pdfstudio.core.model.ClosedTab
import com.northstar.pdfstudio.core.model.Document
import com.northstar.pdfstudio.core.model.Folder
import com.northstar.pdfstudio.core.model.ReadingMode
import com.northstar.pdfstudio.data.db.ClosedTabEntity
import com.northstar.pdfstudio.data.db.DocumentEntity
import com.northstar.pdfstudio.data.db.FolderEntity

internal fun DocumentEntity.toModel(): Document = Document(
    id = id,
    title = title,
    originalFileName = originalFileName,
    storedFileName = storedFileName,
    pageCount = pageCount,
    sizeBytes = sizeBytes,
    addedAt = addedAt,
    lastOpenedAt = lastOpenedAt,
    folderId = folderId,
    isFavorite = isFavorite,
    isTrashed = isTrashed,
    trashedAt = trashedAt,
    lastPage = lastPage,
    lastZoom = lastZoom,
    lastMode = parseReadingMode(lastMode),
    isEncrypted = isEncrypted,
    splitDocumentId = splitDocumentId,
    splitRatio = splitRatio,
)

internal fun FolderEntity.toModel(): Folder = Folder(id = id, name = name, createdAt = createdAt)

internal fun ClosedTabEntity.toModel(): ClosedTab = ClosedTab(documentId = documentId, position = position, closedAt = closedAt)

internal fun parseReadingMode(raw: String?): ReadingMode? =
    raw?.let { runCatching { ReadingMode.valueOf(it) }.getOrNull() }
