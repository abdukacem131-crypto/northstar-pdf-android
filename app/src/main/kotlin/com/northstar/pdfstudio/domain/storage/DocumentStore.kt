package com.northstar.pdfstudio.domain.storage

import android.net.Uri
import java.io.File

data class StoredPdf(
    val storedFileName: String,
    val sizeBytes: Long,
    val displayName: String,
)

class StorageFullException(val requiredBytes: Long, val freeBytes: Long) :
    Exception("Not enough free storage.")

class InvalidPdfFileException(message: String) : Exception(message)

/**
 * Owns every file the app keeps. Callers pass opaque names; this layer never accepts a
 * user-supplied path for writing, which prevents path traversal.
 */
interface DocumentStore {
    /** Copies a PDF from a content:// or file:// URI into private storage and validates its header. */
    suspend fun importPdf(uri: Uri, documentId: String): StoredPdf

    fun pdfFile(storedFileName: String): File

    fun deletePdf(storedFileName: String)

    /** Stores an image/GIF for annotations. Returns the generated file name, or throws. */
    suspend fun importMedia(uri: Uri, documentId: String, mimeType: String?): String

    fun mediaFile(documentId: String, fileName: String): File?

    fun deleteDocumentFiles(documentId: String, storedFileName: String)

    /** Clears any abandoned import/export scratch files for one document id. */
    fun clearScratch() {}

    fun exportsDirectory(): File

    /** Copies a finished export to a document-provider URI chosen by the user. */
    suspend fun copyToUri(source: File, destination: Uri)

    fun freeBytesBlocking(): Long

    suspend fun freeBytes(): Long = freeBytesBlocking()
}
