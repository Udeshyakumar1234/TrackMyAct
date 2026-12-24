package com.example.habit.data.modes

import android.app.*
import android.content.*
import android.hardware.*
import android.os.SystemClock
import android.widget.Toast
import com.example.habit.R
import com.example.habit.core.modes.Motion
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.*
import java.time.*
import java.time.format.DateTimeFormatter
import kotlin.math.sqrt

@AndroidEntryPoint
class MotionService : Service(), SensorEventListener {
    @Inject lateinit var repo: ModeRepository
    private val sensors by lazy { getSystemService(SensorManager::class.java) }
    private var detector = Motion()
    private var mode = -1L
    private var since = -1L
    private val scope = CoroutineScope(SupervisorJob()+Dispatchers.Main)
    override fun onBind(intent: Intent?) = null
    override fun onStartCommand(intent: Intent?,flags: Int,startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        val id = intent.getLongExtra("id",-1)
        val start = intent.getLongExtra("start",-1)
        startForeground(120,FocusNotifications.clock(this,intent.getStringExtra("name") ?: "Focus",start,"$id:$start"))
        if (id != mode || start != since) {
            mode = id
            since = start
            detector = Motion()
            sensors.unregisterListener(this)
            val sensor = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (sensor == null || !sensors.registerListener(this,sensor,50000)) {
                Toast.makeText(this,"Motion sensor unavailable. Stop manually.",Toast.LENGTH_LONG).show()
                stopSelf()
            }
        }
        return START_REDELIVER_INTENT
    }
    override fun onSensorChanged(event: SensorEvent) {
        val at = detector.sample(event.timestamp/1000000,sqrt(event.values.sumOf { it.toDouble()*it })) ?: return
        sensors.unregisterListener(this)
        val start = System.currentTimeMillis() - (SystemClock.elapsedRealtime()-at)
        val captured = mode
        val original = since
        scope.launch { repo.pickup(captured,original,maxOf(original,start)) }
    }
    override fun onAccuracyChanged(sensor: Sensor?,accuracy: Int) {}
    override fun onDestroy() {
        sensors.unregisterListener(this)
        stopForeground(if (keepClock) STOP_FOREGROUND_DETACH else STOP_FOREGROUND_REMOVE)
        scope.cancel()
        super.onDestroy()
    }
    companion object {
        @Volatile private var keepClock = true
        internal fun sync(context: Context,state: ModeState) {
            keepClock = state.mode != null
            val intent = Intent(context,MotionService::class.java)
            val manager = context.getSystemService(NotificationManager::class.java)
            if (state.mode != null) manager.cancel(122)
            if (state.mode?.autoEndPolicy !in listOf("PICKUP","BOTH") || !manager.areNotificationsEnabled()) {
                context.stopService(intent)
                return
            }
            try {
                context.startForegroundService(intent.putExtra("id",state.mode!!.id).putExtra("start",state.since).putExtra("name",state.mode.name))
            } catch (_: IllegalStateException) {
                // Android can defer background starts. Reconcile again on resume.
            }
        }
        fun offerUndo(context: Context,row: com.example.habit.data.db.ModeSession) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val undo = PendingIntent.getBroadcast(context,122,Intent(context,UndoPickup::class.java)
                .putExtra("session",row.id),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val clock = Instant.ofEpochMilli(row.endTs!!).atZone(ZoneId.of(row.zoneId)).format(DateTimeFormatter.ofPattern("HH:mm"))
            manager.createNotificationChannel(NotificationChannel("pickup","Pickup detected",NotificationManager.IMPORTANCE_DEFAULT))
            manager.notify(122,Notification.Builder(context,"pickup").setSmallIcon(R.drawable.ic_progress)
                .setContentTitle("Session ended at $clock. Undo?").setContentIntent(undo)
                .addAction(Notification.Action.Builder(null,"Undo",undo).build()).setAutoCancel(true).build())
        }
    }
}

@AndroidEntryPoint
class UndoPickup : BroadcastReceiver() {
    @Inject lateinit var repo: ModeRepository
    override fun onReceive(context: Context,intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { repo.undo(intent.getLongExtra("session",-1)) } finally { pending.finish() }
        }
    }
}
