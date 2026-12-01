package com.pratyush.roadbrowse.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.pratyush.roadbrowse.RoadBrowseApplication
import com.pratyush.roadbrowse.car.ParkedStateSnapshot
import com.pratyush.roadbrowse.car.ProjectionState
import com.pratyush.roadbrowse.diagnostics.DeviceInfo
import com.pratyush.roadbrowse.diagnostics.DiagnosticLogEntry
import com.pratyush.roadbrowse.diagnostics.DiagnosticLogger
import com.pratyush.roadbrowse.diagnostics.IntegrationApproachInfo
import com.pratyush.roadbrowse.diagnostics.LogLevel
import com.pratyush.roadbrowse.diagnostics.ProbeTestId
import com.pratyush.roadbrowse.diagnostics.ProbeTestResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RoadBrowseViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as RoadBrowseApplication
    private val probe = app.compatibilityProbe

    val testResults: StateFlow<Map<ProbeTestId, ProbeTestResult>> = probe.results
    val projectionState: StateFlow<ProjectionState> = app.projectionStateManager.state
    val parkedState: StateFlow<ParkedStateSnapshot> = app.parkedStateHandler.state
    val logs: StateFlow<List<DiagnosticLogEntry>> = DiagnosticLogger.logs

    private val _deviceInfo = MutableStateFlow(probe.collectDeviceInfo())
    val deviceInfo: StateFlow<DeviceInfo> = _deviceInfo.asStateFlow()

    fun refreshDeviceInfo() {
        app.projectionStateManager.refreshDisplays("Device info refresh")
        _deviceInfo.value = probe.collectDeviceInfo()
        DiagnosticLogger.log(
            level = LogLevel.INFO,
            testName = "DeviceInfo",
            message = "Refreshed device & Android Auto metadata."
        )
    }

    fun runAllTests() {
        refreshDeviceInfo()
        probe.runAllTests()
    }

    fun runSingleTest(testId: ProbeTestId) {
        probe.runTest(testId)
    }

    fun clearLogs() {
        DiagnosticLogger.clear()
    }

    fun buildPlainTextReport(): String {
        val orderedResults = ProbeTestId.entries.map { id ->
            testResults.value[id] ?: ProbeTestResult(id = id)
        }
        val projection = projectionState.value
        val parked = parkedState.value
        return DiagnosticLogger.buildPlainTextReport(
            deviceInfo = deviceInfo.value,
            testResults = orderedResults,
            projectionSummary = "${projection.connectionType.label} (displays=${projection.displays.size}, secondary=${projection.hasSecondaryDisplay})",
            parkedSummary = "${parked.parkedStatus.label} (${parked.lastLifecycleEvent})"
        )
    }

    fun buildApproachCards(results: Map<ProbeTestId, ProbeTestResult>): Pair<IntegrationApproachInfo, IntegrationApproachInfo> {
        val carLauncherResult = results[ProbeTestId.CAR_LAUNCHER_INTENT_DISCOVERY]?.status?.label ?: "NOT TESTED"
        val appBrowserResult = results[ProbeTestId.APP_BROWSER_INTENT_DISCOVERY]?.status?.label ?: "NOT TESTED"

        val officialCard = IntegrationApproachInfo(
            title = "Approach A — Official Android Auto",
            subtitle = "CAR_LAUNCHER, APP_BROWSER & CarConnection",
            researchStatus = "Documented: Browsers unsupported on projected Android Auto",
            primaryFocus = "Android 15+ Parked Apps (Games) & CarConnection API",
            lastTestResult = "CAR_LAUNCHER: $carLauncherResult • APP_BROWSER: $appBrowserResult",
            keyFindings = listOf(
                "CarConnection reliably detects projection vs disconnected state.",
                "CAR_LAUNCHER is for Android 15+ parked apps (Games); sideloaded APKs face Play provenance checks (Android 14+).",
                "APP_BROWSER targets AAOS parked browsers, not projected Android Auto."
            ),
            limitationsOrQuestions = listOf(
                "Physical factory head-unit test needed to verify whether gearhead filters CarLauncherProbeActivity on Android 17."
            )
        )

        val workaroundCard = IntegrationApproachInfo(
            title = "Approach B — Workaround Ecosystem",
            subtitle = "Fermata Auto, CarStream, Screen2Auto, AAAD",
            researchStatus = "Analyzed: Blocked on stock unrooted Android 14–17",
            primaryFocus = "Fermata Auto (GPL-3.0, legacy CarActivityService)",
            lastTestResult = "Not executed (No unsafe bypasses in Phase 0)",
            keyFindings = listOf(
                "Fermata Auto uses legacy CarActivityService + WebView/VLC.",
                "KingInstaller / AAAD installer spoofing was patched in Android 14+.",
                "Modern usage typically requires root (Magisk + LSPosed) or hardware proxy dongles (AAWireless)."
            ),
            limitationsOrQuestions = listOf(
                "GPL-3.0 copyleft & root/Accessibility dependencies make direct reuse unsuitable.",
                "Evaluate external projection hardware only if official path is blocked on physical HU."
            )
        )

        return officialCard to workaroundCard
    }
}
