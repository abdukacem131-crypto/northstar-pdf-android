package com.northstar.pdfstudio.core.util

import java.util.Locale

object Formatters {

    fun fileSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.0f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }

    /** Formats milliseconds as M:SS or H:MM:SS. Negative values clamp to zero. */
    fun clock(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L)) / 1000L
        val seconds = totalSeconds % 60
        val minutes = (totalSeconds / 60) % 60
        val hours = totalSeconds / 3600
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    /** Trims a display name for a title field; never used as a file path. */
    fun titleFromFileName(fileName: String): String {
        val noPath = fileName.substringAfterLast('/').substringAfterLast('\\')
        val noExt = noPath.substringBeforeLast('.', noPath)
        return noExt.trim().take(120).ifBlank { "Untitled PDF" }
    }
}
