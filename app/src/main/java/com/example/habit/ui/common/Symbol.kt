package com.example.habit.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*

enum class Symbol(val path: String) {
    Today("M3 11L12 3L21 11V20Q21 21 20 21H15V14H9V21H4Q3 21 3 20Z"),
    Health("M12 21C9 18 2 14 2 8C2 2 9 1 12 6C15 1 22 2 22 8C22 14 15 18 12 21ZM4 12H8L10 9L13 15L15 12H20"),
    Apps("M4 3H9Q10 3 10 4V9Q10 10 9 10H4Q3 10 3 9V4Q3 3 4 3ZM15 3H20Q21 3 21 4V9Q21 10 20 10H15Q14 10 14 9V4Q14 3 15 3ZM4 14H9Q10 14 10 15V20Q10 21 9 21H4Q3 21 3 20V15Q3 14 4 14ZM15 14H20Q21 14 21 15V20Q21 21 20 21H15Q14 21 14 20V15Q14 14 15 14Z"),
    Modes("M3 9V5Q3 3 5 3H9M15 3H19Q21 3 21 5V9M21 15V19Q21 21 19 21H15M9 21H5Q3 21 3 19V15M8 12A4 4 0 1 0 16 12A4 4 0 1 0 8 12"),
    Settings("M3 7H6M12 7H21M3 17H12M18 17H21M6 7A3 3 0 1 0 12 7A3 3 0 1 0 6 7M12 17A3 3 0 1 0 18 17A3 3 0 1 0 12 17"),
    Sync("M20 10A8 8 0 0 0 6 6L4 9M4 4V9H9M4 14A8 8 0 0 0 18 18L20 15M20 20V15H15"),
    Calendar("M6 5H18Q21 5 21 8V18Q21 21 18 21H6Q3 21 3 18V8Q3 5 6 5ZM3 10H21M8 3V7M16 3V7"),
    Left("M15 6L9 12L15 18"),
    Right("M9 6L15 12L9 18"),
    Walk("M12 4A1.6 1.6 0 1 0 15.2 4A1.6 1.6 0 1 0 12 4M5 13L7 9L12 7L16 12H20M12 7L10 14L15 17L16 22M10 14L8 19L4 21"),
    Moon("M20 15A9 9 0 1 1 9 3A9 9 0 0 0 20 15ZM17 3V9M14 6H20"),
    Target("M20 10A8.5 8.5 0 1 1 14 4M16 12A4 4 0 1 1 12 8M12 12L21 3M17 4V7H20"),
    Workout("M2 10V14M5 7V17M8 5V19M8 12H16M16 5V19M19 7V17M22 10V14"),
    Flame("M11 2C14 9 4 9 5 16A7 7 0 0 0 19 15Q20 11 16 7L15 11Q15 5 11 2ZM10 20Q8 17 12 13Q16 17 14 20"),
    Route("M4 7A2 2 0 1 0 4 3A2 2 0 1 0 4 7M6 5H16A3.5 3.5 0 0 1 16 12H8A3.5 3.5 0 0 0 8 19H18M20 21A2 2 0 1 0 20 17A2 2 0 1 0 20 21")
}

@Composable
fun Mark(symbol: Symbol, tint: Color = LocalContentColor.current, side: Dp = 22.dp, label: String? = null) {
    val path = remember(symbol) { PathParser().parsePathString(symbol.path).toPath() }
    Canvas(Modifier.size(side).semantics { if (label != null) contentDescription = label }) {
        scale(size.width / 24f, size.height / 24f, androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(path, tint, style = Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
