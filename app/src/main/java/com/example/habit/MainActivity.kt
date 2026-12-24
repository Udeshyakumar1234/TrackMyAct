package com.example.habit

import android.os.Bundle
import androidx.health.connect.client.PermissionController
import com.example.habit.ui.health.HealthScreen
import com.example.habit.ui.common.Mark
import com.example.habit.ui.common.Symbol
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.example.habit.ui.apps.AppsScreen
import com.example.habit.data.usage.UsageSyncWorker
import com.example.habit.data.usage.UsageRepository
import android.provider.Settings
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.health.connect.client.HealthConnectClient
import com.example.habit.data.health.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.habit.ui.health.accent
import com.example.habit.ui.health.paper
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.example.habit.data.db.TrackerDao
import com.example.habit.ui.common.TrackerTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var tracker: TrackerDao
    @Inject lateinit var usage: UsageRepository
    private var usageAllowed by mutableStateOf(false)

    private var refreshJob: Job? = null
    private var syncStatus by mutableStateOf("")

    private fun refreshUsage() {
        refreshJob?.cancel()
        if (!usageAllowed) {
            syncStatus = ""
            return
        }
        syncStatus = "Refreshing…"
        refreshJob = lifecycleScope.launch {
            val at = try {
                usage.sync()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: RuntimeException) {
                android.util.Log.w("UsageSync", "Could not refresh usage", failure)
                null
            }
            usageAllowed = usage.hasAccess()
            syncStatus = if (at == null) "Could not refresh. Try again." else {
                val time = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                "Usage checked at $time"
            }
        }
    }

    private fun requestUsage() {
        try {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Search Settings for Usage access.", Toast.LENGTH_LONG).show()
        }
    }

    @Inject lateinit var healthRepository: HealthRepository
    @Inject lateinit var autoRepository: AutoRepository
    @Inject lateinit var modeRepository: com.example.habit.data.modes.ModeRepository
    private var recentJob: Job? = null
    private var historyJob: Job? = null

    private fun foregroundImport(history: Boolean): Job = lifecycleScope.launch {
        try {
            if (history) {
                while (healthRepository.chunk(background = false) {}) {
                    kotlinx.coroutines.yield()
                }
            } else healthRepository.refresh(background = false)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            // The repository publishes a recovery message; keep the cursor for retry.
            access = HealthConnectGateway.access(this@MainActivity)
        }
    }

    private fun refreshHealth(manual: Boolean = false) {
        if (access?.connected != true) return
        if (!manual && access?.background == true) HealthWork.refresh(this)
        else if (recentJob?.isActive != true) recentJob = foregroundImport(false)
    }

    private fun importHistory() {
        if (access?.background == true) HealthWork.importHistory(this)
        else if (historyJob?.isActive != true) historyJob = foregroundImport(true)
    }

    private fun cancelHistory() {
        historyJob?.cancel()
        HealthWork.cancel(this)
    }

    override fun onStop() {
        permissionJob?.cancel()
        recentJob?.cancel()
        historyJob?.cancel()
        super.onStop()
    }

    private var access by mutableStateOf<HealthAccess?>(null)
    private var permissionJob: Job? = null
    private var requested by mutableStateOf(false)
    private val healthRequest = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { checkHealth() }

    private fun requestHealth(permissions: Set<String>) {
        requested = true
        getSharedPreferences("health", MODE_PRIVATE).edit().putBoolean("requested", true).apply()
        try {
            healthRequest.launch(permissions)
        } catch (_: RuntimeException) {
            openSetup(SetupAction.Settings)
        }
    }

    private fun checkHealth() {
        permissionJob?.cancel()
        permissionJob = lifecycleScope.launch {
            val current = HealthConnectGateway.access(this@MainActivity)
            access = current
            if (!current.failed) HealthWork.configure(this@MainActivity, current.background)
            if (current.connected) refreshHealth()
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch { runCatching { WatchState.push(applicationContext) } }
        lifecycleScope.launch { modeRepository.reconcile() }
        usageAllowed = usage.hasAccess()
        UsageSyncWorker.schedule(this, immediate = false)
        refreshUsage()
        checkHealth()
    }

    private fun openSetup(action: SetupAction) {
        val intent = when (action) {
            SetupAction.Settings -> Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)
            SetupAction.Store -> Intent(Intent.ACTION_VIEW, Uri.parse(
                "https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata"
            ))
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No app can open Health Connect setup.", Toast.LENGTH_LONG).show()
        } catch (_: SecurityException) {
            Toast.makeText(this, "Your device blocked Health Connect setup.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requested = getSharedPreferences("health", MODE_PRIVATE).getBoolean("requested", false)
        setContent {
            TrackerTheme {
                TrackerTabs(start = if (intent.getBooleanExtra("modes",false)) Tab.Modes else Tab.Today,
                    modes = { com.example.habit.ui.modes.Modes(this,tracker,modeRepository) },health = {
                    val status by healthRepository.status.collectAsState()
                    val pending by remember { HealthWork.pending(applicationContext) }.collectAsState(false)
                    HealthScreen(access, requested, tracker, autoRepository, status, pending,
                        ::openSetup, ::requestHealth, { refreshHealth(manual = true) },
                        ::importHistory, ::cancelHistory)
                }) { today, navigate ->
                    AppsScreen(today, tracker, usage, autoRepository, usageAllowed, syncStatus, ::requestUsage, ::refreshUsage,navigate)
                }
            }
        }
    }
}

internal enum class Tab { Today, Health, Apps, Modes, Settings }

@Composable
internal fun TrackerTabs(
    start: Tab = Tab.Today,
    modes: @Composable () -> Unit = {},
    health: @Composable () -> Unit,
    apps: @Composable (Boolean,(Tab) -> Unit) -> Unit
) {
    val nav = rememberNavController()
    val current by nav.currentBackStackEntryAsState()
    fun navigate(tab: Tab) {
        nav.navigate(tab.name) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    Scaffold(bottomBar = {
        NavigationBar(containerColor = paper) {
            Tab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = current?.destination?.route == tab.name,
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = accent,
                        selectedTextColor = accent, indicatorColor = accent.copy(alpha = .13f)),
                    onClick = { navigate(tab) },
                    icon = { Mark(Symbol.valueOf(tab.name), side = 24.dp) },
                    label = { Text(tab.name) }
                )
            }
        }
    }) { padding ->
        NavHost(nav, start.name, Modifier.padding(padding)) {
            Tab.entries.forEach { tab ->
                composable(tab.name) {
                    if (tab == Tab.Settings) {
                        com.example.habit.extras.ExtraSettings()
                        return@composable
                    }
                    if (tab == Tab.Health) {
                        health()
                        return@composable
                    }
                    if (tab == Tab.Apps || tab == Tab.Today) {
                        apps(tab == Tab.Today,::navigate)
                        return@composable
                    }
                    modes()
                }
            }
        }
    }
}
