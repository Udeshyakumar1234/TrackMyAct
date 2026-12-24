package com.example.habit.watch

import androidx.wear.protolayout.*
import androidx.wear.tiles.TileService
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.watchface.complications.data.*
import androidx.wear.watchface.complications.datasource.*
import com.google.common.util.concurrent.ListenableFuture

private fun <T> ready(result: T): ListenableFuture<T> = object : ListenableFuture<T> {
    override fun get() = result
    override fun get(timeout: Long,unit: java.util.concurrent.TimeUnit) = result
    override fun addListener(task: Runnable,executor: java.util.concurrent.Executor) = executor.execute(task)
    override fun cancel(mayInterruptIfRunning: Boolean) = false
    override fun isCancelled() = false
    override fun isDone() = true
}

class ProgressTile : TileService() {
    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> {
        val rows = goals()
        val count = rows.count { it.ratio >= 1 }
        val action = ActionBuilders.LaunchAction.Builder().setAndroidActivity(ActionBuilders.AndroidActivity.Builder()
            .setPackageName(packageName).setClassName(WatchActivity::class.java.name).build()).build()
        fun line(text: String,size: Float,color: Int) = LayoutElementBuilders.Text.Builder().setText(text)
            .setFontStyle(LayoutElementBuilders.FontStyle.Builder().setSize(DimensionBuilders.sp(size))
                .setColor(ColorBuilders.argb(color)).build()).build()
        val column = LayoutElementBuilders.Column.Builder()
            .setModifiers(ModifiersBuilders.Modifiers.Builder().setClickable(ModifiersBuilders.Clickable.Builder()
                .setId("today").setOnClick(action).build()).build())
            .addContent(line("TODAY",14f,0xff82edc1.toInt()))
            .addContent(line("$count / ${rows.size}",32f,-1))
            .addContent(line("Goals met",14f,-1))
            .addContent(line("Open habits ›",13f,0xff82edc1.toInt())).build()
        return ready(TileBuilders.Tile.Builder().setResourcesVersion("1").setFreshnessIntervalMillis(900000L)
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(column)).build())
    }
    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest) =
        ready(ResourceBuilders.Resources.Builder().setVersion("1").build())
}

class ProgressRing : ComplicationDataSourceService() {
    private fun ring(done: Int,total: Int): ComplicationData {
        val text = PlainComplicationText.Builder("$done/$total").build()
        return RangedValueComplicationData.Builder(done.toFloat(),0f,total.coerceAtLeast(1).toFloat(),
            PlainComplicationText.Builder("$done of $total daily goals completed").build()).setText(text).build()
    }
    override fun onComplicationRequest(request: ComplicationRequest,listener: ComplicationRequestListener) {
        val rows = goals()
        listener.onComplicationData(ring(rows.count { it.ratio >= 1 },rows.size))
    }
    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        if (type == ComplicationType.RANGED_VALUE) ring(3,5) else null
}
