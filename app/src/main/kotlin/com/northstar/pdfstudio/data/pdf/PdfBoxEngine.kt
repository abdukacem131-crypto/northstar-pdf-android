package com.northstar.pdfstudio.data.pdf

import android.graphics.Bitmap
import com.northstar.pdfstudio.core.model.OutlineEntry
import com.northstar.pdfstudio.core.model.PdfInspection
import com.northstar.pdfstudio.core.model.PdfPageInfo
import com.northstar.pdfstudio.core.model.SearchHit
import com.northstar.pdfstudio.domain.pdf.ExportRequest
import com.northstar.pdfstudio.domain.pdf.PdfEngine
import com.northstar.pdfstudio.domain.pdf.PdfOpenException
import com.northstar.pdfstudio.domain.pdf.PdfSession
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionGoTo
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Collections
import java.util.IdentityHashMap
import kotlin.math.min

/**
 * PDF engine backed by PdfBox-Android. PdfBox is also the decryption and text engine, so
 * password-protected files are rendered in memory and never written back as unencrypted copies.
 */
class PdfBoxEngine : PdfEngine {

    override suspend fun inspect(file: File, password: String?): PdfInspection = withContext(Dispatchers.IO) {
        loadPdf(file, password).use { doc ->
            val first = if (doc.numberOfPages > 0) pageInfoLocked(doc, 0) else null
            val title = runCatching { doc.documentInformation?.title }.getOrNull()?.takeIf { it.isNotBlank() }
            PdfInspection(
                pageCount = doc.numberOfPages,
                firstPage = first,
                documentTitle = title,
                outline = readOutline(doc),
                isEncrypted = doc.isEncrypted,
            )
        }
    }

    override suspend fun open(file: File, password: String?): PdfSession = withContext(Dispatchers.IO) {
        PdfBoxSession(loadPdf(file, password))
    }

    private fun loadPdf(file: File, password: String?): PDDocument {
        if (!file.isFile) throw PdfOpenException.MissingFile()
        return try {
            if (password == null) {
                try {
                    PDDocument.load(file)
                } catch (e: InvalidPasswordException) {
                    throw PdfOpenException.PasswordRequired()
                }
            } else {
                try {
                    PDDocument.load(file, password)
                } catch (e: InvalidPasswordException) {
                    throw PdfOpenException.WrongPassword()
                }
            }
        } catch (e: PdfOpenException) {
            throw e
        } catch (e: IOException) {
            throw PdfOpenException.InvalidFile(e)
        } catch (e: RuntimeException) {
            throw PdfOpenException.InvalidFile(e)
        }
    }
}

private class PdfBoxSession(private val document: PDDocument) : PdfSession {

    private val mutex = Mutex()
    private val renderer = PDFRenderer(document)

    override val pageCount: Int get() = document.numberOfPages

    override val title: String?
        get() = runCatching { document.documentInformation?.title }.getOrNull()?.takeIf { it.isNotBlank() }

    override val isEncrypted: Boolean get() = document.isEncrypted

    override val outline: List<OutlineEntry> by lazy { readOutline(document) }

    override suspend fun pageInfo(pageIndex: Int): PdfPageInfo = withContext(Dispatchers.Default) {
        mutex.withLock { pageInfoLocked(document, validPage(pageIndex)) }
    }

    override suspend fun renderPage(pageIndex: Int, targetWidthPx: Int, maxDimensionPx: Int): Bitmap =
        withContext(Dispatchers.Default) {
            mutex.withLock {
                val index = validPage(pageIndex)
                val info = pageInfoLocked(document, index)
                val displayWidth = info.displayWidthPoints.coerceAtLeast(1f)
                val displayHeight = info.displayHeightPoints.coerceAtLeast(1f)
                val cap = maxDimensionPx.coerceIn(256, 4096)
                val wantedWidth = targetWidthPx.coerceIn(64, cap).toFloat()
                var scale = wantedWidth / displayWidth
                val largestSide = maxOf(displayWidth, displayHeight) * scale
                if (largestSide > cap) scale *= cap / largestSide
                val safeScale = scale.coerceIn(0.05f, 12f)
                renderer.renderImage(index, safeScale)
            }
        }

