package com.pratyush.roadbrowse.gameexp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaDiagnosticsManagerTest {

    @Test
    fun `widevine uuid matches standard Widevine scheme`() {
        assertEquals(
            "edef8ba9-79d6-4ace-a3c8-27dcd51d21ed",
            MediaDiagnosticsManager.WIDEVINE_UUID.toString()
        )
    }

    @Test
    fun `computeCompatibilityWarnings flags L3 security and denied Widevine EME`() {
        val identity = BrowserIdentityDiagnostics(
            isDesktopMode = true,
            chromiumPackage = "com.google.android.webview",
            chromiumVersion = "131.0.6778.200",
            chromiumMajorVersion = "131",
            appliedUserAgent = "Mozilla/5.0 ...",
            userAgentMetadataSupported = true,
            metadataSummary = "mobile=false"
        )
        val nativeDrm = NativeDrmDiagnostics(
            widevineSupported = true,
            mp4SchemeSupported = true,
            securityLevel = "L3",
            maxSecurityLevel = "3",
            maxSessionCount = "16",
            vendor = "Google",
            version = "16.0",
            description = "Widevine CDM",
            algorithms = "AES/CBC/NoPadding",
            hdcpLevel = "Disconnected",
            maxHdcpLevel = "HDCP-2.3",
            systemId = "12345"
        )
        val jsMedia = JsMediaDiagnostics(
            isSecureContext = true,
            emeAvailable = true,
            mediaCapabilitiesAvailable = true,
            mediaDevicesAvailable = true,
            widevineKeySystemAvailable = false,
            widevineAccessGranted = false,
            widevineError = "NotSupportedError"
        )

        val warnings = MediaDiagnosticsManager.computeCompatibilityWarnings(
            identity = identity,
            configAudit = null,
            nativeDrm = nativeDrm,
            jsMedia = jsMedia,
            recentIssues = listOf("[HTTP 403] api.example.com/bff")
        )

        assertTrue(warnings.any { it.contains("L3") })
        assertTrue(warnings.any { it.contains("NotSupportedError") })
        assertTrue(warnings.any { it.contains("Recent console/HTTP errors captured (1)") })
    }

    @Test
    fun `formatDiagnosticsReport includes device separation and all 8 sections`() {
        val deviceEnv = DeviceEnvironmentInfo(
            manufacturer = "OPPO",
            model = "CPH2519",
            product = "CPH2519",
            device = "OP5958L1",
            androidVersion = "17",
            apiLevel = 37,
            displayId = 0,
            displayName = "Built-in Screen",
            displayResolution = "1080x2400 (480dpi)",
            executionEnvironment = "Phone / Handheld Test Device",
            entryPointLabel = "appCategory=game + CAR_LAUNCHER"
        )
        val report = MediaDiagnosticsManager.formatDiagnosticsReport(
            deviceEnv = deviceEnv,
            identity = null,
            jsProbe = null,
            configAudit = null,
            nativeDrm = null,
            nativeCodecs = emptyList(),
            jsMedia = null,
            warnings = listOf("Sample warning"),
            recentIssues = emptyList()
        )

        assertTrue(report.contains("[0. Device & Execution Environment]"))
        assertTrue(report.contains("OPPO CPH2519"))
        assertTrue(report.contains("[1. Browser Identity]"))
        assertTrue(report.contains("[2. Chromium / WebView]"))
        assertTrue(report.contains("[3. Client Hints]"))
        assertTrue(report.contains("[4. EME / Widevine]"))
        assertTrue(report.contains("[5. Native DRM (Widevine)]"))
        assertTrue(report.contains("[6. Video & Audio Codecs (Native MediaCodec ALL_CODECS)]"))
        assertTrue(report.contains("[7. Media Capabilities (JS MSE & decodingInfo)]"))
        assertTrue(report.contains("[8. Compatibility Warnings & Recent Issues]"))
    }
}
