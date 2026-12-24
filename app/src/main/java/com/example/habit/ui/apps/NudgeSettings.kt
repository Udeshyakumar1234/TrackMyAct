package com.example.habit.ui.apps

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.habit.system.UsageNudge
import java.time.LocalTime

@Composable
fun NudgeSettings() {
    val context = LocalContext.current
    var time by remember { mutableIntStateOf(UsageNudge.time(context)) }
    var requested by rememberSaveable { mutableIntStateOf(-1) }
    fun applyTime(value: Int) {
        UsageNudge.set(context, value)
        time = value
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) applyTime(requested)
        else Toast.makeText(context, "Allow notifications to enable reminders.", Toast.LENGTH_LONG).show()
    }
    Column(Modifier.padding(18.dp)) {
        Text("Daily app reminder", Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.titleMedium)
        Text("At the first sync after your chosen time, get a reminder for apps below 50% of their goal.")
        TextButton(onClick = {
            val initial = if (time < 0) 1080 else time
            TimePickerDialog(context, { _, hour, minute ->
                requested = hour * 60 + minute
                if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                else applyTime(requested)
            }, initial / 60, initial % 60, DateFormat.is24HourFormat(context)).show()
        }) { Text(if (time < 0) "Set time" else "Change time · ${LocalTime.of(time / 60, time % 60)}") }
        if (time >= 0) TextButton(onClick = { applyTime(-1) }) { Text("Turn off") }
    }
}
