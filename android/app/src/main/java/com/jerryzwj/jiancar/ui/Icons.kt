package com.jerryzwj.jiancar.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/* 自绘图标：避免 ▶ ⏸ 这类字符被系统渲染成彩色 emoji */

@Composable
fun PlayPauseGlyph(playing: Boolean, color: Color, size: Dp = 24.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        if (playing) {
            val barW = w * 0.15f
            val gap = w * 0.13f
            drawRect(
                color = color,
                topLeft = Offset(w / 2 - gap / 2 - barW, h * 0.22f),
                size = Size(barW, h * 0.56f)
            )
            drawRect(
                color = color,
                topLeft = Offset(w / 2 + gap / 2, h * 0.22f),
                size = Size(barW, h * 0.56f)
            )
        } else {
            val path = Path().apply {
                moveTo(w * 0.34f, h * 0.20f)
                lineTo(w * 0.80f, h * 0.50f)
                lineTo(w * 0.34f, h * 0.80f)
                close()
            }
            drawPath(path, color)
        }
    }
}

@Composable
fun SkipGlyph(next: Boolean, color: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val barW = w * 0.11f
        val triTop = h * 0.24f
        val triBottom = h * 0.76f
        if (next) {
            drawRect(color, Offset(w * 0.66f, triTop), Size(barW, triBottom - triTop))
            val path = Path().apply {
                moveTo(w * 0.22f, triTop)
                lineTo(w * 0.62f, h * 0.5f)
                lineTo(w * 0.22f, triBottom)
                close()
            }
            drawPath(path, color)
        } else {
            drawRect(color, Offset(w * 0.22f, triTop), Size(barW, triBottom - triTop))
            val path = Path().apply {
                moveTo(w * 0.78f, triTop)
                lineTo(w * 0.38f, h * 0.5f)
                lineTo(w * 0.78f, triBottom)
                close()
            }
            drawPath(path, color)
        }
    }
}

@Composable
fun HeartGlyph(filled: Boolean, color: Color, size: Dp = 18.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.5f, h * 0.86f)
            cubicTo(w * 0.10f, h * 0.58f, w * 0.06f, h * 0.30f, w * 0.28f, h * 0.20f)
            cubicTo(w * 0.40f, h * 0.15f, w * 0.48f, h * 0.22f, w * 0.5f, h * 0.30f)
            cubicTo(w * 0.52f, h * 0.22f, w * 0.60f, h * 0.15f, w * 0.72f, h * 0.20f)
            cubicTo(w * 0.94f, h * 0.30f, w * 0.90f, h * 0.58f, w * 0.5f, h * 0.86f)
            close()
        }
        if (filled) {
            drawPath(path, color)
        } else {
            drawPath(path, color, style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.08f))
        }
    }
}

@Composable
fun LyricsGlyph(color: Color, size: Dp = 18.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f
        listOf(0.28f to 0.95f, 0.44f to 0.72f, 0.60f to 0.88f, 0.76f to 0.55f).forEach { (y, len) ->
            drawLine(
                color = color,
                start = Offset(w * 0.10f, h * y),
                end = Offset(w * 0.10f + w * 0.85f * len, h * y),
                strokeWidth = stroke,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
    }
}

/** 列表里正在播放的小标记：三根竖条 */
@Composable
fun PlayingBars(color: Color, size: Dp = 14.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val barW = w * 0.18f
        val heights = listOf(0.45f, 0.85f, 0.60f)
        heights.forEachIndexed { i, ratio ->
            val x = i * (barW * 1.9f)
            drawRect(
                color = color,
                topLeft = Offset(x, h * (1f - ratio)),
                size = Size(barW, h * ratio)
            )
        }
    }
}