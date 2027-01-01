package com.northstar.pdfstudio.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents WHERE isTrashed = 0")
    fun observeActive(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE isTrashed = 1 ORDER BY trashedAt DESC")
    fun observeTrashed(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id")
    fun observeById(id: String): Flow<DocumentEntity?>

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun getById(id: String): DocumentEntity?

    @Query("SELECT * FROM documents WHERE isTrashed = 1")
    suspend fun getTrashed(): List<DocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DocumentEntity)

    @Update
    suspend fun update(entity: DocumentEntity)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE documents SET lastOpenedAt = :at WHERE id = :id")
    suspend fun markOpened(id: String, at: Long)

    @Query("UPDATE documents SET lastPage = :page, lastZoom = :zoom, lastMode = :mode WHERE id = :id")
    suspend fun updateReadingState(id: String, page: Int, zoom: Float, mode: String)

    @Query("UPDATE documents SET splitDocumentId = :splitDocumentId, splitRatio = :ratio WHERE id = :id")
    suspend fun updateSplitState(id: String, splitDocumentId: String?, ratio: Float)

    @Query("UPDATE documents SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolder(folderId: String)
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun getById(id: String): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface AnnotationDao {
    @Query("SELECT * FROM page_annotations WHERE documentId = :documentId AND pageIndex = :pageIndex")
    fun observePage(documentId: String, pageIndex: Int): Flow<PageAnnotationsEntity?>

    @Query("SELECT * FROM page_annotations WHERE documentId = :documentId")
    suspend fun getAllForDocument(documentId: String): List<PageAnnotationsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PageAnnotationsEntity)

    @Query("DELETE FROM page_annotations WHERE documentId = :documentId AND pageIndex = :pageIndex")
    suspend fun deletePage(documentId: String, pageIndex: Int)

    @Query("DELETE FROM page_annotations WHERE documentId = :documentId")
    suspend fun deleteForDocument(documentId: String)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks WHERE documentId = :documentId ORDER BY pageIndex ASC")
    fun observeForDocument(documentId: String): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE documentId = :documentId AND pageIndex = :pageIndex")
    suspend fun delete(documentId: String, pageIndex: Int)

    @Query("DELETE FROM bookmarks WHERE documentId = :documentId")
    suspend fun deleteForDocument(documentId: String)
}

@Dao
interface TabDao {
    @Transaction
    @Query("SELECT * FROM tabs ORDER BY position ASC, openedAt ASC")
    fun observeTabsWithDocuments(): Flow<List<TabWithDocument>>

    @Query("SELECT * FROM tabs ORDER BY position ASC, openedAt ASC")
    suspend fun getTabs(): List<TabEntity>

    @Query("SELECT * FROM tabs WHERE documentId = :documentId")
    suspend fun getTab(documentId: String): TabEntity?

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM tabs")
    suspend fun nextPosition(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(tab: TabEntity)

    @Query("DELETE FROM tabs WHERE documentId = :documentId")
    suspend fun deleteTab(documentId: String)

    @Query("DELETE FROM tabs")
    suspend fun deleteAllTabs()

    @Query("SELECT * FROM closed_tabs ORDER BY closedAt DESC")
    fun observeClosed(): Flow<List<ClosedTabEntity>>

    @Query("SELECT * FROM closed_tabs ORDER BY closedAt DESC LIMIT 1")
    suspend fun latestClosed(): ClosedTabEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClosed(tab: ClosedTabEntity)

    @Query("DELETE FROM closed_tabs WHERE documentId = :documentId")
    suspend fun deleteClosed(documentId: String)

    @Query("DELETE FROM closed_tabs WHERE documentId NOT IN (SELECT documentId FROM closed_tabs ORDER BY closedAt DESC LIMIT :limit)")
    suspend fun pruneClosed(limit: Int)
}
