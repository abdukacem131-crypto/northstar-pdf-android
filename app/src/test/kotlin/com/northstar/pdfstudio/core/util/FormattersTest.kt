package com.northstar.pdfstudio.core.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {

    @Test
    fun `clock formats seconds and hours`() {
        assertEquals("0:00", Formatters.clock(0))
        assertEquals("0:00", Formatters.clock(-500))
        assertEquals("1:05", Formatters.clock(65_000))
        assertEquals("25:00", Formatters.clock(25 * 60_000))
        assertEquals("1:00:00", Formatters.clock(3_600_000))
        assertEquals("1:01:01", Formatters.clock(3_661_000))
    }

    @Test
    fun `file size uses readable units`() {
        assertEquals("512 B", Formatters.fileSize(512))
        assertEquals("1 KB", Formatters.fileSize(1024))
        assertEquals("1.5 MB", Formatters.fileSize(1024L * 1024 * 3 / 2))
        assertEquals("1.00 GB", Formatters.fileSize(1024L * 1024 * 1024))
    }

    @Test
    fun `title ignores folder paths and extension`() {
        assertEquals("Lecture notes", Formatters.titleFromFileName("Lecture notes.pdf"))
        assertEquals("paper", Formatters.titleFromFileName("/storage/Download/paper.pdf"))
        assertEquals("report", Formatters.titleFromFileName("C:\\Users\\me\\report.pdf"))
        assertEquals("Untitled PDF", Formatters.titleFromFileName(".pdf"))
        assertEquals("Untitled PDF", Formatters.titleFromFileName("   .pdf"))
    }
}
