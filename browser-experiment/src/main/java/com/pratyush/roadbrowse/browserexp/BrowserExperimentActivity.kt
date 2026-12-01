package com.pratyush.roadbrowse.browserexp

import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * Single-Activity embedded browser experiment.
 * BrowserExperimentActivity is the normal phone LAUNCHER entry point;
 * CarBrowserLauncherActivity extends this exact Activity for the separate CAR_LAUNCHER probe.
 */
open class BrowserExperimentActivity : ComponentActivity() {

    protected open val entryPointLabel: String = "Phone LAUNCHER"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val displayId = display?.displayId ?: Display.DEFAULT_DISPLAY

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF0D1015),
                    surface = Color(0xFF151A22),
                    primary = Color(0xFF38BDF8)
                )
            ) {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    AutomotiveBrowserScreen(
                        entryPointLabel = entryPointLabel,
                        displayId = displayId,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

/**
 * Isolated CAR_LAUNCHER entry point for physical Android Auto head-unit testing.
 * Keeps CAR_LAUNCHER completely separate from the normal phone LAUNCHER without
 * disguising the app as a game or media app.
 */
class CarBrowserLauncherActivity : BrowserExperimentActivity() {
    override val entryPointLabel: String = "CAR_LAUNCHER Probe"
}
