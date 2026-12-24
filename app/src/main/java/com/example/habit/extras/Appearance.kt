package com.example.habit.extras

import android.content.SharedPreferences
import android.os.Build
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.habit.ui.common.HeatmapView
import java.time.*

private val names = listOf("Dynamic","Jade","Ocean","Iris","Rose","Amber","Slate","Coral","Orchid","Forest","Indigo","Lagoon","Cocoa")
private val light = listOf(0x006C56,0x006C56,0x0058AC,0x6745AB,0xA52A58,0x8B5100,0x42596A,0xA83A22,0x843790,0x386529,0x4249AB,0x006576,0x80523A)
private val night = listOf(0x70E9C1,0x70E9C1,0x95CBFF,0xCFB6FF,0xFFAFCD,0xFFBE65,0xB0D2EF,0xFFAA93,0xF3AEFF,0xACE68F,0xB9BFFF,0x64DFEC,0xECC095)

data class Style(val palette: Int = 0,val mode: Int = 0,val cells: Int = 1,val text: Int = 1,
    val rounded: Boolean = true,val motion: Boolean = true)
val LocalStyle = compositionLocalOf { Style() }

@Composable
fun themeChoice(): Style {
    val prefs = LocalContext.current.options()
    fun read() = Style(prefs.getInt("palette",0).coerceIn(names.indices),
        prefs.getInt("displayMode",if (prefs.getBoolean("amoled",false)) 3 else 0).coerceIn(0,3),
        prefs.getInt("cells",1).coerceIn(0,2),prefs.getInt("textScale",1).coerceIn(0,2),
        prefs.getBoolean("roundCells",true),prefs.getBoolean("motion",true))
    var selection by remember { mutableStateOf(read()) }
    DisposableEffect(prefs) {
        val observer = SharedPreferences.OnSharedPreferenceChangeListener { _,_ -> selection = read() }
        prefs.registerOnSharedPreferenceChangeListener(observer)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(observer) }
    }
    return selection
}

fun palette(index: Int,dark: Boolean): ColorScheme {
    val primary = Color((if (dark) night else light)[index] or 0xff000000.toInt())
    val container = lerp(if (dark) Color.Black else Color.White,primary,if (dark) .25f else .14f)
    return if (dark) darkColorScheme(primary = primary,secondary = primary,primaryContainer = container,
        secondaryContainer = container,onPrimary = Color.Black,onPrimaryContainer = Color.White)
    else lightColorScheme(primary = primary,secondary = primary,primaryContainer = container,
        secondaryContainer = container,onPrimary = Color.White,onPrimaryContainer = Color.Black)
}

@Composable
fun Appearance() {
    val prefs = LocalContext.current.options()
    val style = LocalStyle.current
    @Composable fun choices(title: String,key: String,options: List<String>,value: Int) {
        Text(title,style = MaterialTheme.typography.titleMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEachIndexed { i,label ->
                FilterChip(i == value,{ prefs.edit().putInt(key,i).apply() },{ Text(label) })
            }
        }
    }
    @Composable fun toggle(label: String,key: String,value: Boolean) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label,Modifier.weight(1f))
            Switch(value,{ prefs.edit().putBoolean(key,it).apply() })
        }
    }
    choices("Display","displayMode",listOf("System","Light","Dark","AMOLED"),style.mode)
    Text("Accent · ${names[style.palette]}",style = MaterialTheme.typography.titleMedium)
    val dark = MaterialTheme.colorScheme.background.luminance() < .45f
    names.indices.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pair.forEach { i ->
                FilterChip(style.palette == i,{ prefs.edit().putInt("palette",i).apply() },
                    label = { Text(names[i]) },modifier = Modifier.weight(1f),
                    leadingIcon = {
                        val color = if (i == 0 && Build.VERSION.SDK_INT >= 31) {
                            if (dark) dynamicDarkColorScheme(LocalContext.current).primary
                            else dynamicLightColorScheme(LocalContext.current).primary
                        } else palette(i,dark).primary
                        Box(Modifier.size(18.dp).background(color,CircleShape))
                    })
            }
        }
    }
    if (Build.VERSION.SDK_INT < 31) Text("Dynamic uses Jade on this Android version.")
    choices("Text size","textScale",listOf("Small","Default","Large"),style.text)
    toggle("Animate activity rings","motion",style.motion)
    HorizontalDivider()
    choices("Heatmap spacing","cells",listOf("Compact","Roomy","Large"),style.cells)
    toggle("Rounded cells","roundCells",style.rounded)
    Text("Sample week history",style = MaterialTheme.typography.labelMedium)
    val day = LocalDate.now()
    HeatmapView((0..83).associate { day.minusDays(it.toLong()) to (it%5)/4f },
        MaterialTheme.colorScheme.primary,day,weeks = 12,firstDay = DayOfWeek.SUNDAY) {}
    OutlinedButton({
        val editor = prefs.edit()
        for (key in listOf("palette","displayMode","amoled","cells","roundCells","motion","textScale")) editor.remove(key)
        editor.apply()
    }) { Text("Reset appearance") }
}
