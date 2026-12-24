package com.example.habit.extras

import android.appwidget.AppWidgetManager
import android.content.*
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.glance.*
import androidx.glance.action.*
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.appwidget.lazy.*
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import com.example.habit.MainActivity
import com.example.habit.data.db.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

private val variants = listOf("Today","Single habit","Streak","Day ring","Week strip","12-week heatmap","Group")
class WidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = HabitWidget()
}

class HabitWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context,id: GlanceId) {
        val dao = context.database().tracker()
        val prefs = context.options()
        val key = "widget${(id as AppWidgetId).appWidgetId}"
        val kind = prefs.getInt(key,0)
        val end = today()
        val habits = dao.observeHabit().first().filterNot { it.archived }
        val groups = dao.observeHabitGroup().first()
        val group = groups.find { it.id == prefs.getLong(key+"group",-1) } ?: groups.firstOrNull()
        val rows = dao.observeDayProgress().first().groupBy { it.habitId }.mapValues { (_,p) -> p.associate { it.epochDay to it.ratio } }
        val focus = habits.find { it.id == prefs.getLong(key+"habit",-1) } ?: habits.firstOrNull()
        val shown = when (kind) {
            0 -> habits
            6 -> habits.filter { group != null && it.groupId == group.id }
            else -> listOfNotNull(focus)
        }
        val title = if (kind == 6 && group != null) {
            val days = prefs.groupDays(group,shown,rows,end)
            "${group.name} · ${((days[end] ?: 0f)*100).toInt()}%"
        } else variants[kind]
        val labels = shown.map { h ->
            val days = rows[h.id].orEmpty()
            val streak = prefs.grade(days,h.firstDay(),end).streak
            val pct = ((days[end] ?: 0f)*100).toInt()
            if (kind == 2) "${h.name} · $streak days" else "${h.name} · $pct% · ${streak}d"
        }
        val chart = if (kind in 3..5) picture(kind,rows[focus?.id].orEmpty(),end) else null
        provideContent {
            Column(GlanceModifier.fillMaxSize().background(Color(0xff112e32)).padding(10.dp)) {
                Text(title,GlanceModifier.clickable(actionStartActivity<MainActivity>()),
                    style = TextStyle(color = ColorProvider(Color(0xff75edc4))))
                if (shown.isEmpty()) Text("Add habits on Today",style = TextStyle(color = ColorProvider(Color.White)))
                if (chart != null) Image(ImageProvider(chart),title,GlanceModifier.fillMaxWidth().height(64.dp))
                LazyColumn {
                    items(shown.size) { i ->
                        val h = shown[i]
                        val action = if (h.manual) actionSendBroadcast(Intent(context,Toggle::class.java)
                            .setData(android.net.Uri.parse("trackmyact://log/${h.id}")).putExtra("habitId",h.id))
                            else actionStartActivity<MainActivity>()
                        Text(labels[i],GlanceModifier.fillMaxWidth().clickable(action).padding(vertical = 6.dp),
                            style = TextStyle(color = ColorProvider(Color.White)))
                    }
                }
            }
        }
    }

    private fun picture(kind: Int,days: Map<Long,Float>,end: Long): Bitmap {
        val bitmap = Bitmap.createBitmap(360,140,Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = 0xff75edc4.toInt()
        if (kind == 3) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 14f
            paint.alpha = 50
            canvas.drawCircle(180f,70f,60f,paint)
            paint.alpha = 255
            canvas.drawArc(120f,10f,240f,130f,-90f,360*(days[end] ?: 0f),false,paint)
        } else {
            val week = kind == 4
            val last = end+6-LocalDate.ofEpochDay(end).dayOfWeek.value%7
            for (i in 0 until if (week) 7 else 84) {
                val day = if (week) end-6+i else last-83+i
                if (day > end) continue
                val x = if (week) 7f+i*50 else 5f+i/7*30
                val y = if (week) 48f else 2f+i%7*20
                val size = if (week) 42f else 16f
                paint.style = if (day in days) Paint.Style.FILL else Paint.Style.STROKE
                paint.alpha = if (day in days) 35+55*kotlin.math.round(4*days.getValue(day)).toInt() else 80
                canvas.drawRoundRect(x,y,x+size,y+size,4f,4f,paint)
            }
        }
        return bitmap
    }
    companion object {
        suspend fun refresh(context: Context) = HabitWidget().updateAll(context)
    }
}

@Composable
fun WidgetSettings(habits: List<Habit>,groups: List<HabitGroup>) {
    val context = LocalContext.current
    val prefs = context.options()
    val scope = rememberCoroutineScope()
    val ids = AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context,WidgetReceiver::class.java))
    androidx.compose.material3.Text("Add TrackMyAct habits from the home screen widget picker. Choose a view for each widget here. Tap manual habits to toggle them.")
    ids.forEach { id -> key(id) {
        val key = "widget$id"
        var kind by remember { mutableIntStateOf(prefs.getInt(key,0)) }
        var selected by remember { mutableLongStateOf(prefs.getLong(key+"habit",-1)) }
        var group by remember { mutableLongStateOf(prefs.getLong(key+"group",-1)) }
        fun refresh() { scope.launch { HabitWidget.refresh(context) } }
        pick("#$id · ${variants[kind]}",variants) { kind = it; prefs.edit().putInt(key,it).apply(); refresh() }
        if (kind in 1..5) pick(habits.find { it.id == selected }?.name ?: "Select habit",habits.map { it.name }) {
            selected = habits[it].id; prefs.edit().putLong(key+"habit",selected).apply(); refresh()
        }
        if (kind == 6) pick(groups.find { it.id == group }?.name ?: "Select group",groups.map { it.name }) {
            group = groups[it].id; prefs.edit().putLong(key+"group",group).apply(); refresh()
        }
    } }
}
