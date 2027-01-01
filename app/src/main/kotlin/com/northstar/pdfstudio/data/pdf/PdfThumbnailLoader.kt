package com.northstar.pdfstudio.data.pdf

import android.graphics.Bitmap
import android.util.LruCache
import com.northstar.pdfstudio.core.model.Document
import com.northstar.pdfstudio.domain.pdf.PdfEngine
import com.northstar.pdfstudio.domain.storage.DocumentStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Renders small first-page previews for the library. Nothing is stored on disk; cache is memory only. */
class PdfThumbnailLoader(
    private val engine: PdfEngine,
    private val store: DocumentStore,
) {
    private val cache = object : LruCache<String, Bitmap>(CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    /**
     * Returns null for encrypted documents (the library must not bypass the password prompt)
     * or when rendering fails. Callers show a document/lock icon in that case.
     */
    suspend fun load(document: Document): Bitmap? {
        if (document.isEncrypted || document.pageCount <= 0) return null
        cache.get(document.id)?.let { return it }
        return withContext(Dispatchers.IO) {
            val session = runCatching { engine.open(store.pdfFile(document.storedFileName), null) }.getOrNull() ?: return@withContext null
            val bitmap = try {
                if (session.pageCount <= 0) null else session.renderPage(0, targetWidthPx = 320, maxDimensionPx = 480)
            } catch (t: Throwable) {
                null
            } finally {
                runCatching { session.close() }
            }
            if (bitmap != null) cache.put(document.id, bitmap)
            bitmap
        }
    }

    fun evict(documentId: String) {
        cache.remove(documentId)
    }

    private companion object {
        const val CACHE_KB = 12 * 1024
    }
}
