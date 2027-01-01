package com.northstar.pdfstudio.domain.repository

import android.net.Uri
import com.northstar.pdfstudio.core.model.Bookmark
import com.northstar.pdfstudio.core.model.ClosedTab
import com.northstar.pdfstudio.core.model.Document
import com.northstar.pdfstudio.core.model.Folder
import com.northstar.pdfstudio.core.model.OpenTab
import com.northstar.pdfstudio.core.model.ReadingMode
import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * Owns the library: imported document records, folders, tabs, reading state and bookmarks.
 * Passwords are never part of this interface or its storage.
 */
interface DocumentRepository {
    fun observeActiveDocuments(): Flow<List<Document>>
    fun observeTrashedDocuments(): Flow<List<Document>>
    fun observeDocument(id: String): Flow<Document?>
    fun observeFolders(): Flow<List<Folder>>
    fun observeOpenTabs(): Flow<List<OpenTab>>
    fun observeClosedTabs(): Flow<List<ClosedTab>>
    fun observeBookmarks(documentId: String): Flow<List<Bookmark>>

    suspend fun getDocument(id: String): Document?

    /** Copies and validates a PDF, then adds it to the library. Throws storage/PDF exceptions. */
    suspend fun importPdf(uri: Uri, folderId: String? = null): Document

    /** Called after an encrypted PDF is opened so its real page count is stored. */
    suspend fun updatePageCount(id: String, pageCount: Int)

    suspend fun createFolder(name: String): Folder
    suspend fun deleteFolder(id: String)

    suspend fun setFavorite(id: String, favorite: Boolean)
    suspend fun renameDocument(id: String, title: String)
    suspend fun moveToFolder(id: String, folderId: String?)

    suspend fun trashDocument(id: String)
    suspend fun restoreDocument(id: String)
    suspend fun deleteForever(id: String)
    suspend fun emptyTrash()

    suspend fun markOpened(id: String, at: Long = System.currentTimeMillis())
    suspend fun saveReadingState(id: String, page: Int, zoom: Float, mode: ReadingMode)
    suspend fun saveSplitState(id: String, splitDocumentId: String?, ratio: Float)

    /** Adds a tab if absent. Existing tabs keep their position. */
    suspend fun openTab(documentId: String)

    /** Removes a tab and remembers it so it can be reopened. Returns null if no tab existed. */
    suspend fun closeTab(documentId: String): ClosedTab?

    /** Reopens the most recently closed tab whose document still exists. */
    suspend fun reopenLastClosedTab(): String?

    suspend fun setBookmark(documentId: String, pageIndex: Int, label: String)
    suspend fun removeBookmark(documentId: String, pageIndex: Int)

    fun pdfFile(document: Document): File
}
