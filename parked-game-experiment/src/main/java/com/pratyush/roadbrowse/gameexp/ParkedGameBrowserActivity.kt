package com.pratyush.roadbrowse.gameexp

import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * Isolated Phase 0.9 single-Activity parked-game category experiment.
 * Hosts AutomotiveBrowserScreen + WebView directly in the same Activity.
 */
class ParkedGameBrowserActivity : ComponentActivity() {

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
                        entryPointLabel = "appCategory=game + CAR_LAUNCHER",
                        displayId = displayId,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}
