package com.example.habit.ui.health

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.habit.ui.common.TrackerTheme

class HealthRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TrackerTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Your health data", style = MaterialTheme.typography.headlineMedium)
                        Text("TrackMyAct reads the categories you choose from Health Connect to show daily steps, distance, active calories, sleep stages, workouts and heart rate averages.")
                        Text("Optional history access imports up to 365 days. Optional background access lets TrackMyAct refresh while closed.")
                        Text("TrackMyAct stores these summaries and sessions on this phone. It does not send them to a server or write to Health Connect.")
                        Text("Change permissions in Health Connect at any time. Removing access stops new reads and keeps saved history. Clearing TrackMyAct storage erases all local app data, including your app goals.")
                        Button(onClick = { finish() }) { Text("Close") }
                    }
                }
            }
        }
    }
}
