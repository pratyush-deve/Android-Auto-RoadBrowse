package com.pratyush.roadbrowse.gameexp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlNavigatorTest {

    @Test
    fun `resolveInput handles urls, domains, search queries, and unsafe schemes`() {
        assertEquals("https://example.com", UrlNavigator.resolveInput("https://example.com"))
        assertEquals("https://en.wikipedia.org", UrlNavigator.resolveInput("en.wikipedia.org"))
        assertEquals(
            "https://duckduckgo.com/?q=roadbrowse+test",
            UrlNavigator.resolveInput("roadbrowse test")
        )
        assertNull(UrlNavigator.resolveInput("file:///etc/passwd"))
        assertNull(UrlNavigator.resolveInput("javascript:alert(1)"))
    }

    @Test
    fun `isHttps and extractTitleOrHost behave accurately`() {
        assertTrue(UrlNavigator.isHttps("https://duckduckgo.com"))
        assertFalse(UrlNavigator.isHttps("http://example.com"))
        assertEquals("example.com", UrlNavigator.extractTitleOrHost("https://www.example.com/path"))
    }
}
