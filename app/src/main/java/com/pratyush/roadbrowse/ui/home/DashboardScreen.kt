package com.pratyush.roadbrowse.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pratyush.roadbrowse.car.ParkedStateSnapshot
import com.pratyush.roadbrowse.car.ProjectionState
import com.pratyush.roadbrowse.diagnostics.DeviceInfo
import com.pratyush.roadbrowse.diagnostics.DiagnosticLogEntry
import com.pratyush.roadbrowse.diagnostics.IntegrationApproachInfo
import com.pratyush.roadbrowse.diagnostics.ProbeTestId
import com.pratyush.roadbrowse.diagnostics.ProbeTestResult
import com.pratyush.roadbrowse.ui.components.AutomotiveCard
import com.pratyush.roadbrowse.ui.components.ConnectionStatusPill
import com.pratyush.roadbrowse.ui.components.KeyValueRow
import com.pratyush.roadbrowse.ui.components.StatusBadge
import com.pratyush.roadbrowse.ui.diagnostics.DiagnosticLogPanel
import com.pratyush.roadbrowse.ui.theme.AutoAccent
import com.pratyush.roadbrowse.ui.theme.CharcoalBorder
import com.pratyush.roadbrowse.ui.theme.CharcoalSurface
import com.pratyush.roadbrowse.ui.theme.CharcoalSurfaceElevated
import com.pratyush.roadbrowse.ui.theme.TextMuted

@Composable
fun DashboardScreen(
    deviceInfo: DeviceInfo,
    projectionState: ProjectionState,
    parkedState: ParkedStateSnapshot,
    testResults: Map<ProbeTestId, ProbeTestResult>,
    logs: List<DiagnosticLogEntry>,
    approachCards: Pair<IntegrationApproachInfo, IntegrationApproachInfo>,
    onRunAllTests: () -> Unit,
    onRunSingleTest: (ProbeTestId) -> Unit,
    onRefreshDeviceInfo: () -> Unit,
    onOpenWebView: () -> Unit,
    onCopyReport: () -> Unit,
    onExportReport: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // A. Header
        DashboardHeader(
            appVersion = "${deviceInfo.appVersion} (Phase 0)",
            projectionState = projectionState
        )

        // F. Test Controls
        TestControlsBar(
            onRunAllTests = onRunAllTests,
            onRefreshDeviceInfo = onRefreshDeviceInfo,
            onExportReport = onExportReport,
            onOpenWebView = onOpenWebView
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 720.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        DeviceInfoCard(deviceInfo = deviceInfo, parkedState = parkedState)
                        ApproachCard(info = approachCards.first)
                        ApproachCard(info = approachCards.second)
                    }
                    Column(
                        modifier = Modifier.weight(1.15f),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        IntegrationTestsCard(
                            testResults = testResults,
                            onRunSingleTest = onRunSingleTest
                        )
                        DiagnosticLogPanel(
                            logs = logs,
                            onClearLogs = onClearLogs,
                            onCopyReport = onCopyReport,
                            onExportReport = onExportReport
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    DeviceInfoCard(deviceInfo = deviceInfo, parkedState = parkedState)
                    IntegrationTestsCard(
                        testResults = testResults,
                        onRunSingleTest = onRunSingleTest
                    )
                    ApproachCard(info = approachCards.first)
                    ApproachCard(info = approachCards.second)
                    DiagnosticLogPanel(
                        logs = logs,
                        onClearLogs = onClearLogs,
                        onCopyReport = onCopyReport,
                        onExportReport = onExportReport
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardHeader(
    appVersion: String,
    projectionState: ProjectionState
) {
    Surface(
        color = CharcoalSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, CharcoalBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.DirectionsCar,
                            contentDescription = "RoadBrowse",
                            tint = AutoAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "RoadBrowse",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "v$appVersion • Compatibility Probe",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            ConnectionStatusPill(connectionType = projectionState.connectionType)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TestControlsBar(
    onRunAllTests: () -> Unit,
    onRefreshDeviceInfo: () -> Unit,
    onExportReport: () -> Unit,
    onOpenWebView: () -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onRunAllTests,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AutoAccent)
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Run All Tests")
        }

        OutlinedButton(
            onClick = onOpenWebView,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CharcoalBorder)
        ) {
            Icon(
                imageVector = Icons.Default.Language,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("WebView Experiment")
        }

        OutlinedButton(
            onClick = onRefreshDeviceInfo,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CharcoalBorder)
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Refresh Info")
        }

        OutlinedButton(
            onClick = onExportReport,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CharcoalBorder)
        ) {
            Icon(
                imageVector = Icons.Default.Share,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Export Report")
        }
    }
}

@Composable
private fun DeviceInfoCard(
    deviceInfo: DeviceInfo,
    parkedState: ParkedStateSnapshot
) {
    AutomotiveCard(
        title = "Device Information",
        subtitle = "Local platform & Android Auto host snapshot"
    ) {
        KeyValueRow("Android Version", deviceInfo.androidVersion)
        KeyValueRow("SDK Version", "API ${deviceInfo.sdkVersion}")
        KeyValueRow("Manufacturer", deviceInfo.manufacturer)
        KeyValueRow("Model", deviceInfo.model)
        KeyValueRow(
            "Android Auto",
            if (deviceInfo.androidAutoAvailable) "Available (${deviceInfo.androidAutoVersion})"
            else "Unavailable"
        )
        KeyValueRow("App Version", "${deviceInfo.appVersion} (${deviceInfo.appVersionCode})")
        KeyValueRow("Installer Source", deviceInfo.installerPackage)
        KeyValueRow("WebView Provider", deviceInfo.webViewVersion)
        KeyValueRow("Parked State", parkedState.parkedStatus.label)
    }
}

@Composable
private fun IntegrationTestsCard(
    testResults: Map<ProbeTestId, ProbeTestResult>,
    onRunSingleTest: (ProbeTestId) -> Unit
) {
    AutomotiveCard(
        title = "Integration Tests",
        subtitle = "Legitimate public API probes • Never fakes eligibility"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ProbeTestId.entries.forEach { testId ->
                val result = testResults[testId] ?: ProbeTestResult(id = testId)
                IntegrationTestRow(
                    result = result,
                    onRun = { onRunSingleTest(testId) }
                )
            }
        }
    }
}

@Composable
private fun IntegrationTestRow(
    result: ProbeTestResult,
    onRun: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Surface(
        color = CharcoalSurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CharcoalBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.id.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = result.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    StatusBadge(status = result.status)
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = onRun,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(26.dp)
                    ) {
                        Text("Run", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HorizontalDivider(color = CharcoalBorder)
                    Text(
                        text = result.id.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                    if (result.technicalDetails.isNotBlank()) {
                        Text(
                            text = "Details: ${result.technicalDetails}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!result.failureReason.isNullOrBlank()) {
                        Text(
                            text = "Note: ${result.failureReason}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ApproachCard(info: IntegrationApproachInfo) {
    AutomotiveCard(
        title = info.title,
        subtitle = info.subtitle
    ) {
        KeyValueRow("Research Status", info.researchStatus)
        KeyValueRow("Platform Focus", info.primaryFocus)
        KeyValueRow("Last Result", info.lastTestResult)

        HorizontalDivider(color = CharcoalBorder)

        Text(
            text = "Findings",
            style = MaterialTheme.typography.labelMedium,
            color = AutoAccent
        )
        info.keyFindings.forEach { finding ->
            Text(
                text = "• $finding",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            text = "Limitations & Open Questions",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        info.limitationsOrQuestions.forEach { item ->
            Text(
                text = "• $item",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
