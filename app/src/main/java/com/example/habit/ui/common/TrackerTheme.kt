package com.example.habit.ui.common

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
fun TrackerTheme(
    dark: Boolean = isSystemInDarkTheme(),
    dynamic: Boolean = true,
    content: @Composable () -> Unit
) {
    val style = com.example.habit.extras.themeChoice()
    val index = style.palette
    val black = style.mode == 3
    val night = if (style.mode == 0) dark else style.mode >= 2
    val colors = if (dynamic && index == 0 && Build.VERSION.SDK_INT >= 31) {
        val context = LocalContext.current
        if (night) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else com.example.habit.extras.palette(index,night)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val scaled = androidx.compose.ui.unit.Density(density.density,density.fontScale * listOf(.9f,1f,1.15f)[style.text])
    androidx.compose.runtime.CompositionLocalProvider(com.example.habit.extras.LocalStyle provides style, androidx.compose.ui.platform.LocalDensity provides scaled) {
    MaterialTheme(colorScheme = if (black) colors.copy(background = androidx.compose.ui.graphics.Color.Black, surface = androidx.compose.ui.graphics.Color.Black) else colors, content = content)
    }
}
