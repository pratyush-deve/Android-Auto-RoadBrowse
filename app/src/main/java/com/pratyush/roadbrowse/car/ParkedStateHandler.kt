package com.pratyush.roadbrowse.car

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.pratyush.roadbrowse.diagnostics.DiagnosticLogger
import com.pratyush.roadbrowse.diagnostics.LogLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Represents the vehicle's parked state as legitimately observable by the app.
 * Never claims PARKED unless a verified platform signal exists.
 */
enum class VehicleParkedStatus(val label: String) {
    UNKNOWN("Unknown (No Public Gear/Brake Signal)"),
    PARKED("Parked (Verified)"),
    MOVING("Moving / Distraction Restricted")
}

data class ParkedStateSnapshot(
    val parkedStatus: VehicleParkedStatus = VehicleParkedStatus.UNKNOWN,
    val appInForeground: Boolean = false,
    val signalSource: String = "None (Unprivileged projected apps cannot query vehicle gear/brake directly)",
    val lifecycleObserverActive: Boolean = false,
    val lastLifecycleEvent: String = "INITIALIZED",
    val lastUpdatedMs: Long = 0L
)

/**
 * Abstraction layer for parked-state and process lifecycle observation.
 * Future browser code depends on this interface rather than experimental car APIs.
 */
class ParkedStateHandler {

    private val _state = MutableStateFlow(ParkedStateSnapshot())
    val state: StateFlow<ParkedStateSnapshot> = _state.asStateFlow()

    private var observing = false

    private val lifecycleObserver = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            updateLifecycle(inForeground = true, event = "ON_START")
        }

        override fun onResume(owner: LifecycleOwner) {
            updateLifecycle(inForeground = true, event = "ON_RESUME")
        }

        override fun onPause(owner: LifecycleOwner) {
            updateLifecycle(inForeground = false, event = "ON_PAUSE")
        }

        override fun onStop(owner: LifecycleOwner) {
            updateLifecycle(inForeground = false, event = "ON_STOP")
        }
    }

    fun startObserving() {
        if (observing) return
        observing = true
        ProcessLifecycleOwner.get().lifecycle.addObserver(lifecycleObserver)
        _state.value = _state.value.copy(
            lifecycleObserverActive = true,
            lastUpdatedMs = System.currentTimeMillis()
        )
        DiagnosticLogger.log(
            level = LogLevel.INFO,
            testName = "ParkedStateHandler",
            message = "Lifecycle observer attached; parked state remains UNKNOWN (no public gear signal)."
        )
    }

    private fun updateLifecycle(inForeground: Boolean, event: String) {
        _state.value = _state.value.copy(
            appInForeground = inForeground,
            lastLifecycleEvent = event,
            lastUpdatedMs = System.currentTimeMillis()
        )
        DiagnosticLogger.log(
            level = LogLevel.DEBUG,
            testName = "ParkedStateHandler",
            message = "Process lifecycle event: $event (foreground=$inForeground)"
        )
    }

    fun stopObserving() {
        if (!observing) return
        observing = false
        ProcessLifecycleOwner.get().lifecycle.removeObserver(lifecycleObserver)
        _state.value = _state.value.copy(lifecycleObserverActive = false)
    }
}
