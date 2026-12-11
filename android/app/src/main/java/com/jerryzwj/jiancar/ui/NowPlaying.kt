package com.jerryzwj.jiancar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jerryzwj.jiancar.OpApi
import com.jerryzwj.jiancar.Playback

/* ------------------------------ 右侧正在播放 ------------------------------ */

@Composable
fun NowPlayingPane(modifier: Modifier, onOpenLyrics: () -> Unit) {
    val current by Playback.current.collectAsState()
    val playing by Playback.playing.collectAsState()
    val loading by Playback.loading.collectAsState()
    val position by Playback.position.collectAsState()
    val duration by Playback.duration.collectAsState()
    val message by Playback.message.collectAsState()
    val liked by Playback.liked.collectAsState()

    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
            .padding(16.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { onOpenLyrics() },
            contentAlignment = Alignment.Center
        ) {
            val cover = OpApi.absolute(current?.cover)
            if (cover != null) {
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text("未播放", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (loading) {
                Text(
                    "加载中",
                    fontSize = 12.sp,
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x88000000))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            current?.title ?: "选一首歌开始",
            fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            current?.subtitle ?: "支持方向盘切歌",
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(Modifier.height(10.dp))

        var drag by remember { mutableStateOf<Float?>(null) }
        val fraction = when {
            duration <= 0L -> 0f
            drag != null -> drag!!
            else -> (position.toFloat() / duration).coerceIn(0f, 1f)
        }
        Slider(
            value = fraction,
            onValueChange = { drag = it },
            onValueChangeFinished = {
                val target = drag
                if (target != null && duration > 0) Playback.seekTo((target * duration).toLong())
                drag = null
            },
            modifier = Modifier.fillMaxWidth().height(28.dp)
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(fmtPos(position), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(fmt(duration), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(8.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundButton(size = 56.dp, primary = false, onClick = { Playback.prev() }) {
                SkipGlyph(next = false, color = MaterialTheme.colorScheme.onSurface)
            }
            RoundButton(size = 68.dp, primary = true, onClick = { Playback.toggle() }) {
                PlayPauseGlyph(playing = playing, color = Color.White, size = 26.dp)
            }
            RoundButton(size = 56.dp, primary = false, onClick = { Playback.next() }) {
                SkipGlyph(next = true, color = MaterialTheme.colorScheme.onSurface)
            }
        }

        Spacer(Modifier.height(10.dp))

        val isLiked = current?.key?.let { it in liked } == true

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            SmallAction(onClick = { Playback.toggleLike(current) }) {
                HeartGlyph(
                    filled = isLiked,
                    color = if (isLiked) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (isLiked) "已收藏" else "收藏",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SmallAction(onClick = { onOpenLyrics() }) {
                LyricsGlyph(color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text("歌词", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.weight(1f))

        if (message != null) {
            Text(
                message!!,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RoundButton(
    size: androidx.compose.ui.unit.Dp,
    primary: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                if (primary) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun SmallAction(onClick: () -> Unit, content: @Composable () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

/* ------------------------------ 全屏歌词 ------------------------------ */

@Composable
fun LyricsPage(onClose: () -> Unit) {
    val lines by Playback.lyrics.collectAsState()
    val pos by Playback.position.collectAsState()
    val current by Playback.current.collectAsState()
    val listState = rememberLazyListState()
    val lineIndex = com.jerryzwj.jiancar.LrcParser.indexAt(lines, pos)

    LaunchedEffect(lineIndex) {
        if (lineIndex >= 0 && lines.isNotEmpty()) {
            listState.animateScrollToItem(lineIndex)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "← 返回",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onClose() }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        current?.title ?: "未播放",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        current?.artist ?: "",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    Playback.qualityLabel(com.jerryzwj.jiancar.Store.quality),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(10.dp))

            if (lines.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "暂无歌词",
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 160.dp)
                ) {
                    itemsIndexed(lines) { index, line ->
                        val active = index == lineIndex
                        Text(
                            line.text,
                            fontSize = if (active) 34.sp else 21.sp,
                            lineHeight = if (active) 44.sp else 30.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            color = if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { Playback.seekTo(line.timeMs) }
                                .padding(vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun fmt(ms: Long): String {
    if (ms <= 0) return "--:--"
    val total = ms / 1000
    return "%d:%02d".format(total / 60, total % 60)
}

private fun fmtPos(ms: Long): String {
    if (ms <= 0) return "0:00"
    val total = ms / 1000
    return "%d:%02d".format(total / 60, total % 60)
}