package com.pratyush.roadbrowse.car

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.webkit.WebViewCompat
import com.pratyush.roadbrowse.diagnostics.DeviceInfo
import com.pratyush.roadbrowse.diagnostics.DiagnosticLogger
import com.pratyush.roadbrowse.diagnostics.LogLevel
import com.pratyush.roadbrowse.diagnostics.ProbeTestId
import com.pratyush.roadbrowse.diagnostics.ProbeTestResult
import com.pratyush.roadbrowse.diagnostics.TestStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Executes the 8 Phase 0 Android Auto compatibility probe tests using
 * only legitimate, public Android and AndroidX APIs.
 */
class AutoCompatibilityProbe(
    private val context: Context,
    private val carLaunchManager: CarLaunchManager,
    private val projectionStateManager: ProjectionStateManager,
    private val parkedStateHandler: ParkedStateHandler
) {

    private val _results = MutableStateFlow(
        ProbeTestId.entries.associateWith { id -> ProbeTestResult(id = id) }
    )
    val results: StateFlow<Map<ProbeTestId, ProbeTestResult>> = _results.asStateFlow()

    fun collectDeviceInfo(): DeviceInfo {
        val aaDetails = carLaunchManager.getAndroidAutoPackageDetails()
        val pm = context.packageManager
        val appPackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0)
        }
        val appVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            appPackageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            appPackageInfo.versionCode.toLong()
        }
        val webViewPkg = WebViewCompat.getCurrentWebViewPackage(context)
        val webViewText = if (webViewPkg != null) {
            "${webViewPkg.packageName} (${webViewPkg.versionName ?: "unknown"})"
        } else {
            "Unavailable"
        }

        return DeviceInfo(
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkVersion = Build.VERSION.SDK_INT,
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            androidAutoAvailable = aaDetails.installed && aaDetails.enabled,
            androidAutoVersion = if (aaDetails.installed) {
                "${aaDetails.versionName} (${aaDetails.versionCode})"
            } else {
                "Not Installed"
            },
            appVersion = appPackageInfo.versionName ?: "1.0",
            appVersionCode = appVersionCode,
            installerPackage = carLaunchManager.getInstallerPackageName(context.packageName),
            webViewVersion = webViewText
        )
    }

    fun runAllTests() {
        DiagnosticLogger.log(
            level = LogLevel.INFO,
            testName = "ProbeRunner",
            message = "Running all ${ProbeTestId.entries.size} compatibility probe tests..."
        )
        ProbeTestId.entries.forEach { runTest(it) }
    }

    fun runTest(testId: ProbeTestId): ProbeTestResult {
        val result = when (testId) {
            ProbeTestId.ANDROID_AUTO_AVAILABILITY -> testAndroidAutoAvailability()
            ProbeTestId.ANDROID_AUTO_PACKAGE_DETECTION -> testAndroidAutoPackageDetection()
            ProbeTestId.CAR_LAUNCHER_INTENT_DISCOVERY -> testCarLauncherDiscovery()
            ProbeTestId.APP_BROWSER_INTENT_DISCOVERY -> testAppBrowserDiscovery()
            ProbeTestId.BROWSER_ACTIVITY_LAUNCH_AVAILABILITY -> testBrowserActivityLaunch()
            ProbeTestId.WEBVIEW_AVAILABILITY -> testWebViewAvailability()
            ProbeTestId.CONNECTION_STATE_DETECTION -> testConnectionStateDetection()
            ProbeTestId.PROJECTION_LIFECYCLE_OBSERVATION -> testProjectionLifecycleObservation()
        }

        _results.update { current -> current + (testId to result) }
        DiagnosticLogger.log(
            level = when (result.status) {
                TestStatus.FAIL -> LogLevel.ERROR
                TestStatus.UNSUPPORTED, TestStatus.INCONCLUSIVE -> LogLevel.WARN
                else -> LogLevel.INFO
            },
            testName = testId.title,
            status = result.status,
            message = result.summary,
            details = listOfNotNull(
                result.technicalDetails.takeIf { it.isNotBlank() },
                result.failureReason?.let { "Reason: $it" }
            ).joinToString("\n")
        )
        return result
    }

    private fun testAndroidAutoAvailability(): ProbeTestResult {
        val aa = carLaunchManager.getAndroidAutoPackageDetails()
        val now = System.currentTimeMillis()
        return if (aa.installed && aa.enabled) {
            ProbeTestResult(
                id = ProbeTestId.ANDROID_AUTO_AVAILABILITY,
                status = TestStatus.PASS,
                summary = "Android Auto host is installed and enabled.",
                technicalDetails = "Package: ${CarLaunchManager.ANDROID_AUTO_PACKAGE}, enabled=${aa.enabled}",
                timestampMs = now
            )
        } else if (aa.installed) {
            ProbeTestResult(
                id = ProbeTestId.ANDROID_AUTO_AVAILABILITY,
                status = TestStatus.FAIL,
                summary = "Android Auto package is installed but disabled.",
                failureReason = "Package ${CarLaunchManager.ANDROID_AUTO_PACKAGE} has enabled=false.",
                timestampMs = now
            )
        } else {
            ProbeTestResult(
                id = ProbeTestId.ANDROID_AUTO_AVAILABILITY,
                status = TestStatus.UNSUPPORTED,
                summary = "Android Auto host package is not installed on this device.",
                failureReason = "Missing ${CarLaunchManager.ANDROID_AUTO_PACKAGE}.",
                timestampMs = now
            )
        }
    }

    private fun testAndroidAutoPackageDetection(): ProbeTestResult {
        val aa = carLaunchManager.getAndroidAutoPackageDetails()
        val now = System.currentTimeMillis()
        return if (aa.installed) {
            ProbeTestResult(
                id = ProbeTestId.ANDROID_AUTO_PACKAGE_DETECTION,
                status = TestStatus.PASS,
                summary = "Detected gearhead ${aa.versionName} (code ${aa.versionCode}).",
                technicalDetails = "Installer: ${aa.installerPackage}, enabled=${aa.enabled}",
                timestampMs = now
            )
        } else {
            ProbeTestResult(
                id = ProbeTestId.ANDROID_AUTO_PACKAGE_DETECTION,
                status = TestStatus.FAIL,
                summary = "Could not detect Android Auto package.",
                failureReason = "${CarLaunchManager.ANDROID_AUTO_PACKAGE} not found via PackageManager.",
                timestampMs = now
            )
        }
    }

    private fun testCarLauncherDiscovery(): ProbeTestResult {
        val matches = carLaunchManager.queryCategoryActivities(CarLaunchManager.CATEGORY_CAR_LAUNCHER)
        val ownResolved = carLaunchManager.isOwnCarProbeComponentResolved()
        val ownInstaller = carLaunchManager.getInstallerPackageName(context.packageName)
        val now = System.currentTimeMillis()

        // Never mark PASS merely because PackageManager resolves CAR_LAUNCHER locally.
        return if (ownResolved) {
            ProbeTestResult(
                id = ProbeTestId.CAR_LAUNCHER_INTENT_DISCOVERY,
                status = TestStatus.INCONCLUSIVE,
                summary = "Local manifest resolves CAR_LAUNCHER (${matches.size} total), but head-unit eligibility is unverified.",
                technicalDetails = "CarLauncherProbeActivity resolved locally. App installer='$ownInstaller'. " +
                    "On Android 14–17, gearhead filters sideloaded APKs and restricts parked apps by category/Play provenance.",
                failureReason = "Requires physical head-unit verification; local resolution != Android Auto eligibility.",
                timestampMs = now
            )
        } else {
            ProbeTestResult(
                id = ProbeTestId.CAR_LAUNCHER_INTENT_DISCOVERY,
                status = TestStatus.FAIL,
                summary = "CarLauncherProbeActivity did not resolve for CAR_LAUNCHER.",
                technicalDetails = "Other CAR_LAUNCHER matches found: ${matches.size}",
                failureReason = "Probe activity missing or disabled in AndroidManifest.xml.",
                timestampMs = now
            )
        }
    }

    private fun testAppBrowserDiscovery(): ProbeTestResult {
        val matches = carLaunchManager.queryCategoryActivities(CarLaunchManager.CATEGORY_APP_BROWSER)
        val projectionType = projectionStateManager.state.value.connectionType
        val now = System.currentTimeMillis()

        return if (projectionType == ProjectionConnectionType.NATIVE_AAOS) {
            ProbeTestResult(
                id = ProbeTestId.APP_BROWSER_INTENT_DISCOVERY,
                status = TestStatus.INCONCLUSIVE,
                summary = "Running on AAOS native; APP_BROWSER resolved ${matches.size} local browser(s).",
                technicalDetails = "AAOS supports parked browsers in beta, but RoadBrowse Phase 0 does not register APP_BROWSER.",
                timestampMs = now
            )
        } else {
            ProbeTestResult(
                id = ProbeTestId.APP_BROWSER_INTENT_DISCOVERY,
                status = TestStatus.UNSUPPORTED,
                summary = "APP_BROWSER is unsupported for projected Android Auto browsers (${matches.size} phone browsers resolved).",
                technicalDetails = "Official Android for Cars docs classify web browsers as unsupported on projected Android Auto.",
                failureReason = "Android Auto host does not launch arbitrary APP_BROWSER activities.",
                timestampMs = now
            )
        }
    }

    private fun testBrowserActivityLaunch(): ProbeTestResult {
        val launchRecord = carLaunchManager.probeLaunchRecord.value
        val now = System.currentTimeMillis()
        return if (launchRecord.launchedOnCarDisplay) {
            ProbeTestResult(
                id = ProbeTestId.BROWSER_ACTIVITY_LAUNCH_AVAILABILITY,
                status = TestStatus.PASS,
                summary = "CarLauncherProbeActivity was launched on non-default display ${launchRecord.lastDisplayId}.",
                technicalDetails = "Display: ${launchRecord.lastDisplayName ?: "unknown"}, lastEvent=${launchRecord.lastEvent}",
                timestampMs = now
            )
        } else {
            ProbeTestResult(
                id = ProbeTestId.BROWSER_ACTIVITY_LAUNCH_AVAILABILITY,
                status = TestStatus.INCONCLUSIVE,
                summary = "Phone WebView activity is launchable; car head-unit launch has NOT been observed.",
                technicalDetails = "Last probe event: ${launchRecord.lastEvent}. Connect to factory head unit to verify launcher visibility.",
                failureReason = "No car-display launch recorded in current session.",
                timestampMs = now
            )
        }
    }

    private fun testWebViewAvailability(): ProbeTestResult {
        val webViewPkg = WebViewCompat.getCurrentWebViewPackage(context)
        val now = System.currentTimeMillis()
        return if (webViewPkg != null) {
            ProbeTestResult(
                id = ProbeTestId.WEBVIEW_AVAILABILITY,
                status = TestStatus.PASS,
                summary = "WebView available: ${webViewPkg.packageName} ${webViewPkg.versionName ?: ""}".trim(),
                technicalDetails = "Verified via WebViewCompat.getCurrentWebViewPackage().",
                timestampMs = now
            )
        } else {
            ProbeTestResult(
                id = ProbeTestId.WEBVIEW_AVAILABILITY,
                status = TestStatus.FAIL,
                summary = "No WebView provider package available on this device.",
                failureReason = "WebViewCompat.getCurrentWebViewPackage() returned null.",
                timestampMs = now
            )
        }
    }

    private fun testConnectionStateDetection(): ProbeTestResult {
        val projection = projectionStateManager.state.value
        val now = System.currentTimeMillis()
        return if (projection.observerActive && projection.connectionType != ProjectionConnectionType.UNKNOWN) {
            ProbeTestResult(
                id = ProbeTestId.CONNECTION_STATE_DETECTION,
                status = TestStatus.PASS,
                summary = "CarConnection active: ${projection.connectionType.label}",
                technicalDetails = "Raw CarConnection code=${projection.rawConnectionCode}, displays=${projection.displays.size}",
                timestampMs = now
            )
        } else if (projection.observerActive) {
            ProbeTestResult(
                id = ProbeTestId.CONNECTION_STATE_DETECTION,
                status = TestStatus.INCONCLUSIVE,
                summary = "CarConnection observer active, but state is currently UNKNOWN.",
                technicalDetails = "Raw code=${projection.rawConnectionCode}",
                failureReason = "CarConnection has not emitted a known connection state yet.",
                timestampMs = now
            )
        } else {
            ProbeTestResult(
                id = ProbeTestId.CONNECTION_STATE_DETECTION,
                status = TestStatus.FAIL,
                summary = "CarConnection observer is not active.",
                failureReason = "ProjectionStateManager failed to bind CarConnection.",
                timestampMs = now
            )
        }
    }

    private fun testProjectionLifecycleObservation(): ProbeTestResult {
        projectionStateManager.refreshDisplays(null)
        val projection = projectionStateManager.state.value
        val parked = parkedStateHandler.state.value
        val now = System.currentTimeMillis()

        return if (parked.lifecycleObserverActive && projection.observerActive) {
            ProbeTestResult(
                id = ProbeTestId.PROJECTION_LIFECYCLE_OBSERVATION,
                status = TestStatus.PASS,
                summary = "Lifecycle & DisplayManager active; ParkedState=${parked.parkedStatus.name}.",
                technicalDetails = "Displays=${projection.displays.size} (secondary=${projection.hasSecondaryDisplay}), " +
                    "lastLifecycle=${parked.lastLifecycleEvent}, parkedSignal=${parked.signalSource}",
                timestampMs = now
            )
        } else {
            ProbeTestResult(
                id = ProbeTestId.PROJECTION_LIFECYCLE_OBSERVATION,
                status = TestStatus.FAIL,
                summary = "Lifecycle or display observer is inactive.",
                failureReason = "lifecycleActive=${parked.lifecycleObserverActive}, displayActive=${projection.observerActive}",
                timestampMs = now
            )
        }
    }
}
