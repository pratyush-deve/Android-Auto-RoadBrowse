package com.pratyush.roadbrowse.browserexp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlNavigatorTest {

    @Test
    fun `explicit http and https urls are preserved`() {
        assertEquals("https://example.com", UrlNavigator.resolveInput("https://example.com"))
        assertEquals("http://localhost:8080/test", UrlNavigator.resolveInput("http://localhost:8080/test"))
    }

    @Test
    fun `bare domains get https prepended`() {
        assertEquals("https://example.com", UrlNavigator.resolveInput("example.com"))
        assertEquals("https://developer.android.com/cars", UrlNavigator.resolveInput("developer.android.com/cars"))
    }

    @Test
    fun `search queries encode to duckduckgo search url`() {
        assertEquals(
            "https://duckduckgo.com/?q=android+auto+parked+apps",
            UrlNavigator.resolveInput("android auto parked apps")
        )
    }

    @Test
    fun `unsafe schemes are blocked`() {
        assertNull(UrlNavigator.resolveInput("file:///etc/passwd"))
        assertNull(UrlNavigator.resolveInput("javascript:alert(1)"))
        assertNull(UrlNavigator.resolveInput("content://media/external/images"))
        assertFalse(UrlNavigator.isSupportedScheme("file"))
        assertTrue(UrlNavigator.isSupportedScheme("HTTPS"))
    }
}
