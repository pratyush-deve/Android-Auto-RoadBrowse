package com.pratyush.roadbrowse

import android.app.Application
import com.pratyush.roadbrowse.car.AutoCompatibilityProbe
import com.pratyush.roadbrowse.car.CarLaunchManager
import com.pratyush.roadbrowse.car.ParkedStateHandler
import com.pratyush.roadbrowse.car.ProjectionStateManager
import com.pratyush.roadbrowse.diagnostics.DiagnosticLogger
import com.pratyush.roadbrowse.diagnostics.LogLevel

/**
 * Application entry point initializing legitimate projection, lifecycle,
 * and compatibility probe managers for the current session.
 */
class RoadBrowseApplication : Application() {

    lateinit var projectionStateManager: ProjectionStateManager
        private set

    lateinit var parkedStateHandler: ParkedStateHandler
        private set

    lateinit var carLaunchManager: CarLaunchManager
        private set

    lateinit var compatibilityProbe: AutoCompatibilityProbe
        private set

    override fun onCreate() {
        super.onCreate()
        DiagnosticLogger.log(
            level = LogLevel.INFO,
            testName = "RoadBrowseApp",
            message = "Application initialized (Phase 0 Compatibility Probe)."
        )

        projectionStateManager = ProjectionStateManager(this).apply {
            startObserving()
        }
        parkedStateHandler = ParkedStateHandler().apply {
            startObserving()
        }
        carLaunchManager = CarLaunchManager(this)
        compatibilityProbe = AutoCompatibilityProbe(
            context = this,
            carLaunchManager = carLaunchManager,
            projectionStateManager = projectionStateManager,
            parkedStateHandler = parkedStateHandler
        )
    }
}
