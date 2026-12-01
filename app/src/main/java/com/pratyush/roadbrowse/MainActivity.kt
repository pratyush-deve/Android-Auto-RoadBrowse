package com.pratyush.roadbrowse

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pratyush.roadbrowse.browser.BrowserPlaceholderScreen
import com.pratyush.roadbrowse.diagnostics.DiagnosticLogger
import com.pratyush.roadbrowse.diagnostics.LogLevel
import com.pratyush.roadbrowse.ui.home.DashboardScreen
import com.pratyush.roadbrowse.ui.home.RoadBrowseViewModel
import com.pratyush.roadbrowse.ui.theme.RoadBrowseTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RoadBrowseTheme {
                val viewModel: RoadBrowseViewModel = viewModel()
                val deviceInfo by viewModel.deviceInfo.collectAsState()
                val projectionState by viewModel.projectionState.collectAsState()
                val parkedState by viewModel.parkedState.collectAsState()
                val testResults by viewModel.testResults.collectAsState()
                val logs by viewModel.logs.collectAsState()

                var showWebView by remember { mutableStateOf(false) }
                val snackbarHostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()

                val copyReport = {
                    val report = viewModel.buildPlainTextReport()
                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("RoadBrowse Report", report))
                    DiagnosticLogger.log(
                        level = LogLevel.INFO,
                        testName = "ReportExport",
                        message = "Diagnostic report copied to clipboard."
                    )
                    scope.launch {
                        snackbarHostState.showSnackbar("Diagnostic report copied to clipboard.")
                    }
                    Unit
                }

                val exportReport = {
                    val report = viewModel.buildPlainTextReport()
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "RoadBrowse Phase 0 Diagnostic Report")
                        putExtra(Intent.EXTRA_TEXT, report)
                    }
                    startActivity(Intent.createChooser(shareIntent, "Export Diagnostic Report"))
                    DiagnosticLogger.log(
                        level = LogLevel.INFO,
                        testName = "ReportExport",
                        message = "Launched plain-text diagnostic report share sheet."
                    )
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
                ) { innerPadding ->
                    if (showWebView) {
                        BrowserPlaceholderScreen(
                            onClose = { showWebView = false },
                            modifier = Modifier.padding(innerPadding)
                        )
                    } else {
                        val approachCards = viewModel.buildApproachCards(testResults)
                        DashboardScreen(
                            deviceInfo = deviceInfo,
                            projectionState = projectionState,
                            parkedState = parkedState,
                            testResults = testResults,
                            logs = logs,
                            approachCards = approachCards,
                            onRunAllTests = viewModel::runAllTests,
                            onRunSingleTest = viewModel::runSingleTest,
                            onRefreshDeviceInfo = viewModel::refreshDeviceInfo,
                            onOpenWebView = { showWebView = true },
                            onCopyReport = copyReport,
                            onExportReport = exportReport,
                            onClearLogs = viewModel::clearLogs,
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            }
        }
    }
}
