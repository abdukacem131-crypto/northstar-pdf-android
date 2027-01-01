package com.northstar.pdfstudio.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "documents", indices = [Index("folderId")])
data class DocumentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val originalFileName: String,
    val storedFileName: String,
    val pageCount: Int,
    val sizeBytes: Long,
    val addedAt: Long,
    val lastOpenedAt: Long?,
    val folderId: String?,
    val isFavorite: Boolean,
    val isTrashed: Boolean,
    val trashedAt: Long?,
    val lastPage: Int,
    val lastZoom: Float,
    val lastMode: String?,
    val isEncrypted: Boolean,
    val splitDocumentId: String?,
    val splitRatio: Float,
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
)

@Entity(tableName = "page_annotations", primaryKeys = ["documentId", "pageIndex"])
data class PageAnnotationsEntity(
    val documentId: String,
    val pageIndex: Int,
    val payloadJson: String,
    val schemaVersion: Int,
    val updatedAt: Long,
)

@Entity(tableName = "bookmarks", primaryKeys = ["documentId", "pageIndex"])
data class BookmarkEntity(
    val documentId: String,
    val pageIndex: Int,
    val label: String,
    val createdAt: Long,
)

@Entity(tableName = "tabs", indices = [Index("position")])
data class TabEntity(
    @PrimaryKey val documentId: String,
    val position: Int,
    val openedAt: Long,
)

@Entity(tableName = "closed_tabs")
data class ClosedTabEntity(
    @PrimaryKey val documentId: String,
    val position: Int,
    val closedAt: Long,
)

data class TabWithDocument(
    @Embedded val tab: TabEntity,
    @Relation(parentColumn = "documentId", entityColumn = "id")
    val document: DocumentEntity?,
)
