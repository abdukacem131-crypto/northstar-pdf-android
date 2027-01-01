package com.northstar.pdfstudio.data.repository

import android.net.Uri
import androidx.room.withTransaction
import com.northstar.pdfstudio.core.model.Bookmark
import com.northstar.pdfstudio.core.model.ClosedTab
import com.northstar.pdfstudio.core.model.Document
import com.northstar.pdfstudio.core.model.Folder
import com.northstar.pdfstudio.core.model.OpenTab
import com.northstar.pdfstudio.core.model.ReadingMode
import com.northstar.pdfstudio.core.util.Formatters
import com.northstar.pdfstudio.data.db.BookmarkEntity
import com.northstar.pdfstudio.data.db.ClosedTabEntity
import com.northstar.pdfstudio.data.db.DocumentEntity
import com.northstar.pdfstudio.data.db.FolderEntity
import com.northstar.pdfstudio.data.db.NorthstarDatabase
import com.northstar.pdfstudio.data.db.TabEntity
import com.northstar.pdfstudio.domain.pdf.PdfEngine
import com.northstar.pdfstudio.domain.pdf.PdfOpenException
import com.northstar.pdfstudio.domain.repository.DocumentRepository
import com.northstar.pdfstudio.domain.storage.DocumentStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class DefaultDocumentRepository(
    private val database: NorthstarDatabase,
    private val fileStore: DocumentStore,
    private val pdfEngine: PdfEngine,
) : DocumentRepository {

    private val documentDao = database.documentDao()
    private val folderDao = database.folderDao()
    private val annotationDao = database.annotationDao()
    private val bookmarkDao = database.bookmarkDao()
    private val tabDao = database.tabDao()

    override fun observeActiveDocuments(): Flow<List<Document>> =
        documentDao.observeActive().map { rows -> rows.map(DocumentEntity::toModel) }

    override fun observeTrashedDocuments(): Flow<List<Document>> =
        documentDao.observeTrashed().map { rows -> rows.map(DocumentEntity::toModel) }

    override fun observeDocument(id: String): Flow<Document?> =
        documentDao.observeById(id).map { it?.toModel() }

    override fun observeFolders(): Flow<List<Folder>> =
        folderDao.observeAll().map { rows -> rows.map(FolderEntity::toModel) }

    override fun observeOpenTabs(): Flow<List<OpenTab>> =
        tabDao.observeTabsWithDocuments().map { rows ->
            rows.mapNotNull { row ->
                val doc = row.document ?: return@mapNotNull null
                if (doc.isTrashed) {
                    null
                } else {
                    OpenTab(
                        documentId = row.tab.documentId,
                        position = row.tab.position,
                        openedAt = row.tab.openedAt,
                        document = doc.toModel(),
                    )
                }
            }
        }

    override fun observeClosedTabs(): Flow<List<ClosedTab>> =
        tabDao.observeClosed().map { rows -> rows.map(ClosedTabEntity::toModel) }

    override fun observeBookmarks(documentId: String): Flow<List<Bookmark>> =
        bookmarkDao.observeForDocument(documentId).map { rows ->
            rows.map { Bookmark(pageIndex = it.pageIndex, label = it.label) }
        }

    override suspend fun getDocument(id: String): Document? = withContext(Dispatchers.IO) {
        documentDao.getById(id)?.toModel()
    }

    override suspend fun importPdf(uri: Uri, folderId: String?): Document = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val stored = fileStore.importPdf(uri, id)
        try {
            val inspection = try {
                pdfEngine.inspect(fileStore.pdfFile(stored.storedFileName), null)
            } catch (e: PdfOpenException.PasswordRequired) {
                null
            }
            val now = System.currentTimeMillis()
            val folder = folderId?.takeIf { folderDao.getById(it) != null }
            val metadataTitle = inspection?.documentTitle?.trim()?.take(120)?.takeIf { it.isNotBlank() }
            val title = metadataTitle ?: Formatters.titleFromFileName(stored.displayName)
            val entity = DocumentEntity(
                id = id,
                title = title,
                originalFileName = stored.displayName,
                storedFileName = stored.storedFileName,
                pageCount = inspection?.pageCount ?: 0,
                sizeBytes = stored.sizeBytes,
                addedAt = now,
                lastOpenedAt = null,
                folderId = folder,
                isFavorite = false,
                isTrashed = false,
                trashedAt = null,
                lastPage = 0,
                lastZoom = 1f,
                lastMode = null,
                isEncrypted = inspection?.isEncrypted ?: true,
                splitDocumentId = null,
                splitRatio = 0.5f,
            )
            documentDao.upsert(entity)
            entity.toModel()
        } catch (t: Throwable) {
            fileStore.deletePdf(stored.storedFileName)
            throw t
        }
    }

    override suspend fun updatePageCount(id: String, pageCount: Int) = withContext(Dispatchers.IO) {
        if (pageCount <= 0) return@withContext
        val doc = documentDao.getById(id) ?: return@withContext
        if (doc.pageCount != pageCount) documentDao.update(doc.copy(pageCount = pageCount))
    }

    override suspend fun createFolder(name: String): Folder = withContext(Dispatchers.IO) {
        val clean = name.trim().take(60)
        require(clean.isNotEmpty()) { "Folder name cannot be empty" }
        val entity = FolderEntity(id = UUID.randomUUID().toString(), name = clean, createdAt = System.currentTimeMillis())
        folderDao.upsert(entity)
        entity.toModel()
    }

    override suspend fun deleteFolder(id: String) = withContext(Dispatchers.IO) {
        database.withTransaction {
            documentDao.clearFolder(id)
            folderDao.delete(id)
        }
    }

    override suspend fun setFavorite(id: String, favorite: Boolean) = updateDocument(id) { it.copy(isFavorite = favorite) }

    override suspend fun renameDocument(id: String, title: String) {
        val clean = title.trim().take(120)
        if (clean.isEmpty()) return
        updateDocument(id) { it.copy(title = clean) }
    }

    override suspend fun moveToFolder(id: String, folderId: String?) = withContext(Dispatchers.IO) {
        val validFolder = folderId?.takeIf { folderDao.getById(it) != null }
        updateDocument(id) { it.copy(folderId = validFolder) }
    }

    override suspend fun trashDocument(id: String) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val doc = documentDao.getById(id) ?: return@withTransaction
            documentDao.update(doc.copy(isTrashed = true, trashedAt = System.currentTimeMillis()))
            tabDao.deleteTab(id)
            tabDao.deleteClosed(id)
        }
    }

    override suspend fun restoreDocument(id: String) = updateDocument(id) { it.copy(isTrashed = false, trashedAt = null) }

    override suspend fun deleteForever(id: String) = withContext(Dispatchers.IO) {
        val doc = documentDao.getById(id) ?: return@withContext
        database.withTransaction {
            annotationDao.deleteForDocument(id)
            bookmarkDao.deleteForDocument(id)
            tabDao.deleteTab(id)
            tabDao.deleteClosed(id)
            documentDao.delete(id)
        }
        fileStore.deleteDocumentFiles(id, doc.storedFileName)
    }

    override suspend fun emptyTrash() = withContext(Dispatchers.IO) {
        documentDao.getTrashed().forEach { deleteForever(it.id) }
    }

    override suspend fun markOpened(id: String, at: Long) = withContext(Dispatchers.IO) {
        documentDao.markOpened(id, at)
    }

    override suspend fun saveReadingState(id: String, page: Int, zoom: Float, mode: ReadingMode) =
        withContext(Dispatchers.IO) {
            documentDao.updateReadingState(id, page.coerceAtLeast(0), zoom, mode.name)
        }

    override suspend fun saveSplitState(id: String, splitDocumentId: String?, ratio: Float) =
        withContext(Dispatchers.IO) {
            documentDao.updateSplitState(id, splitDocumentId, ratio.coerceIn(0.25f, 0.75f))
        }

    override suspend fun openTab(documentId: String) = withContext(Dispatchers.IO) {
        database.withTransaction {
            if (documentDao.getById(documentId) == null) return@withTransaction
            if (tabDao.getTab(documentId) == null) {
                tabDao.upsert(TabEntity(documentId, tabDao.nextPosition(), System.currentTimeMillis()))
            }
            tabDao.deleteClosed(documentId)
        }
    }

    override suspend fun closeTab(documentId: String): ClosedTab? = withContext(Dispatchers.IO) {
        database.withTransaction {
            val tab = tabDao.getTab(documentId) ?: return@withTransaction null
            tabDao.deleteTab(documentId)
            val closed = ClosedTabEntity(documentId, tab.position, System.currentTimeMillis())
            tabDao.upsertClosed(closed)
            tabDao.pruneClosed(MAX_REMEMBERED_CLOSED_TABS)
            closed.toModel()
        }
    }

    override suspend fun reopenLastClosedTab(): String? = withContext(Dispatchers.IO) {
        database.withTransaction {
            repeat(MAX_REMEMBERED_CLOSED_TABS) {
                val closed = tabDao.latestClosed() ?: return@withTransaction null
                tabDao.deleteClosed(closed.documentId)
                val doc = documentDao.getById(closed.documentId)
                if (doc != null && !doc.isTrashed) {
                    if (tabDao.getTab(doc.id) == null) {
                        tabDao.upsert(TabEntity(doc.id, tabDao.nextPosition(), System.currentTimeMillis()))
                    }
                    return@withTransaction doc.id
                }
            }
            null
        }
    }

    override suspend fun setBookmark(documentId: String, pageIndex: Int, label: String) = withContext(Dispatchers.IO) {
        bookmarkDao.upsert(
            BookmarkEntity(
                documentId = documentId,
                pageIndex = pageIndex.coerceAtLeast(0),
                label = label.trim().take(80).ifBlank { "Page ${pageIndex + 1}" },
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun removeBookmark(documentId: String, pageIndex: Int) = withContext(Dispatchers.IO) {
        bookmarkDao.delete(documentId, pageIndex)
    }

    override fun pdfFile(document: Document): File = fileStore.pdfFile(document.storedFileName)

    private suspend fun updateDocument(id: String, transform: (DocumentEntity) -> DocumentEntity) {
        withContext(Dispatchers.IO) {
            val doc = documentDao.getById(id) ?: return@withContext
            documentDao.update(transform(doc))
        }
    }

    private companion object {
        const val MAX_REMEMBERED_CLOSED_TABS = 10
    }
}
