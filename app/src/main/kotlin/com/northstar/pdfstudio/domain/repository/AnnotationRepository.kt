package com.northstar.pdfstudio.domain.repository

import com.northstar.pdfstudio.core.model.Annotation
import kotlinx.coroutines.flow.Flow

/** Stores page annotations separately from the original PDF file. */
interface AnnotationRepository {
    fun observePage(documentId: String, pageIndex: Int): Flow<List<Annotation>>

    suspend fun loadAll(documentId: String): Map<Int, List<Annotation>>

    /** Persists the complete annotation list for one page. Empty lists remove the stored row. */
    suspend fun savePage(documentId: String, pageIndex: Int, annotations: List<Annotation>)

    suspend fun deleteForDocument(documentId: String)
}
