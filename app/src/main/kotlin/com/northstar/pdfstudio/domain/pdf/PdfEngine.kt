package com.northstar.pdfstudio.domain.pdf

import android.graphics.Bitmap
import com.northstar.pdfstudio.core.model.OutlineEntry
import com.northstar.pdfstudio.core.model.PdfInspection
import com.northstar.pdfstudio.core.model.PdfPageInfo
import com.northstar.pdfstudio.core.model.SearchHit
import java.io.File

/** Errors that callers may show to the user. Messages never contain a password. */
sealed class PdfOpenException(message: String) : Exception(message) {
    class PasswordRequired : PdfOpenException("This PDF needs a password to open.")
    class WrongPassword : PdfOpenException("That password did not work. Check it and try again.")
    class InvalidFile(cause: Throwable? = null) :
        PdfOpenException("This file is not a valid PDF, or it is damaged.")
    class MissingFile : PdfOpenException("This PDF file is missing from app storage.")
    class Io(cause: Throwable? = null) : PdfOpenException("The PDF could not be read. Try again.")
    class NoPages : PdfOpenException("This PDF has no pages.")
}

/**
 * Entry point for PDF work. Real implementation: [com.northstar.pdfstudio.data.pdf.PdfBoxEngine].
 * The password is passed only to [open]/[inspect] for the current call and is never persisted.
 */
interface PdfEngine {
    suspend fun inspect(file: File, password: String? = null): PdfInspection

    suspend fun open(file: File, password: String? = null): PdfSession
}

/** One open PDF session. Close it when the reader session ends. */
interface PdfSession : AutoCloseable {
    val pageCount: Int
    val title: String?
    val isEncrypted: Boolean
    val outline: List<OutlineEntry>

    suspend fun pageInfo(pageIndex: Int): PdfPageInfo

    /**
     * Renders a page as a bitmap. [targetWidthPx] is a request, not a guarantee:
     * the implementation caps the size to protect memory.
     */
    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int, maxDimensionPx: Int = 2048): Bitmap

    suspend fun extractText(pageIndex: Int): String

    /** Searches all pages and reports progress as (pages done, total pages). Cancellable. */
    suspend fun search(query: String, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }): List<SearchHit>

    /**
     * Writes an export of this open session. Runs on the already decrypted document, so an
     * encrypted source never needs its password to be kept around for export.
     */
    suspend fun export(request: ExportRequest, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> })

    override fun close()
}
