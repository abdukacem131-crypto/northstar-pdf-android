package com.northstar.pdfstudio.data.repository

import com.northstar.pdfstudio.core.model.ANNOTATION_SCHEMA_VERSION
import com.northstar.pdfstudio.core.model.Annotation
import com.northstar.pdfstudio.core.model.PageAnnotationsPayload
import com.northstar.pdfstudio.data.db.AnnotationDao
import com.northstar.pdfstudio.data.db.PageAnnotationsEntity
import com.northstar.pdfstudio.domain.repository.AnnotationRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class RoomAnnotationRepository(
    private val dao: AnnotationDao,
    private val json: Json,
) : AnnotationRepository {

    override fun observePage(documentId: String, pageIndex: Int): Flow<List<Annotation>> =
        dao.observePage(documentId, pageIndex).map { entity -> entity?.let(::decode) ?: emptyList() }

    override suspend fun loadAll(documentId: String): Map<Int, List<Annotation>> = withContext(Dispatchers.IO) {
        dao.getAllForDocument(documentId).associate { it.pageIndex to decode(it) }
    }

    override suspend fun savePage(documentId: String, pageIndex: Int, annotations: List<Annotation>) =
        withContext(Dispatchers.IO) {
            if (annotations.isEmpty()) {
                dao.deletePage(documentId, pageIndex)
                return@withContext
            }
            val payload = PageAnnotationsPayload(ANNOTATION_SCHEMA_VERSION, annotations)
            val encoded = json.encodeToString(payload)
            dao.upsert(
                PageAnnotationsEntity(
                    documentId = documentId,
                    pageIndex = pageIndex,
                    payloadJson = encoded,
                    schemaVersion = ANNOTATION_SCHEMA_VERSION,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }

    override suspend fun deleteForDocument(documentId: String) = withContext(Dispatchers.IO) {
        dao.deleteForDocument(documentId)
    }

    private fun decode(entity: PageAnnotationsEntity): List<Annotation> =
        runCatching { json.decodeFromString<PageAnnotationsPayload>(entity.payloadJson).annotations }
            .getOrDefault(emptyList())
}
