package com.northstar.pdfstudio.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageRangeTest {

    @Test
    fun `empty or all selects every page`() {
        assertEquals(PageSelection.Valid(listOf(0, 1, 2, 3)), PageRange.parse("", 4))
        assertEquals(PageSelection.Valid(listOf(0, 1, 2, 3)), PageRange.parse("  ALL ", 4))
    }

    @Test
    fun `ranges and single pages are sorted and deduplicated`() {
        assertEquals(PageSelection.Valid(listOf(0, 1, 2, 4, 5)), PageRange.parse("5, 1-3, 5-6, 2", 10))
        assertEquals(PageSelection.Valid(listOf(7, 8, 9)), PageRange.parse("8-", 10))
        assertEquals(PageSelection.Valid(listOf(0, 1)), PageRange.parse("1-2;", 2))
    }

    @Test
    fun `invalid and out of range pages are rejected with a message`() {
        assertTrue(PageRange.parse("0", 5) is PageSelection.Invalid)
        assertTrue(PageRange.parse("6", 5) is PageSelection.Invalid)
        assertTrue(PageRange.parse("1-9", 5) is PageSelection.Invalid)
        assertTrue(PageRange.parse("4-2", 5) is PageSelection.Invalid)
        assertTrue(PageRange.parse("abc", 5) is PageSelection.Invalid)
        assertTrue(PageRange.parse("1-2-3", 5) is PageSelection.Invalid)
        assertTrue(PageRange.parse("2-", 0) is PageSelection.Invalid)
        assertTrue(PageRange.parse("99999999999999999999", 5) is PageSelection.Invalid)
    }
}
