package com.northstar.pdfstudio.data.file

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import com.northstar.pdfstudio.domain.storage.DocumentStore
import com.northstar.pdfstudio.domain.storage.InvalidPdfFileException
import com.northstar.pdfstudio.domain.storage.StorageFullException
import com.northstar.pdfstudio.domain.storage.StoredPdf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

class LocalDocumentStore(context: Context) : DocumentStore {

    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver
    private val documentsDir = File(appContext.filesDir, "documents").apply { mkdirs() }
    private val mediaDir = File(appContext.filesDir, "media").apply { mkdirs() }
    private val importsDir = File(appContext.cacheDir, "imports").apply { mkdirs() }
    private val exportsDir = File(appContext.cacheDir, "exports").apply { mkdirs() }

    override suspend fun importPdf(uri: Uri, documentId: String): StoredPdf = withContext(Dispatchers.IO) {
        validateUriScheme(uri)
        val displayName = queryDisplayName(uri)
        val knownSize = querySize(uri)
        val free = freeBytesBlocking()
        if (knownSize != null && knownSize > MAX_IMPORT_BYTES) {
            throw InvalidPdfFileException("This PDF is larger than the 1 GB import limit.")
        }
        if (knownSize != null && free < knownSize + STORAGE_SAFETY_MARGIN) {
            throw StorageFullException(knownSize, free)
        }
        val temp = File(importsDir, "$documentId.part")
        try {
            var total = 0L
            val input = try {
                resolver.openInputStream(uri)
            } catch (e: SecurityException) {
                throw InvalidPdfFileException("The app cannot read this file. Pick it again from the document picker.")
            } catch (e: IOException) {
                throw InvalidPdfFileException("The selected file could not be opened. It may have moved.")
            } ?: throw InvalidPdfFileException("The selected file could not be opened.")
            input.use { source ->
                temp.outputStream().use { out ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        val read = source.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_IMPORT_BYTES) {
                            throw InvalidPdfFileException("This PDF is larger than the 1 GB import limit.")
                        }
                        if (total % (8L * 1024 * 1024) < buffer.size && freeBytesBlocking() < MIN_FREE_BYTES) {
                            throw StorageFullException(total, freeBytesBlocking())
                        }
                        out.write(buffer, 0, read)
                    }
                }
            }
            if (total == 0L) throw InvalidPdfFileException("The selected file is empty.")
            if (!hasPdfHeader(temp)) throw InvalidPdfFileException("This file is not a valid PDF.")
            val storedName = "$documentId.pdf"
            val target = File(documentsDir, storedName)
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            StoredPdf(storedName, total, displayName)
        } catch (e: StorageFullException) {
            temp.delete()
            throw e
        } catch (e: InvalidPdfFileException) {
            temp.delete()
            throw e
        } catch (e: SecurityException) {
            temp.delete()
            throw InvalidPdfFileException("The app cannot read this file. Pick it again from the document picker.")
        } catch (e: IOException) {
            temp.delete()
            throw InvalidPdfFileException("The PDF could not be copied. Check free storage and try again.")
        }
    }

    override fun pdfFile(storedFileName: String): File {
        require(isSafeName(storedFileName)) { "Unsafe file name" }
        return File(documentsDir, storedFileName)
    }

    override fun deletePdf(storedFileName: String) {
        if (isSafeName(storedFileName)) File(documentsDir, storedFileName).delete()
    }

    override suspend fun importMedia(uri: Uri, documentId: String, mimeType: String?): String = withContext(Dispatchers.IO) {
        validateUriScheme(uri)
        if (!isSafeName(documentId)) throw InvalidPdfFileException("Invalid document.")
        val dir = File(mediaDir, documentId).apply { mkdirs() }
        val extension = when {
            mimeType.equals("image/gif", ignoreCase = true) -> "gif"
            mimeType.equals("image/png", ignoreCase = true) -> "png"
            mimeType.equals("image/webp", ignoreCase = true) -> "webp"
            mimeType.equals("image/jpeg", ignoreCase = true) -> "jpg"
            else -> "img"
        }
        val fileName = "${UUID.randomUUID()}.$extension"
        val target = File(dir, fileName)
        val temp = File(dir, "$fileName.part")
        try {
            val input = resolver.openInputStream(uri) ?: throw InvalidPdfFileException("The image could not be opened.")
            input.use { source ->
                temp.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = source.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_MEDIA_BYTES) throw InvalidPdfFileException("This image is too large to insert.")
                        if (total % (4L * 1024 * 1024) < buffer.size && freeBytesBlocking() < MIN_FREE_BYTES) {
                            throw StorageFullException(total, freeBytesBlocking())
                        }
                        out.write(buffer, 0, read)
                    }
                    if (total == 0L) throw InvalidPdfFileException("The image file is empty.")
                }
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            fileName
        } catch (e: Exception) {
            temp.delete()
            target.delete()
            if (e is SecurityException) throw InvalidPdfFileException("The app cannot read this image. Pick another one.")
            throw e
        }
    }

    override fun mediaFile(documentId: String, fileName: String): File? {
        if (!isSafeName(documentId) || !isSafeName(fileName)) return null
        val file = File(File(mediaDir, documentId), fileName)
        return if (file.isFile) file else null
    }

    override fun deleteDocumentFiles(documentId: String, storedFileName: String) {
        deletePdf(storedFileName)
        if (isSafeName(documentId)) File(mediaDir, documentId).deleteRecursively()
    }

    override fun clearScratch() {
        importsDir.listFiles()?.forEach { if (it.isFile) it.delete() }
    }

    override fun exportsDirectory(): File = exportsDir.apply { mkdirs() }

    override suspend fun copyToUri(source: File, destination: Uri): Unit = withContext(Dispatchers.IO) {
        if (!source.isFile) throw IOException("The exported file is missing.")
        try {
            val output = resolver.openOutputStream(destination, "w")
                ?: throw IOException("The selected location cannot be written.")
            output.use { out ->
                source.inputStream().use { input -> input.copyTo(out, DEFAULT_BUFFER_SIZE) }
                out.flush()
            }
        } catch (e: IOException) {
            runCatching { resolver.delete(destination, null, null) }
            throw e
        } catch (e: SecurityException) {
            runCatching { resolver.delete(destination, null, null) }
            throw e
        }
    }

    override fun freeBytesBlocking(): Long = try {
        StatFs(appContext.filesDir.absolutePath).availableBytes
    } catch (e: IllegalArgumentException) {
        Long.MAX_VALUE
    }

    private fun validateUriScheme(uri: Uri) {
        val scheme = uri.scheme?.lowercase()
        if (scheme != "content" && scheme != "file") {
            throw InvalidPdfFileException("Only local files can be imported.")
        }
    }

    private fun queryDisplayName(uri: Uri): String {
        val fallback = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "document.pdf"
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index) else null
                } else {
                    null
                }
            }
        }.getOrNull()?.substringAfterLast('/')?.substringAfterLast('\\')?.takeIf { it.isNotBlank() } ?: fallback
    }

    private fun querySize(uri: Uri): Long? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0 && !cursor.isNull(index)) cursor.getLong(index) else null
            } else null
        }
    }.getOrNull()

    private fun hasPdfHeader(file: File): Boolean {
        val header = ByteArray(1024)
        val read = file.inputStream().use { it.read(header) }
        if (read <= 0) return false
        val text = String(header, 0, read, Charsets.ISO_8859_1)
        return text.contains("%PDF-")
    }

    private fun isSafeName(name: String): Boolean =
        name.isNotBlank() && !name.contains('/') && !name.contains('\\') && !name.contains("..")

    companion object {
        const val MAX_IMPORT_BYTES = 1024L * 1024 * 1024
        private const val MAX_MEDIA_BYTES = 50L * 1024 * 1024
        private const val STORAGE_SAFETY_MARGIN = 32L * 1024 * 1024
        private const val MIN_FREE_BYTES = 16L * 1024 * 1024
    }
}
