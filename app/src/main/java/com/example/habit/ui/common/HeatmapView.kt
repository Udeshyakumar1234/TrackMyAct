package com.example.habit.ui.common

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.habit.core.heatmap.HeatmapGrid
import java.time.*
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HeatmapView(
    ratios: Map<LocalDate, Float>, baseColor: Color, endDate: LocalDate,
    weeks: Int = 53, firstDay: DayOfWeek, quantise: Boolean = true,
    onCellClick: (LocalDate) -> Unit
) {
    val grid = remember(endDate, weeks, firstDay) { HeatmapGrid(endDate, weeks, firstDay) }
    val scroll = rememberScrollState(Int.MAX_VALUE)
    val colors = MaterialTheme.colorScheme
    val onTap by rememberUpdatedState(onCellClick)
    val paint = remember(colors) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.onSurfaceVariant.toArgb() }
    }
    val style = com.example.habit.extras.LocalStyle.current
    val step = listOf(21,28,36)[style.cells].dp
    val gap = listOf(4,6,8)[style.cells].dp
    val top = 32.dp
    val left = 40.dp
    LaunchedEffect(grid,step) { scroll.scrollTo(scroll.maxValue) }
    Canvas(Modifier.horizontalScroll(scroll).size(left + step * weeks, top + step * 7)
        .semantics { contentDescription = "Daily progress for $weeks weeks through $endDate" }
        .pointerInput(grid,step) {
            detectTapGestures { point ->
                val x = point.x - left.toPx()
                val y = point.y - top.toPx()
                val pitch = step.toPx()
                grid.hit(x,y,pitch,gap.toPx(),scroll.value.toFloat())?.let(onTap)
            }
        }) {
        val pitch = step.toPx()
        val side = pitch - gap.toPx()
        val corner = CornerRadius(if (style.rounded) side*.23f else 0f)
        val stroke = Stroke(1.dp.toPx())
        paint.textSize = 12.dp.toPx()
        for (col in 0 until weeks) {
            val x = left.toPx() + col * pitch
            for (row in 0..6) {
                val date = grid.date(col, row) ?: continue
                if (date.dayOfMonth == 1 && col < weeks - 1) {
                    drawContext.canvas.nativeCanvas.drawText(
                        date.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), x, 20.dp.toPx(), paint)
                }
                val origin = Offset(x, top.toPx() + row * pitch)
                val ratio = ratios[date]
                val value = grid.level(ratio, quantise)
                if (value == null) {
                    drawRoundRect(colors.outlineVariant, origin, Size(side,side), corner, style = stroke)
                } else {
                    val fill = if (value == 0f) colors.surfaceVariant
                        else baseColor.copy(alpha = .12f + .88f * value)
                    drawRoundRect(fill, origin, Size(side,side), corner)
                    if (ratio != null && ratio >= 1f) {
                        drawRoundRect(colors.onSurface, origin, Size(side,side), corner, style = stroke)
                    }
                }
            }
        }
        val anchor = scroll.value.toFloat()
        drawRect(colors.surface, Offset(anchor,0f), Size(left.toPx() - 1.dp.toPx(), size.height))
        for (row in 0..6) {
            val day = firstDay.plus(row.toLong())

            drawContext.canvas.nativeCanvas.drawText(day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                    anchor, top.toPx() + row * pitch + side/2 - (paint.ascent()+paint.descent())/2, paint)
        }
    }
}
