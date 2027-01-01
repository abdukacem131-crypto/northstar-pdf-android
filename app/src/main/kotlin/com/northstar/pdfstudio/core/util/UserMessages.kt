package com.northstar.pdfstudio.core.util

import com.northstar.pdfstudio.domain.pdf.PdfOpenException
import com.northstar.pdfstudio.domain.storage.InvalidPdfFileException
import com.northstar.pdfstudio.domain.storage.StorageFullException
import java.io.FileNotFoundException

/** Maps technical failures to short, user-facing text. Never include passwords or file paths. */
fun Throwable.toUserMessage(): String = when (this) {
    is StorageFullException -> "Not enough free storage. Free some space and try again."
    is InvalidPdfFileException -> message ?: "This file cannot be imported."
    is PdfOpenException -> message ?: "This PDF could not be opened."
    is SecurityException -> "The app cannot read this file. Pick it again from the document picker."
    is FileNotFoundException -> "The file is no longer available. It may have moved or been deleted."
    else -> "Something went wrong. Please try again."
}
