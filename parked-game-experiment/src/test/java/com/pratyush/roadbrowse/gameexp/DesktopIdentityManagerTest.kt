package com.pratyush.roadbrowse.gameexp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopIdentityManagerTest {

    @Test
    fun `parseChromiumVersion prefers package versionName and extracts major`() {
        val (full, major) = DesktopIdentityManager.parseChromiumVersion(
            packageVersionName = "131.0.6778.200",
            defaultUserAgent = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36"
        )
        assertEquals("131.0.6778.200", full)
        assertEquals("131", major)
    }

    @Test
    fun `parseChromiumVersion falls back to defaultUserAgent when package version missing`() {
        val (full, major) = DesktopIdentityManager.parseChromiumVersion(
            packageVersionName = null,
            defaultUserAgent = "Mozilla/5.0 (Linux; Android 14; K) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/133.0.6943.89 Mobile Safari/537.36"
        )
        assertEquals("133.0.6943.89", full)
        assertEquals("133", major)
    }

    @Test
    fun `buildDesktopUserAgent produces Windows 10 64-bit Chrome UA without Android or Mobile`() {
        val ua = DesktopIdentityManager.buildDesktopUserAgent(
            fullVersion = "131.0.6778.200",
            majorVersion = "131"
        )
        assertEquals(
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.200 Safari/537.36",
            ua
        )
        assertFalse(ua.contains("Android"))
        assertFalse(ua.contains("Mobile"))
        assertFalse(ua.contains("; wv"))
    }

    @Test
    fun `buildDesktopUserAgentMetadata sets Windows x86 64-bit non-mobile metadata`() {
        val metadata = DesktopIdentityManager.buildDesktopUserAgentMetadata(
            fullVersion = "131.0.6778.200",
            majorVersion = "131"
        )
        assertFalse(metadata.isMobile)
        assertEquals("Windows", metadata.platform)
        assertEquals("15.0.0", metadata.platformVersion)
        assertEquals("x86", metadata.architecture)
        assertEquals(64, metadata.bitness)
        assertEquals("", metadata.model)
        assertEquals("131.0.6778.200", metadata.fullVersion)
        assertTrue(metadata.brandVersionList.any { it.brand == "Google Chrome" && it.majorVersion == "131" })
        assertTrue(metadata.brandVersionList.any { it.brand == "Chromium" && it.majorVersion == "131" })
    }
}
