package com.example.habit.data.usage

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LauncherApp(val pkg: String, val label: String, val icon: Drawable)

suspend fun launcherApps(context: Context): List<LauncherApp> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    pm.queryIntentActivities(launcher, 0)
        .distinctBy { it.activityInfo.packageName }
        .mapNotNull { info ->
            runCatching {
                LauncherApp(info.activityInfo.packageName, info.loadLabel(pm).toString(), info.loadIcon(pm))
            }.getOrNull()
        }.sortedBy { it.label.lowercase() }
}
