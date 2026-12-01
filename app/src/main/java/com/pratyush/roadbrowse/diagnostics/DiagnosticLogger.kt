package com.pratyush.roadbrowse.diagnostics

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/**
 * In-memory session logger and plain-text diagnostic report exporter.
 * Never transmits any data off-device.
 */
object DiagnosticLogger {

    private const val MAX_LOG_ENTRIES = 500
    private val idGenerator = AtomicLong(1L)

    private val _logs = MutableStateFlow<List<DiagnosticLogEntry>>(emptyList())
    val logs: StateFlow<List<DiagnosticLogEntry>> = _logs.asStateFlow()

    fun log(
        level: LogLevel,
        testName: String,
        status: TestStatus? = null,
        message: String,
        details: String = ""
    ) {
        val entry = DiagnosticLogEntry(
            id = idGenerator.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            level = level,
            testName = testName,
            status = status,
            message = message,
            details = details
        )
        _logs.update { current ->
            val updated = listOf(entry) + current
            if (updated.size > MAX_LOG_ENTRIES) updated.take(MAX_LOG_ENTRIES) else updated
        }
    }

    fun clear() {
        _logs.value = emptyList()
        log(
            level = LogLevel.INFO,
            testName = "Diagnostics",
            message = "Diagnostic logs cleared."
        )
    }

    fun formatTimestamp(timestampMs: Long): String {
        if (timestampMs <= 0L) return "--:--:--"
        val sdf = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
        return sdf.format(Date(timestampMs))
    }

    fun formatFullTimestamp(timestampMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US)
        return sdf.format(Date(timestampMs))
    }

    fun buildPlainTextReport(
        deviceInfo: DeviceInfo,
        testResults: List<ProbeTestResult>,
        projectionSummary: String,
        parkedSummary: String
    ): String {
        val sb = StringBuilder()
        sb.appendLine("====================================================")
        sb.appendLine("ROADBROWSE PHASE 0 — DIAGNOSTIC REPORT")
        sb.appendLine("Generated: ${formatFullTimestamp(System.currentTimeMillis())}")
        sb.appendLine("====================================================")
        sb.appendLine()
        sb.appendLine("[DEVICE INFORMATION]")
        sb.appendLine("Android Version    : ${deviceInfo.androidVersion} (API ${deviceInfo.sdkVersion})")
        sb.appendLine("Device             : ${deviceInfo.manufacturer} ${deviceInfo.model}")
        sb.appendLine("Android Auto Host  : ${if (deviceInfo.androidAutoAvailable) "Installed (${deviceInfo.androidAutoVersion})" else "Not Installed"}")
        sb.appendLine("App Version        : ${deviceInfo.appVersion} (${deviceInfo.appVersionCode})")
        sb.appendLine("Installer Source   : ${deviceInfo.installerPackage}")
        sb.appendLine("WebView Provider   : ${deviceInfo.webViewVersion}")
        sb.appendLine("Projection State   : $projectionSummary")
        sb.appendLine("Parked State       : $parkedSummary")
        sb.appendLine()
        sb.appendLine("[INTEGRATION PROBE RESULTS]")
        testResults.forEachIndexed { index, result ->
            sb.appendLine("${index + 1}. ${result.id.title} -> [${result.status.label}]")
            sb.appendLine("   Summary: ${result.summary}")
            if (result.technicalDetails.isNotBlank()) {
                sb.appendLine("   Details: ${result.technicalDetails.replace("\n", " | ")}")
            }
            if (!result.failureReason.isNullOrBlank()) {
                sb.appendLine("   Reason : ${result.failureReason}")
            }
        }
        sb.appendLine()
        sb.appendLine("[DIAGNOSTIC LOGS (LATEST FIRST)]")
        val currentLogs = _logs.value
        if (currentLogs.isEmpty()) {
            sb.appendLine("(No logs recorded)")
        } else {
            currentLogs.forEach { entry ->
                val statusTag = entry.status?.let { " [${it.label}]" } ?: ""
                sb.appendLine("${formatTimestamp(entry.timestampMs)} [${entry.level.label}] ${entry.testName}$statusTag: ${entry.message}")
                if (entry.details.isNotBlank()) {
                    sb.appendLine("    ${entry.details.replace("\n", "\n    ")}")
                }
            }
        }
        sb.appendLine("====================================================")
        return sb.toString()
    }
}
