package com.pratyush.roadbrowse.diagnostics

/**
 * Outcome status for each Android Auto compatibility probe test.
 */
enum class TestStatus(val label: String) {
    PASS("PASS"),
    FAIL("FAIL"),
    UNSUPPORTED("UNSUPPORTED"),
    NOT_TESTED("NOT TESTED"),
    INCONCLUSIVE("INCONCLUSIVE")
}

/**
 * Severity level for diagnostic log entries.
 */
enum class LogLevel(val label: String) {
    INFO("INFO"),
    WARN("WARN"),
    ERROR("ERROR"),
    DEBUG("DEBUG")
}

/**
 * Identifiers for the 8 required Phase 0 integration tests.
 */
enum class ProbeTestId(val title: String, val description: String) {
    ANDROID_AUTO_AVAILABILITY(
        title = "Android Auto Availability",
        description = "Checks whether the Android Auto host (gearhead) is present and enabled on this device."
    ),
    ANDROID_AUTO_PACKAGE_DETECTION(
        title = "Android Auto Package Detection",
        description = "Inspects com.google.android.projection.gearhead version, target SDK, and install provenance."
    ),
    CAR_LAUNCHER_INTENT_DISCOVERY(
        title = "CAR_LAUNCHER Intent Discovery",
        description = "Queries local PackageManager resolution for android.intent.category.CAR_LAUNCHER."
    ),
    APP_BROWSER_INTENT_DISCOVERY(
        title = "APP_BROWSER Intent Discovery",
        description = "Evaluates android.intent.category.APP_BROWSER resolution and Android Auto vs AAOS applicability."
    ),
    BROWSER_ACTIVITY_LAUNCH_AVAILABILITY(
        title = "Browser Activity Launch Availability",
        description = "Checks phone-side browser launch readiness and whether a car-display launch has been observed."
    ),
    WEBVIEW_AVAILABILITY(
        title = "WebView Availability",
        description = "Verifies Android System WebView / Chromium provider availability and version via WebViewCompat."
    ),
    CONNECTION_STATE_DETECTION(
        title = "Android Auto Connection-State Detection",
        description = "Observes CarConnection API state (NOT_CONNECTED, PROJECTION, NATIVE, or UNKNOWN)."
    ),
    PROJECTION_LIFECYCLE_OBSERVATION(
        title = "Projection Lifecycle Observation",
        description = "Verifies DisplayManager, ProcessLifecycleOwner, and ParkedStateHandler observation."
    )
}

/**
 * Structured result for a single probe test.
 */
data class ProbeTestResult(
    val id: ProbeTestId,
    val status: TestStatus = TestStatus.NOT_TESTED,
    val summary: String = "Not yet executed.",
    val technicalDetails: String = "",
    val failureReason: String? = null,
    val timestampMs: Long = 0L
)

/**
 * Single timestamped diagnostic log entry.
 */
data class DiagnosticLogEntry(
    val id: Long,
    val timestampMs: Long,
    val level: LogLevel,
    val testName: String,
    val status: TestStatus?,
    val message: String,
    val details: String = ""
)

/**
 * Snapshot of device and application environment metadata.
 */
data class DeviceInfo(
    val androidVersion: String,
    val sdkVersion: Int,
    val manufacturer: String,
    val model: String,
    val androidAutoAvailable: Boolean,
    val androidAutoVersion: String,
    val appVersion: String,
    val appVersionCode: Long,
    val installerPackage: String,
    val webViewVersion: String
)

/**
 * Summary card model for Approach A (Official) and Approach B (Workarounds).
 */
data class IntegrationApproachInfo(
    val title: String,
    val subtitle: String,
    val researchStatus: String,
    val primaryFocus: String,
    val lastTestResult: String,
    val keyFindings: List<String>,
    val limitationsOrQuestions: List<String>
)
