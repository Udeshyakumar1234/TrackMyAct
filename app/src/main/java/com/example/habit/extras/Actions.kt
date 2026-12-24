package com.example.habit.extras

import android.app.*
import android.content.*
import android.content.pm.*
import android.graphics.drawable.Icon
import android.service.quicksettings.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.example.habit.R
import com.example.habit.MainActivity
import com.example.habit.data.db.*
import kotlinx.coroutines.*
import java.util.UUID

private fun Context.actionIntent(id: Long) = Intent(this,Toggle::class.java).putExtra("habitId",id)
private fun Context.quickId() = options().getLong("quick",-1)

private fun BroadcastReceiver.logAsync(context: Context,id: Long,amount: Double? = null) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try { context.database().log(id,amount); HabitWidget.refresh(context) }
        finally { pending.finish() }
    }
}

class Toggle : BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) = logAsync(context,intent.getLongExtra("habitId",-1))
}

class AutomationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) {
        if (intent.action != "com.example.habit.action.LOG") return
        val token = context.options().getString("token",null) ?: return
        if (token.isBlank() || token != intent.getStringExtra("token")) return
        val id = intent.extras?.get("habitId")?.toString()?.toLongOrNull() ?: return
        val amount = intent.extras?.get("amount")?.toString()?.toDoubleOrNull() ?: return
        if (id > 0 && amount.isFinite() && amount >= 0) logAsync(context,id,amount)
    }
}

class HabitTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = options().getString("quickName","TrackMyAct")
            state = if (quickId() > 0) Tile.STATE_INACTIVE else Tile.STATE_UNAVAILABLE
            updateTile()
        }
    }
    override fun onClick() {
        if (isLocked) unlockAndRun { sendBroadcast(actionIntent(quickId())) }
        else sendBroadcast(actionIntent(quickId()))
    }
}

class LogShortcut : Activity() {
    override fun onCreate(state: android.os.Bundle?) {
        super.onCreate(state)
        if (state == null) sendBroadcast(actionIntent(quickId()))
        finish()
    }
}

private fun shortcuts(context: Context,h: Habit) {
    val manager = context.getSystemService(ShortcutManager::class.java)
    val icon = Icon.createWithResource(context,R.drawable.ic_progress)
    manager.dynamicShortcuts = listOf(
        ShortcutInfo.Builder(context,"toggle").setShortLabel("Toggle ${h.name}").setIcon(icon)
            .setIntent(Intent(context,LogShortcut::class.java).setAction(Intent.ACTION_VIEW)).build(),
        ShortcutInfo.Builder(context,"focus").setShortLabel("Focus modes").setIcon(icon)
            .setIntent(Intent(context,MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("modes",true)).build())
}

@Composable
fun QuickSettings(habits: List<Habit>,groups: List<HabitGroup>) {
    val context = LocalContext.current
    val prefs = context.options()
    val list = habits.filter { it.manual }
    var id by remember { mutableLongStateOf(context.quickId()) }
    val active = list.find { it.id == id }
    Text("Choose a daily habit for the Quick Settings tile and launcher shortcuts. Add the tile from Android’s tile editor.")
    pick(active?.name ?: "Choose a manual habit",list.map { it.name }) {
        val h = list[it]
        id = h.id
        prefs.edit().putLong("quick",id).putString("quickName",h.name).apply()
        shortcuts(context,h)
    }
    val manager = context.getSystemService(NotificationManager::class.java)
    if (!manager.areNotificationsEnabled()) TextButton({
        context.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,context.packageName))
    }) { Text("Allow notifications") }
    if (active != null) {
        Button({
            manager.createNotificationChannel(NotificationChannel("log","Quick check-in",NotificationManager.IMPORTANCE_LOW))
            val action = PendingIntent.getBroadcast(context,150,context.actionIntent(id),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            manager.notify(150,Notification.Builder(context,"log").setSmallIcon(R.drawable.ic_progress)
                .setContentTitle(active.name).setContentText("Daily check-in").setOngoing(true)
                .addAction(Notification.Action.Builder(null,"Toggle today",action).build()).build())
        },enabled = manager.areNotificationsEnabled()) { Text("Pin notification action") }
        TextButton({ manager.cancel(150) }) { Text("Remove notification") }
    }
    HorizontalDivider()
    WidgetSettings(habits,groups)
}

@Composable
fun Automation(habits: List<Habit>) {
    val prefs = LocalContext.current.options()
    var token by remember { mutableStateOf(prefs.getString("token",null)) }
    Text("Send com.example.habit.action.LOG to package com.example.habit with habitId, amount and token. Amount sets today’s value. Keep your token private.")
    Button({
        token = UUID.randomUUID().toString()
        prefs.edit().putString("token",token).apply()
    }) { Text(if (token == null) "Generate token" else "Replace token") }
    if (token != null) {
        androidx.compose.foundation.text.selection.SelectionContainer { Text(token!!) }
        TextButton({ token = null; prefs.edit().remove("token").apply() }) { Text("Disable automation") }
    }
    habits.filter { it.manual }.forEach { Text("#${it.id}  ${it.name}") }
}
