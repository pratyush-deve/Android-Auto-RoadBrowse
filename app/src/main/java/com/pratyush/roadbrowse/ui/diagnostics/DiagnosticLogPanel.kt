package com.pratyush.roadbrowse.ui.diagnostics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pratyush.roadbrowse.diagnostics.DiagnosticLogEntry
import com.pratyush.roadbrowse.diagnostics.DiagnosticLogger
import com.pratyush.roadbrowse.diagnostics.LogLevel
import com.pratyush.roadbrowse.ui.components.AutomotiveCard
import com.pratyush.roadbrowse.ui.components.StatusBadge
import com.pratyush.roadbrowse.ui.theme.AutoAccent
import com.pratyush.roadbrowse.ui.theme.CharcoalBorder
import com.pratyush.roadbrowse.ui.theme.CharcoalSurfaceElevated
import com.pratyush.roadbrowse.ui.theme.StatusFail
import com.pratyush.roadbrowse.ui.theme.StatusInconclusive
import com.pratyush.roadbrowse.ui.theme.TextMuted

@Composable
fun DiagnosticLogPanel(
    logs: List<DiagnosticLogEntry>,
    onClearLogs: () -> Unit,
    onCopyReport: () -> Unit,
    onExportReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    AutomotiveCard(
        title = "Diagnostic Log Panel",
        subtitle = "${logs.size} session event(s) • Local only",
        headerAction = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCopyReport) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy report",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onExportReport) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Export report",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onClearLogs) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Clear logs",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        modifier = modifier
    ) {
        if (logs.isEmpty()) {
            Text(
                text = "No diagnostic logs recorded yet. Run a compatibility probe to inspect events.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                logs.take(40).forEach { entry ->
                    DiagnosticLogRow(entry = entry)
                }
            }
        }
    }
}

@Composable
private fun DiagnosticLogRow(entry: DiagnosticLogEntry) {
    var expanded by remember { mutableStateOf(false) }
    val levelColor = when (entry.level) {
        LogLevel.ERROR -> StatusFail
        LogLevel.WARN -> StatusInconclusive
        LogLevel.INFO -> AutoAccent
        LogLevel.DEBUG -> TextMuted
    }

    Surface(
        color = CharcoalSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, CharcoalBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = entry.details.isNotBlank()) { expanded = !expanded }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = DiagnosticLogger.formatTimestamp(entry.timestampMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = entry.level.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = levelColor
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = entry.testName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    entry.status?.let { status ->
                        StatusBadge(status = status)
                    }
                    if (entry.details.isNotBlank()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Expand details",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AnimatedVisibility(visible = expanded && entry.details.isNotBlank()) {
                Text(
                    text = entry.details,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}
