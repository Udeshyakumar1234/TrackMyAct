package com.example.habit

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.material3.*
import com.example.habit.ui.common.*
import java.time.*
import android.content.Intent
import android.graphics.Bitmap
import java.io.File
import androidx.room.Room
import com.example.habit.data.db.*
import com.example.habit.data.usage.*
import com.example.habit.data.health.*
import com.example.habit.data.modes.*
import com.example.habit.extras.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class DatabaseTest {
    @Test fun backupAndSetupAreSeparate() = runBlocking {
        Room.inMemoryDatabaseBuilder(context, TrackerDatabase::class.java).build().withDatabase { db ->
            val id = db.addManual("Read",4,"Daily")
            val dao = db.tracker()
            db.log(id,3.0)
            dao.save(CheckInNote(habitId = id,epochDay = today(),note = "private note",mood = 3))
            val setup = parseDefinition(db.definition(dao.observeHabit().first().single()))
            assertEquals("Read",setup.getString("name"))
            assertEquals(4,setup.length())
            val data = db.snapshot()
            db.log(id)
            assertEquals(true,dao.progress(id,today())?.completed)
            db.restore(data)
            assertEquals(3.0,dao.progress(id,today())?.value)
            assertEquals("private note",dao.observeCheckInNote().first().single().note)
            data.remove("ModeSession")
            assertEquals(true,runCatching { db.restore(data) }.isFailure)
            assertEquals(3.0,dao.progress(id,today())?.value)
        }
    }
    @Test fun pickupAndUndoAcrossMidnight() = runBlocking {
        Room.inMemoryDatabaseBuilder(context, TrackerDatabase::class.java).build().withDatabase { db ->
            val uuid = db.createMode("Study",60,60,true)
            val start = 85000000L
            val mode = db.transition(uuid,"TAP",start,ZoneOffset.UTC).mode!!
            db.transition(null,"",86400001L,ZoneOffset.UTC)
            val closed = db.endPickup(mode.id,start,86399000L)!!
            assertEquals("PICKUP",closed.endReason)
            assertEquals(86399000L,closed.endTs)
            assertEquals(start,db.undoPickup(closed.id,86500000L)?.since)
            assertEquals(null,db.undoPickup(closed.id,86501000L))
        }
    }
    @Test fun modeSwitchMidnightAndReopen() = runBlocking {
        Room.inMemoryDatabaseBuilder(context, TrackerDatabase::class.java).build().withDatabase { db ->
            val dao = db.tracker()
            val a = db.createMode("Read",60,120)
            val b = db.createMode("Code",30,60)
            val h = 3600000L
            suspend fun tap(uuid: String?, hour: Long) = db.transition(uuid,"TAP",h*hour,ZoneOffset.UTC)
            tap(a,23)
            assertEquals(23*h,tap(null,25).since)
            tap("invalid",25)
            val id = dao.modeHabits().single { it.name == "Read" }.id
            assertEquals(1f,dao.progress(id,0)?.ratio)
            assertEquals(1f,dao.progress(id,1)?.ratio)
            tap(b,26)
            assertEquals(1,dao.observeModeSession().first().count { it.endTs == null })
            assertEquals(dao.mode(b)?.id,dao.running()?.modeId)
            tap(b,27)
            assertEquals(null,dao.running())
            assertEquals(listOf("MIDNIGHT_SPLIT","TAP","TAP"),dao.observeModeSession().first().map { it.endReason })
        }
    }
    @Test fun autoSnapshotsAndOverrides() = runBlocking {
        Room.inMemoryDatabaseBuilder(context, TrackerDatabase::class.java).build().withDatabase { db ->
            val dao = db.tracker()
            val repo = AutoRepository(db)
            val day = 21000L
            suspend fun steps(date: Long, n: Double) = db.storeHealth(
                HealthDay(listOf(HealthDaily(date,"STEPS",n)),emptyList(),emptyList()))
            steps(day,2000.0)
            val id = repo.create("Walk","Health",com.example.habit.core.health.Source.STEPS,4000,null,0,day)
            assertEquals(.5f,dao.progress(id,day)?.ratio)
            repo.changeTarget(id,8000,day)
            repo.setOverride(id,day,1000.0)
            steps(day,4000.0)
            assertEquals(true,dao.progress(id,day)?.manualOverride)
            assertEquals(.25f,dao.healthGroups(day,day).first().single().ratio)
            repo.setOverride(id,day,null)
            assertEquals(1f,dao.progress(id,day)?.ratio)
            steps(day+1,6000.0)
            assertEquals(.75f,dao.progress(id,day+1)?.ratio)
            assertEquals(day+1,dao.bestDaily("STEPS").first()?.epochDay)
        }
    }

    @Test fun healthLight() = dashboardScreenshot(false)
    @Test fun healthDark() = dashboardScreenshot(true)

    private fun dashboardScreenshot(dark: Boolean) {
        val day = LocalDate.now().toEpochDay()
        val db = Room.inMemoryDatabaseBuilder(context, TrackerDatabase::class.java).build()
        val dao = db.tracker()
        runBlocking {
            listOf(427, 315, 473, 404, 368, 501, 452).forEachIndexed { i, minutes ->
                dao.save(HealthDaily(day - 6 + i, "SLEEP_MIN", minutes.toDouble()))
                dao.save(HealthDaily(day - 6 + i, "AVG_HR", listOf(65,72,66,78,71,74,68)[i].toDouble()))
            }
            dao.save(HealthDaily(day, "STEPS", 6438.0))
            dao.save(HealthDaily(day, "ACTIVE_KCAL", 214.0))
            dao.save(HealthDaily(day, "DISTANCE_M", 4210.0))
            val morning = day * 86400000 + 7 * 3600000
            dao.save(SleepSessionEntity("night",day,morning - 470 * 60000,morning,"UTC",452,88,101,263,18))
            dao.save(ExerciseSessionEntity("run",day,androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
                morning + 1800000,morning + 3480000,"UTC",3900.0,196.0,128.0))
        }
        val activity = instrumentation.startActivitySync(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ) as MainActivity
        try {
            val drawn = java.util.concurrent.CountDownLatch(1)
            instrumentation.runOnMainSync {
                activity.setContent {
                    TrackerTheme(dark = dark, dynamic = false) {
                        TrackerTabs(start = Tab.Health, health = {
                            com.example.habit.ui.health.HealthScreen(
                                HealthAccess(Availability.Ready, HealthType.entries.map { it.permission }.toSet()),
                                true, dao, AutoRepository(db), ImportStatus(System.currentTimeMillis()), false, {}, {}, {}, {}, {})
                        }) { _, _ -> }
                        androidx.compose.runtime.LaunchedEffect(Unit) {
                            repeat(12) { androidx.compose.runtime.withFrameNanos { } }
                            drawn.countDown()
                        }
                    }
                }
            }
            check(drawn.await(100, java.util.concurrent.TimeUnit.SECONDS))
            instrumentation.waitForIdleSync()
            val screen = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
            val file = File(context.filesDir, "health-${if (dark) "dark" else "light"}.png")
            file.outputStream().use { check(screen.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
            instrumentation.waitForIdleSync()
            db.close()
        }
    }
    @Test
    fun healthImportIsIdempotentAndPartialPermissionsKeepDetails() = runBlocking {
        Room.inMemoryDatabaseBuilder(context, TrackerDatabase::class.java).build().withDatabase { db ->
            val row = HealthDaily(21000, "STEPS", 1789.0)
            val session = ExerciseSessionEntity("walk", 21000, 79, 100, 200, "UTC",
                1300.0, 82.0, 111.0)
            val sleep = SleepSessionEntity("night", 21000, 10, 90, "UTC", 420, 45, 100, 275, 10)
            val first = HealthDay(listOf(row), listOf(session), listOf(sleep))
            repeat(2) { db.storeHealth(first) }
            db.storeHealth(HealthDay(emptyList(), listOf(session.copy(avgHr = null)), emptyList()))
            val dao = db.tracker()
            assertEquals(listOf(row), dao.healthOn(21000).first())
            assertEquals(listOf(session), dao.workoutsOn(21000).first())
            assertEquals(listOf(sleep), dao.sleepOn(21000).first())
            db.storeHealth(first.copy(totals = listOf(row.copy(value = 2300.0))))
            assertEquals(listOf(row.copy(value = 2300.0)), dao.healthOn(21000).first())
        }
    }

    @Test
    fun notesTimeContinuesPastTwoMinuteTarget() = runBlocking {
        Room.inMemoryDatabaseBuilder(context, TrackerDatabase::class.java).build().withDatabase { db ->
            val repo = UsageRepository(context, db)
            val dao = db.tracker()
            val app = ProductiveApp("example.notes", "Notes", 2, true)
            repo.updateApps(listOf(app))
            val pkg = app.packageName
            val tracked = setOf(pkg)
            val today = LocalDate.now().toEpochDay()
            val start = today * 86400000L
            val events = listOf(
                UsageEvent(start, pkg, EventKind.RESUME, "List"),
                UsageEvent(start + 1000, pkg, EventKind.PAUSE, "List"),
                UsageEvent(start + 1000, pkg, EventKind.RESUME, "Editor"),
                UsageEvent(start + 1600, pkg, EventKind.STOP, "List"),
                UsageEvent(start + 300000, pkg, EventKind.PAUSE, "Editor")
            )
            val id = dao.usageHabits().single().id
            for (elapsed in listOf(120000L, 300000L, 300000L)) {
                val end = start + elapsed
                val totals = UsageEventParser.parse(events, tracked, start, end, ZoneOffset.UTC)
                repo.persist(today, end, tracked, totals)
                val saved = checkNotNull(dao.progress(id, today))
                assertEquals(elapsed, dao.usage(pkg, today)?.foregroundMs)
                assertEquals(elapsed.toDouble(), saved.value, 0.0)
                assertEquals(120000.0, saved.targetSnapshot, 0.0)
                assertEquals(1f, saved.ratio)
                assertEquals(true, saved.completed)
            }
        }
    }

    @Test
    fun repeatedSyncKeepsSnapshotsAndOlderDays() = runBlocking {
        Room.inMemoryDatabaseBuilder(context, TrackerDatabase::class.java).build().withDatabase { db ->
            val repo = com.example.habit.data.usage.UsageRepository(context, db)
            val dao = db.tracker()
            val app = ProductiveApp("example.study", "Study", 30, true)
            repo.updateApps(listOf(app))
            val id = dao.usageHabits().single().id
            val day = LocalDate.now().toEpochDay()
            val past = AppUsageDaily(day - 2, app.packageName, 4200, 60000)
            dao.save(past)
            val packages = setOf(app.packageName)
            val totals = mapOf(com.example.habit.data.usage.EpochDayAndPackage(day, app.packageName) to 900000L)
            repo.persist(day, 100, packages, totals)
            val first = dao.progress(id, day)
            assertEquals(.5f, first?.ratio)
            repo.updateApps(listOf(app.copy(dailyTargetMin = 60)))
            repo.persist(day, 200, packages, totals)
            assertEquals(first, dao.progress(id, day))
            assertEquals(1800000L, dao.usage(app.packageName, day)?.targetMsSnapshot)
            assertEquals(past, dao.usage(app.packageName, day - 2))
            assertEquals(0f, dao.progress(id, day - 1)?.ratio)
        }
    }

    @Test
    fun appSelectionAndTargetHistory() = runBlocking {
        Room.inMemoryDatabaseBuilder(context, TrackerDatabase::class.java).build().withDatabase { db ->
            val repo = com.example.habit.data.usage.UsageRepository(context, db)
            val dao = db.tracker()
            val app = ProductiveApp("example.reader", "Reader", 30, true)
            repo.updateApps(listOf(app))
            val first = dao.usageHabits().single()
            val day = LocalDate.now().toEpochDay()
            val progress = DayProgress(first.id, day, 900000.0, 1800000.0, .5f, false, false, 1)
            dao.save(progress)
            val edited = app.copy(dailyTargetMin = 60)
            repo.updateApps(listOf(edited))
            repo.updateApps(listOf(edited.copy(enabled = false)))
            assertEquals(true, dao.usageHabits().single().archived)
            assertEquals(emptyList<ProductiveApp>(), dao.enabledApps())
            repo.updateApps(listOf(edited))
            val latest = dao.usageHabits().single()
            assertEquals(first.id, latest.id)
            assertEquals(false, latest.archived)
            assertEquals(3600000.0, latest.targetValue, 0.0)
            assertEquals(progress, dao.progress(first.id, day))
            dao.save(AppUsageDaily(day,app.packageName,900000,1800000))
            dao.save(CheckInNote(habitId = first.id,epochDay = day,note = "Keep me",mood = 4))
            repo.removePaused(app.packageName)
            assertEquals(progress,dao.progress(first.id,day))
            repo.updateApps(listOf(edited.copy(enabled = false),ProductiveApp("other","Other",10,true)))
            repo.removePaused(app.packageName)
            assertEquals(null,dao.progress(first.id,day))
            assertEquals(null,dao.usage(app.packageName,day))
            assertEquals("other",dao.usageHabits().single().appPackage())
            assertEquals("other",dao.observeProductiveApp().first().single().packageName)
            assertEquals(0L,dao.observeCheckInNote().first().single().habitId)
        }
    }

    @Test fun lightHeatmap() = captureHeatmap(false)
    @Test fun darkHeatmap() = captureHeatmap(true)

    private fun captureHeatmap(dark: Boolean) {
        val end = LocalDate.of(2026, 12, 31)
        val year = (0L..364L).filter { it % 6 != 5L }
            .associate { end.minusDays(it) to (it % 6) / 4f }
        val activity = instrumentation.startActivitySync(
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ) as MainActivity
        try {
            val drawn = java.util.concurrent.CountDownLatch(1)
            instrumentation.runOnMainSync {
                activity.setContent {
                    TrackerTheme(dark = dark, dynamic = false) {
                        Surface {
                            HeatmapView(year, MaterialTheme.colorScheme.primary, end,
                                firstDay = DayOfWeek.SUNDAY) {}
                        }
                        androidx.compose.runtime.LaunchedEffect(Unit) {
                            repeat(4) { androidx.compose.runtime.withFrameNanos { } }
                            drawn.countDown()
                        }
                    }
                }
            }
            check(drawn.await(60, java.util.concurrent.TimeUnit.SECONDS))
            instrumentation.waitForIdleSync()
            val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
            val file = File(context.filesDir, "heatmap-${if (dark) "dark" else "light"}.png")
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            check(file.length() > 0)
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
            instrumentation.waitForIdleSync()
        }
    }

    lateinit var instrumentation: android.app.Instrumentation
    lateinit var context: Context
    lateinit var assets: android.content.res.AssetManager

    @Test
    fun roundTripEveryTable() = runBlocking {
        Room.inMemoryDatabaseBuilder(context, TrackerDatabase::class.java).build().withDatabase { db ->
            val dao = db.tracker()
            val habitGroup = HabitGroup(1L, "sample", 1, "sample", 1, "sample")
            dao.save(habitGroup)
            assertEquals(listOf(habitGroup), dao.observeHabitGroup().first())
            val habit = Habit(1L, 1L, "sample", "sample", 1.0, "sample", "sample", "sample", 1L, false)
            dao.save(habit)
            assertEquals(listOf(habit), dao.observeHabit().first())
            val dayProgress = DayProgress(1L, 1L, 1.0, 1.0, 1f, false, false, 1L)
            dao.save(dayProgress)
            assertEquals(listOf(dayProgress), dao.observeDayProgress().first())
            val healthDaily = HealthDaily(1L, "sample", 1.0)
            dao.save(healthDaily)
            assertEquals(listOf(healthDaily), dao.observeHealthDaily().first())
            val exerciseSessionEntity = ExerciseSessionEntity("sample", 1L, 1, 1L, 1L, "sample", 1.0, 1.0, 1.0)
            dao.save(exerciseSessionEntity)
            assertEquals(listOf(exerciseSessionEntity), dao.observeExerciseSessionEntity().first())
            val sleepSessionEntity = SleepSessionEntity("sample", 1L, 1L, 1L, "sample", 1, 1, 1, 1, 1)
            dao.save(sleepSessionEntity)
            assertEquals(listOf(sleepSessionEntity), dao.observeSleepSessionEntity().first())
            val productiveApp = ProductiveApp("sample", "sample", 1, false)
            dao.save(productiveApp)
            assertEquals(listOf(productiveApp), dao.observeProductiveApp().first())
            val appUsageDaily = AppUsageDaily(1L, "sample", 1L, 1L)
            dao.save(appUsageDaily)
            assertEquals(listOf(appUsageDaily), dao.observeAppUsageDaily().first())
            val focusMode = FocusMode(1L, "sample", "sample", 1, "sample", 1, "sample", 1)
            dao.save(focusMode)
            assertEquals(listOf(focusMode), dao.observeFocusMode().first())
            val modeSession = ModeSession(1L, 1L, 1L, 1L, "sample", "sample")
            dao.save(modeSession)
            assertEquals(listOf(modeSession), dao.observeModeSession().first())
            val checkInNote = CheckInNote(1L, 1L, 1L, "sample", 1)
            dao.save(checkInNote)
            assertEquals(listOf(checkInNote), dao.observeCheckInNote().first())
        }
    }

    @Test
    fun openExportedVersionOne() {
        val name = "migration-test.db"
        val schema = assets.open("com.example.habit.data.db.TrackerDatabase/1.json")
            .bufferedReader().use { org.json.JSONObject(it.readText()).getJSONObject("database") }
        assertEquals(1, schema.getInt("version"))
        context.deleteDatabase(name)
        try {
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
                val entities = schema.getJSONArray("entities")
                for (i in 0 until entities.length()) {
                    val entity = entities.getJSONObject(i)
                    val table = entity.getString("tableName")
                    fun execute(sql: String) = db.execSQL(sql.replace("\${TABLE_NAME}", table))
                    execute(entity.getString("createSql"))
                    val indices = entity.optJSONArray("indices") ?: continue
                    for (j in 0 until indices.length()) {
                        execute(indices.getJSONObject(j).getString("createSql"))
                    }
                }
                db.execSQL("INSERT INTO HealthDaily VALUES (100, 'STEPS', 4512)")
                db.version = 1
            }
            // Omit room_master_table so Room validates the actual table and index definitions.
            Room.databaseBuilder(context, TrackerDatabase::class.java, name).build().withDatabase { db ->
                val rows = runBlocking { db.tracker().observeHealthDaily().first() }
                assertEquals(listOf(HealthDaily(100, "STEPS", 4512.0)), rows)
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}

private inline fun TrackerDatabase.withDatabase(block: (TrackerDatabase) -> Unit) {
    try {
        block(this)
    } finally {
        close()
    }
}
