package com.example.habit.ui.health

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.habit.data.health.*
import com.example.habit.ui.common.Mark
import com.example.habit.ui.common.Symbol

@Composable
internal fun AccessCard(access: HealthAccess, requested: Boolean, open: (SetupAction) -> Unit, request: (Set<String>) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(tileShape).background(paper).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mark(Symbol.Health, accent)
            Spacer(Modifier.width(10.dp))
            Text(when {
                access.failed -> "Couldn’t check access"
                access.availability == Availability.Unavailable -> "Health Connect unavailable"
                access.availability == Availability.NeedsInstallOrUpdate -> "Install or update Health Connect"
                access.connected -> "Connected"
                requested -> "Read access is off"
                else -> "Connect your health data"
            }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (access.availability == Availability.Ready && !access.failed) {
            Text(if (access.connected) access.types.joinToString { it.label }
                else "In Samsung Health, open Settings → Health Connect and allow sharing. Then give TrackMyAct read access.",
                style = MaterialTheme.typography.bodyMedium, color = muted)
            val missing = HealthType.entries.filterNot { it in access.types }
            if (missing.isNotEmpty()) {
                Button(onClick = { request(missing.map { it.permission }.toSet()) },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.surface)) {
                    Text(if (access.connected) "Allow more categories" else "Grant read access")
                }
            }
            if (access.connected && access.historySupported && access.days == 30) {
                OutlinedButton(onClick = { request(setOf(HISTORY)) }) { Text("Allow 365 days of history") }
            }
            if (access.connected && access.backgroundSupported && !access.background) {
                OutlinedButton(onClick = { request(setOf(BACKGROUND)) }) { Text("Allow background sync") }
            }
        }
        access.availability.action?.let { action ->
            TextButton(onClick = { open(action) }) {
                Text(if (action == SetupAction.Store) "Open Play Store" else "Health Connect settings", color = accent)
            }
        }
    }
}

@Composable
internal fun ImportControls(access: HealthAccess, status: ImportStatus, active: Boolean,
    refresh: () -> Unit, start: () -> Unit, cancel: () -> Unit) {
    val plan = status.plan
    Text(if (access.background) "Hourly sync enabled. Android may delay background updates."
        else "Keep TrackMyAct open while importing. You can resume a paused import here.", color = muted)
    Button(onClick = refresh, enabled = !active && !status.syncing, modifier = Modifier.fillMaxWidth()) {
        Text(if (status.syncing) "Syncing…" else "Sync now")
    }
    if (plan != null) {
        Text("${plan.done} of ${plan.total} days checked")
        LinearProgressIndicator(progress = { plan.done.toFloat() / plan.total }, modifier = Modifier.fillMaxWidth())
    }
    OutlinedButton(onClick = if (active) cancel else start, enabled = active || !status.syncing,
        modifier = Modifier.fillMaxWidth()) {
        Text(when {
            active -> "Cancel import"
            plan != null && plan.total == access.days -> "Resume import"
            else -> "Import last ${access.days} days"
        })
    }
    status.notice?.let { Text(it) }
}

@Composable
internal fun EmptyReading(today: Boolean, settings: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(tileShape).background(paper).clickable(onClick = settings).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(if (today) "Waiting for today’s data" else "No data for this day", fontWeight = FontWeight.Bold)
            Text("Refresh Samsung Health, then sync or import history.", style = MaterialTheme.typography.bodySmall, color = muted)
        }
        Mark(Symbol.Right, accent)
    }
}
