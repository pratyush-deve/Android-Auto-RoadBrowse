package com.pratyush.roadbrowse

import com.pratyush.roadbrowse.diagnostics.DeviceInfo
import com.pratyush.roadbrowse.diagnostics.DiagnosticLogger
import com.pratyush.roadbrowse.diagnostics.LogLevel
import com.pratyush.roadbrowse.diagnostics.ProbeTestId
import com.pratyush.roadbrowse.diagnostics.ProbeTestResult
import com.pratyush.roadbrowse.diagnostics.TestStatus
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticLoggerTest {

    @Test
    fun `buildPlainTextReport includes device info, all test results, and logs`() {
        DiagnosticLogger.clear()
        DiagnosticLogger.log(
            level = LogLevel.INFO,
            testName = "UnitTestProbe",
            status = TestStatus.INCONCLUSIVE,
            message = "Local resolution only"
        )

        val deviceInfo = DeviceInfo(
            androidVersion = "17",
            sdkVersion = 37,
            manufacturer = "Google",
            model = "Pixel Test",
            androidAutoAvailable = true,
            androidAutoVersion = "14.0",
            appVersion = "1.0",
            appVersionCode = 1L,
            installerPackage = "Sideloaded",
            webViewVersion = "com.google.android.webview (130.0)"
        )
        val results = listOf(
            ProbeTestResult(
                id = ProbeTestId.CAR_LAUNCHER_INTENT_DISCOVERY,
                status = TestStatus.INCONCLUSIVE,
                summary = "Resolved locally; head-unit eligibility unverified."
            )
        )

        val report = DiagnosticLogger.buildPlainTextReport(
            deviceInfo = deviceInfo,
            testResults = results,
            projectionSummary = "Disconnected",
            parkedSummary = "Unknown"
        )

        assertTrue(report.contains("ROADBROWSE PHASE 0 — DIAGNOSTIC REPORT"))
        assertTrue(report.contains("Google Pixel Test"))
        assertTrue(report.contains("CAR_LAUNCHER Intent Discovery -> [INCONCLUSIVE]"))
        assertTrue(report.contains("UnitTestProbe [INCONCLUSIVE]: Local resolution only"))
    }
}
