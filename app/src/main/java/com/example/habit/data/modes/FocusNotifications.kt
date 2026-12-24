package com.example.habit.data.modes

import android.app.*
import android.content.*
import com.example.habit.MainActivity
import com.example.habit.R

internal object FocusNotifications {
    fun clock(context: Context,name: String,since: Long,key: String): Notification {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("focus","Focus sessions",NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(context,120,Intent(context,MainActivity::class.java)
            .putExtra("modes",true),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return Notification.Builder(context,"focus").setContentIntent(open).setSmallIcon(R.drawable.ic_progress)
            .setOnlyAlertOnce(true).setContentTitle(name).setContentText("Focus session in progress")
            .setWhen(since).setUsesChronometer(true).setOngoing(true)
            .addExtras(android.os.Bundle().apply { putString("focusKey",key) }).build()
    }

    fun update(context: Context, state: ModeState, now: Long) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val active = manager.activeNotifications.associateBy { it.id }
        val mode = state.mode
        if (mode == null) {
            for (id in 120..121) if (id in active) manager.cancel(id)
            return
        }
        if (!manager.areNotificationsEnabled()) return
        val key = "${mode.id}:${state.since}"
        val prefs = context.getSharedPreferences("mode-alerts",Context.MODE_PRIVATE)
        val open = PendingIntent.getActivity(context,120,Intent(context,MainActivity::class.java)
            .putExtra("modes",true),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        fun builder(channel: String) = Notification.Builder(context,channel)
            .setSmallIcon(R.drawable.ic_progress).setContentIntent(open).setOnlyAlertOnce(true)
        if (active[120]?.notification?.extras?.getString("focusKey") != key) {
            manager.notify(120,clock(context,mode.name,state.since,key))
        }
        if (active[121]?.notification?.extras?.getString("focusKey") != key && 121 in active) manager.cancel(121)
        if (now-state.since > mode.maxSessionMin*60000L && prefs.getString("last",null) != key) {
            manager.createNotificationChannel(NotificationChannel("focus-check","Focus check-ins",NotificationManager.IMPORTANCE_DEFAULT))
            manager.notify(121,builder("focus-check").setContentTitle("Still studying?")
                .setContentText("${mode.name} has passed ${mode.maxSessionMin} minutes. Tap to review.")
                .addExtras(android.os.Bundle().apply { putString("focusKey",key) }).setAutoCancel(true).build())
            prefs.edit().putString("last",key).apply()
        }
    }
}
