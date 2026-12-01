package com.pratyush.roadbrowse.car

import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pratyush.roadbrowse.RoadBrowseApplication
import com.pratyush.roadbrowse.ui.theme.RoadBrowseTheme

/**
 * Isolated minimal experiment activity declaring CAR_LAUNCHER in AndroidManifest.xml.
 * Kept completely separate from MainActivity and does NOT spoof game or media categories.
 * Logs display ID and lifecycle events if the Android Auto host ever launches it.
 */
class CarLauncherProbeActivity : ComponentActivity() {

    private val carLaunchManager: CarLaunchManager by lazy {
        (application as RoadBrowseApplication).carLaunchManager
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val displayObj = display
        val displayId = displayObj?.displayId ?: Display.DEFAULT_DISPLAY
        val displayName = displayObj?.name

        carLaunchManager.recordProbeActivityLifecycle("onCreate", displayId, displayName)

        setContent {
            RoadBrowseTheme {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "RoadBrowse CAR_LAUNCHER Probe",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Display ID: $displayId (${displayName ?: "Unknown"})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (displayId == Display.DEFAULT_DISPLAY) {
                            "Running on default phone display."
                        } else {
                            "Running on non-default / projected display."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { finish() }) {
                        Text("Close Probe")
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val displayObj = display
        carLaunchManager.recordProbeActivityLifecycle(
            "onResume",
            displayObj?.displayId ?: Display.DEFAULT_DISPLAY,
            displayObj?.name
        )
    }

    override fun onPause() {
        super.onPause()
        val displayObj = display
        carLaunchManager.recordProbeActivityLifecycle(
            "onPause",
            displayObj?.displayId ?: Display.DEFAULT_DISPLAY,
            displayObj?.name
        )
    }

    override fun onDestroy() {
        val displayObj = display
        carLaunchManager.recordProbeActivityLifecycle(
            "onDestroy",
            displayObj?.displayId ?: Display.DEFAULT_DISPLAY,
            displayObj?.name
        )
        super.onDestroy()
    }
}
