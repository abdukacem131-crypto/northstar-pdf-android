package com.northstar.pdfstudio.data.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchSnippetTest {

    @Test
    fun `findSnippet is case insensitive and collapses whitespace`() {
        val page = "Northstar PDF Reader\n\nThis chapter explains how  Gestures work on tablets and phones."
        val snippet = findSnippet(page, "gestures")!!
        assertTrue(snippet.contains("Gestures"))
        assertTrue(snippet.contains("work on tablets"))
        assertEquals(-1, snippet.indexOf('\n'))
    }

    @Test
    fun `findSnippet adds ellipses only when text is cut`() {
        val page = "abc " + "x".repeat(200) + " needle " + "y".repeat(200)
        val snippet = findSnippet(page, "needle")!!
        assertTrue(snippet.startsWith("…"))
        assertTrue(snippet.endsWith("…"))
        assertEquals("needle", findSnippet("needle", "needle"))
    }

    @Test
    fun `findSnippet returns null for missing or empty queries`() {
        assertNull(findSnippet("some text", "absent"))
        assertNull(findSnippet("some text", ""))
    }
}