    override suspend fun extractText(pageIndex: Int): String = withContext(Dispatchers.Default) {
        mutex.withLock {
            val index = validPage(pageIndex)
            val stripper = PDFTextStripper().apply {
                startPage = index + 1
                endPage = index + 1
                sortByPosition = true
            }
            runCatching { stripper.getText(document) }.getOrDefault("")
        }
    }

    override suspend fun search(query: String, onProgress: (done: Int, total: Int) -> Unit): List<SearchHit> =
        withContext(Dispatchers.Default) {
            val needle = query.trim()
            val total = pageCount
            if (needle.isEmpty() || total == 0) {
                onProgress(0, total)
                return@withContext emptyList()
            }
            val hits = mutableListOf<SearchHit>()
            for (index in 0 until total) {
                currentCoroutineContext().ensureActive()
                val text = runCatching { extractText(index) }.getOrDefault("")
                findSnippet(text, needle)?.let { snippet ->
                    hits += SearchHit(index, snippet)
                }
                onProgress(index + 1, total)
                if (hits.size >= MAX_HITS) break
            }
            hits
        }

    override suspend fun export(request: ExportRequest, onProgress: (done: Int, total: Int) -> Unit) =
        withContext(Dispatchers.Default) {
            mutex.withLock { PdfPageExporter.export(document, request, onProgress) }
        }

    override fun close() {
        runCatching { document.close() }
    }

    private fun validPage(pageIndex: Int): Int {
        if (pageCount == 0) throw PdfOpenException.NoPages()
        if (pageIndex !in 0 until pageCount) throw IllegalArgumentException("Page $pageIndex is outside this PDF")
        return pageIndex
    }

    private companion object {
        const val MAX_HITS = 200
    }
}

private const val MAX_OUTLINE_ITEMS = 500

private fun pageInfoLocked(document: PDDocument, pageIndex: Int): PdfPageInfo {
    val page: PDPage = document.getPage(pageIndex)
    val box = page.cropBox
    val rotation = ((page.rotation % 360) + 360) % 360
    return PdfPageInfo(
        pageIndex = pageIndex,
        widthPoints = box.width,
        heightPoints = box.height,
        rotationDegrees = rotation,
    )
}

private fun readOutline(document: PDDocument): List<OutlineEntry> {
    val root: PDOutlineNode = runCatching { document.documentCatalog?.documentOutline }.getOrNull() ?: return emptyList()
    val result = mutableListOf<OutlineEntry>()
    val visited = Collections.newSetFromMap(IdentityHashMap<PDOutlineItem, Boolean>())
    fun visit(parent: PDOutlineNode, level: Int) {
        if (level > 12) return
        var item: PDOutlineItem? = runCatching { parent.firstChild }.getOrNull()
        while (item != null && result.size < MAX_OUTLINE_ITEMS) {
            if (!visited.add(item)) break
            val current = item
            val pageIndex = resolveDestinationPage(document, current)
            val title = runCatching { current.title }.getOrNull()?.trim().orEmpty()
            if (title.isNotEmpty() && pageIndex >= 0) {
                result += OutlineEntry(title = title.take(200), pageIndex = pageIndex, level = level)
            }
            if (runCatching { current.firstChild }.getOrNull() != null) visit(current, level + 1)
            item = runCatching { current.nextSibling }.getOrNull()
        }
    }
    visit(root, 0)
    return result
}

private fun resolveDestinationPage(document: PDDocument, item: PDOutlineItem): Int {
    val direct = runCatching { item.destination }.getOrNull()
    val fromAction = runCatching { (item.action as? PDActionGoTo)?.destination }.getOrNull()
    for (destination in listOf(direct, fromAction)) {
        if (destination is PDPageDestination) {
            val page = runCatching { destination.page }.getOrNull() ?: continue
            val index = runCatching { document.pages.indexOf(page) }.getOrDefault(-1)
            if (index >= 0) return index
        }
    }
    return -1
}

internal fun findSnippet(pageText: String, needle: String, radius: Int = 48): String? {
    if (needle.isEmpty()) return null
    val index = pageText.indexOf(needle, ignoreCase = true)
    if (index < 0) return null
    val start = (index - radius).coerceAtLeast(0)
    val end = (index + needle.length + radius).coerceAtMost(pageText.length)
    val snippet = pageText.substring(start, end).replace(Regex("\\s+"), " ").trim()
    val prefix = if (start > 0) "…" else ""
    val suffix = if (end < pageText.length) "…" else ""
    return prefix + snippet + suffix
}
