package com.northstar.pdfstudio.core.util

sealed interface PageSelection {
    /** Zero-based, sorted, distinct page indexes. */
    data class Valid(val pages: List<Int>) : PageSelection
    data class Invalid(val message: String) : PageSelection
}

/** Parses the page field of the export dialog, for example "1-3, 5, 9-". */
object PageRange {
    fun parse(spec: String, pageCount: Int): PageSelection {
        if (pageCount <= 0) return PageSelection.Invalid("Open the PDF first to choose pages.")
        val trimmed = spec.trim()
        if (trimmed.isEmpty() || trimmed.equals("all", ignoreCase = true)) {
            return PageSelection.Valid((0 until pageCount).toList())
        }
        if (trimmed.length > 2000) return PageSelection.Invalid("The page list is too long.")
        val pages = sortedSetOf<Int>()
        for (rawPart in trimmed.split(',', ';')) {
            val part = rawPart.trim()
            if (part.isEmpty()) continue
            val openEnded = part.endsWith("-")
            val body = if (openEnded) part.dropLast(1).trim() else part
            val bounds = body.split('-').map { it.trim() }
            val invalid = PageSelection.Invalid("Use page numbers like 1-3, 5. \"$part\" is not valid.")
            if (bounds.isEmpty() || bounds.size > 2 || bounds.any { it.isEmpty() || !it.all(Char::isDigit) }) return invalid
            val start = bounds[0].toIntOrNull() ?: return invalid
            val end = when {
                openEnded -> pageCount
                bounds.size == 2 -> bounds[1].toIntOrNull() ?: return invalid
                else -> start
            }
            if (start < 1 || end < 1 || start > pageCount || end > pageCount) {
                return PageSelection.Invalid("Pages must be between 1 and $pageCount.")
            }
            if (start > end) return PageSelection.Invalid("\"$part\" goes backwards. Write the smaller page first.")
            for (page in start..end) pages += page - 1
        }
        if (pages.isEmpty()) return PageSelection.Invalid("Type page numbers like 1-3, 5, or leave empty for all pages.")
        return PageSelection.Valid(pages.toList())
    }
}
