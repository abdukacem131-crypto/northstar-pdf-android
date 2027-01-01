package com.northstar.pdfstudio.di

import android.content.Context
import android.net.Uri
import com.northstar.pdfstudio.data.db.NorthstarDatabase
import com.northstar.pdfstudio.data.db.NorthstarDatabaseFactory
import com.northstar.pdfstudio.data.file.LocalDocumentStore
import com.northstar.pdfstudio.data.pdf.PdfBoxEngine
import com.northstar.pdfstudio.data.pdf.PdfThumbnailLoader
import com.northstar.pdfstudio.data.repository.DefaultDocumentRepository
import com.northstar.pdfstudio.data.repository.RoomAnnotationRepository
import com.northstar.pdfstudio.data.settings.DataStoreSettingsRepository
import com.northstar.pdfstudio.data.timer.TimerController
import com.northstar.pdfstudio.domain.pdf.PdfEngine
import com.northstar.pdfstudio.domain.repository.AnnotationRepository
import com.northstar.pdfstudio.domain.repository.DocumentRepository
import com.northstar.pdfstudio.domain.repository.SettingsRepository
import com.northstar.pdfstudio.domain.storage.DocumentStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.serialization.json.Json

/**
 * Simple manual dependency container. One instance lives in [com.northstar.pdfstudio.NorthstarApplication].
 * Tests can build repositories directly with fake implementations, so no DI framework is required.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }

    val database: NorthstarDatabase = NorthstarDatabaseFactory.open(appContext)
    val documentStore: DocumentStore = LocalDocumentStore(appContext)
    val pdfEngine: PdfEngine = PdfBoxEngine()
    val documentRepository: DocumentRepository = DefaultDocumentRepository(database, documentStore, pdfEngine)
    val annotationRepository: AnnotationRepository = RoomAnnotationRepository(database.annotationDao(), json)
    val settingsRepository: SettingsRepository = DataStoreSettingsRepository(appContext)
    val thumbnailLoader: PdfThumbnailLoader = PdfThumbnailLoader(pdfEngine, documentStore)

    /** App-scoped so the study timer survives navigation and configuration changes. */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val timerController: TimerController = TimerController(applicationScope, settingsRepository)

    /** URIs received from "Open with", sharing, or other apps. Consumed once by MainViewModel. */
    val incomingUris: Channel<Uri> = Channel(Channel.UNLIMITED)

    fun submitIncomingUri(uri: Uri) {
        incomingUris.trySend(uri)
    }
}
