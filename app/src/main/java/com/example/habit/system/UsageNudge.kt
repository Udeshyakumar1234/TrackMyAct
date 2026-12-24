package com.example.habit.system

import android.app.*
import android.content.Context
import android.content.Intent
import com.example.habit.MainActivity
import com.example.habit.R
import java.time.LocalDateTime

object UsageNudge {
    private const val CHANNEL = "daily-apps"
    private fun prefs(context: Context) = context.getSharedPreferences(CHANNEL, Context.MODE_PRIVATE)

    fun time(context: Context): Int = prefs(context).getInt("minute", -1)

    fun set(context: Context, minute: Int) {
        prefs(context).edit().putInt("minute", minute).apply()
        if (minute < 0) context.getSystemService(NotificationManager::class.java).cancel(110)
    }

    @Synchronized
    fun postIfDue(context: Context, names: List<String>) {
        val minute = time(context)
        val now = LocalDateTime.now()
        val day = now.toLocalDate().toEpochDay()
        if (minute < 0 || now.toLocalTime().toSecondOfDay() / 60 < minute ||
            prefs(context).getLong("last", -1) == day) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return
        if (names.isNotEmpty()) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "App goals",
                NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            manager.notify(110, Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_progress)
                .setContentTitle("Below half of your daily goal")
                .setContentText(names.joinToString(", "))
                .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true).build())
        }
        prefs(context).edit().putLong("last", day).apply()
    }
}
