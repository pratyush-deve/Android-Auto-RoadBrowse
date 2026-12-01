package com.pratyush.roadbrowse.gameexp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlNavigatorTest {

    @Test
    fun `resolveInput uses Google Search for queries and preserves direct URLs`() {
        assertEquals(
            "https://www.google.com/search?q=hello+world",
            UrlNavigator.resolveInput("hello world")
        )
        assertEquals(
            "https://www.google.com/search?q=android+auto+browser",
            UrlNavigator.resolveInput("android auto browser")
        )
        assertEquals("https://example.com", UrlNavigator.resolveInput("example.com"))
        assertEquals("https://example.com", UrlNavigator.resolveInput("https://example.com"))
        assertEquals("https://google.com", UrlNavigator.resolveInput("google.com"))
    }

    @Test
    fun `unsafe schemes are blocked`() {
        assertNull(UrlNavigator.resolveInput("file:///etc/passwd"))
        assertNull(UrlNavigator.resolveInput("javascript:alert(1)"))
        assertFalse(UrlNavigator.isSupportedScheme("file"))
        assertTrue(UrlNavigator.isSupportedScheme("https"))
    }
}
