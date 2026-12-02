package com.pratyush.roadbrowse.gameexp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalUriHandlerTest {

    @Test
    fun `extractSafeFallbackUrl allows only http and https`() {
        assertEquals(
            "https://www.primevideo.com/detail/123",
            ExternalUriHandler.extractSafeFallbackUrl("https://www.primevideo.com/detail/123")
        )
        assertEquals(
            "http://example.com",
            ExternalUriHandler.extractSafeFallbackUrl("  http://example.com  ")
        )
        assertNull(ExternalUriHandler.extractSafeFallbackUrl("javascript:alert(1)"))
        assertNull(ExternalUriHandler.extractSafeFallbackUrl("file:///etc/passwd"))
        assertNull(ExternalUriHandler.extractSafeFallbackUrl("intent://foo#Intent;end"))
        assertNull(ExternalUriHandler.extractSafeFallbackUrl("   "))
    }

    @Test
    fun `isValidPackageName validates Android application IDs`() {
        assertTrue(ExternalUriHandler.isValidPackageName("com.amazon.avod.thirdpartyclient"))
        assertTrue(ExternalUriHandler.isValidPackageName("com.netflix.mediaclient"))
        assertFalse(ExternalUriHandler.isValidPackageName("invalid"))
        assertFalse(ExternalUriHandler.isValidPackageName("com.example/../../bad"))
    }

    @Test
    fun `isValidDeepLinkScheme blocks unsafe schemes and allows app deep links`() {
        assertFalse(ExternalUriHandler.isValidDeepLinkScheme("javascript"))
        assertFalse(ExternalUriHandler.isValidDeepLinkScheme("file"))
        assertFalse(ExternalUriHandler.isValidDeepLinkScheme("content"))
        assertFalse(ExternalUriHandler.isValidDeepLinkScheme("data"))
        assertTrue(ExternalUriHandler.isValidDeepLinkScheme("primevideo"))
        assertTrue(ExternalUriHandler.isValidDeepLinkScheme("nflx"))
        assertTrue(ExternalUriHandler.isValidDeepLinkScheme("mailto"))
        assertTrue(ExternalUriHandler.isValidDeepLinkScheme("tel"))
    }
}
