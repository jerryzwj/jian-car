package com.jerryzwj.jiancar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object Palette {
    val Green = Color(0xFF2FBF71)
    val Blue = Color(0xFF4C8DFF)

    val DarkBg1 = Color(0xFF0B1220)
    val DarkBg2 = Color(0xFF17203A)
    val DarkText = Color(0xFFE8EDF7)
    val DarkTextDim = Color(0x99C7D2E5)

    val LightBg1 = Color(0xFFF5F7FB)
    val LightBg2 = Color(0xFFE2EAF6)
    val LightText = Color(0xFF17203A)
    val LightTextDim = Color(0xFF5A6478)

    val CardDark = Color(0x14FFFFFF)
    val CardLight = Color(0xCCFFFFFF)
}

@Composable
fun JianTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) {
        darkColorScheme(
            primary = Palette.Green,
            onPrimary = Color.White,
            secondary = Palette.Blue,
            background = Palette.DarkBg1,
            onBackground = Palette.DarkText,
            surface = Color(0x14FFFFFF),
            onSurface = Palette.DarkText,
            surfaceVariant = Color(0x0FFFFFFF),
            onSurfaceVariant = Palette.DarkTextDim,
        )
    } else {
        lightColorScheme(
            primary = Palette.Green,
            onPrimary = Color.White,
            secondary = Palette.Blue,
            background = Palette.LightBg1,
            onBackground = Palette.LightText,
            surface = Color(0xCCFFFFFF),
            onSurface = Palette.LightText,
            surfaceVariant = Color(0x66FFFFFF),
            onSurfaceVariant = Palette.LightTextDim,
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun CarBackground(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) {
        listOf(Palette.DarkBg1, Palette.DarkBg2)
    } else {
        listOf(Palette.LightBg1, Palette.LightBg2)
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(colors))
    ) { content() }
}