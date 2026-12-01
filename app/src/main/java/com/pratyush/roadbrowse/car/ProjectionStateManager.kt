package com.pratyush.roadbrowse.car

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display
import androidx.car.app.connection.CarConnection
import androidx.lifecycle.Observer
import com.pratyush.roadbrowse.diagnostics.DiagnosticLogger
import com.pratyush.roadbrowse.diagnostics.LogLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Distinct car projection states reported via Jetpack CarConnection.
 */
enum class ProjectionConnectionType(val label: String) {
    UNKNOWN("Unknown"),
    NOT_CONNECTED("Disconnected"),
    PROJECTION_ANDROID_AUTO("Connected (Android Auto)"),
    NATIVE_AAOS("Connected (Android Automotive OS)")
}

data class DisplaySnapshot(
    val displayId: Int,
    val name: String,
    val widthPx: Int,
    val heightPx: Int,
    val isDefaultDisplay: Boolean
)

data class ProjectionState(
    val connectionType: ProjectionConnectionType = ProjectionConnectionType.UNKNOWN,
    val rawConnectionCode: Int? = null,
    val displays: List<DisplaySnapshot> = emptyList(),
    val hasSecondaryDisplay: Boolean = false,
    val observerActive: Boolean = false,
    val lastUpdatedMs: Long = 0L
)

/**
 * Observes Android Auto / AAOS connection state via the official CarConnection API
 * and tracks active Android displays via DisplayManager.
 */
class ProjectionStateManager(private val context: Context) {

    private val _state = MutableStateFlow(ProjectionState())
    val state: StateFlow<ProjectionState> = _state.asStateFlow()

    private val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private var carConnection: CarConnection? = null
    private var started = false

    private val connectionObserver = Observer<Int> { rawType ->
        val mapped = when (rawType) {
            CarConnection.CONNECTION_TYPE_NOT_CONNECTED -> ProjectionConnectionType.NOT_CONNECTED
            CarConnection.CONNECTION_TYPE_PROJECTION -> ProjectionConnectionType.PROJECTION_ANDROID_AUTO
            CarConnection.CONNECTION_TYPE_NATIVE -> ProjectionConnectionType.NATIVE_AAOS
            else -> ProjectionConnectionType.UNKNOWN
        }
        val previous = _state.value.connectionType
        _state.value = _state.value.copy(
            connectionType = mapped,
            rawConnectionCode = rawType,
            lastUpdatedMs = System.currentTimeMillis()
        )
        if (previous != mapped) {
            DiagnosticLogger.log(
                level = LogLevel.INFO,
                testName = "ProjectionStateManager",
                message = "CarConnection state changed: ${previous.label} -> ${mapped.label}",
                details = "Raw CarConnection code: $rawType"
            )
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            refreshDisplays("Display added (id=$displayId)")
        }

        override fun onDisplayRemoved(displayId: Int) {
            refreshDisplays("Display removed (id=$displayId)")
        }

        override fun onDisplayChanged(displayId: Int) {
            refreshDisplays(null)
        }
    }

    fun startObserving() {
        if (started) return
        started = true

        refreshDisplays(null)
        displayManager.registerDisplayListener(displayListener, null)

        try {
            val connection = CarConnection(context)
            carConnection = connection
            connection.type.observeForever(connectionObserver)
            _state.value = _state.value.copy(observerActive = true)
            DiagnosticLogger.log(
                level = LogLevel.INFO,
                testName = "ProjectionStateManager",
                message = "Started CarConnection and DisplayManager observers."
            )
        } catch (t: Throwable) {
            _state.value = _state.value.copy(
                connectionType = ProjectionConnectionType.UNKNOWN,
                observerActive = false
            )
            DiagnosticLogger.log(
                level = LogLevel.WARN,
                testName = "ProjectionStateManager",
                message = "CarConnection observation failed: ${t.message}",
                details = t.stackTraceToString()
            )
        }
    }

    fun refreshDisplays(reason: String? = "Manual refresh") {
        val snapshots = displayManager.displays.map { display ->
            val mode = display.mode
            DisplaySnapshot(
                displayId = display.displayId,
                name = display.name ?: "Display ${display.displayId}",
                widthPx = mode.physicalWidth,
                heightPx = mode.physicalHeight,
                isDefaultDisplay = display.displayId == Display.DEFAULT_DISPLAY
            )
        }
        val hasSecondary = snapshots.any { !it.isDefaultDisplay }
        _state.value = _state.value.copy(
            displays = snapshots,
            hasSecondaryDisplay = hasSecondary,
            lastUpdatedMs = System.currentTimeMillis()
        )
        if (reason != null) {
            DiagnosticLogger.log(
                level = LogLevel.DEBUG,
                testName = "DisplayManager",
                message = "$reason — active displays: ${snapshots.size}",
                details = snapshots.joinToString("\n") {
                    "id=${it.displayId} (${it.name}) ${it.widthPx}x${it.heightPx} default=${it.isDefaultDisplay}"
                }
            )
        }
    }

    fun stopObserving() {
        if (!started) return
        started = false
        carConnection?.type?.removeObserver(connectionObserver)
        displayManager.unregisterDisplayListener(displayListener)
        _state.value = _state.value.copy(observerActive = false)
    }
}
