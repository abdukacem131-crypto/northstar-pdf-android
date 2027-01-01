package com.northstar.pdfstudio.domain.pdf

import com.northstar.pdfstudio.core.model.Annotation
import java.io.File

/** How page content is written into an exported PDF. */
enum class ExportMode {
    /** Each exported page is rendered as an image and annotations are drawn into it. */
    FLATTENED,

    /** Original PDF pages keep their text and vectors; annotations are added as an image overlay. */
    PRESERVE_TEXT,
}

/**
 * One export job. [sourcePassword] is intentionally absent: export runs on the already-open
 * session, so the password is never copied into export state. [outputPassword] is used for this
 * call only and is never stored.
 */
data class ExportRequest(
    val outputFile: File,
    /** Zero-based source page indexes. */
    val pages: List<Int>,
    val mode: ExportMode,
    val anonymous: Boolean,
    val outputPassword: String?,
    /** Page index in the source PDF to annotations on that page (source coordinate space). */
    val annotations: Map<Int, List<Annotation>>,
    /** File name used by an image annotation to its local file. */
    val mediaFiles: Map<String, File>,
)

class ExportException(message: String) : Exception(message)
