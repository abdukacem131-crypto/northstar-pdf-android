package com.northstar.pdfstudio.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

/**
 * Version 1 of the local database.
 *
 * Migration rules:
 *  - Never use fallbackToDestructiveMigration in a release build.
 *  - Add a Migration(from, to) below for every version bump and keep exported schemas in app/schemas.
 *  - Annotation payloads are versioned separately (PageAnnotationsPayload.schemaVersion).
 */
@Database(
    entities = [
        DocumentEntity::class,
        FolderEntity::class,
        PageAnnotationsEntity::class,
        BookmarkEntity::class,
        TabEntity::class,
        ClosedTabEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class NorthstarDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun folderDao(): FolderDao
    abstract fun annotationDao(): AnnotationDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun tabDao(): TabDao
}

object NorthstarDatabaseFactory {
    const val DATABASE_NAME = "northstar.db"

    /** Registered migrations, in ascending order of version. */
    val MIGRATIONS: Array<Migration> = arrayOf()

    fun open(context: Context): NorthstarDatabase =
        Room.databaseBuilder(context.applicationContext, NorthstarDatabase::class.java, DATABASE_NAME)
            .addMigrations(*MIGRATIONS)
            .build()
}
