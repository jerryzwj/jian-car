package com.jerryzwj.jiancar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jerryzwj.jiancar.OpApi
import com.jerryzwj.jiancar.Playback
import com.jerryzwj.jiancar.Store
import com.jerryzwj.jiancar.Track
import kotlinx.coroutines.launch

private val TABS = listOf("推荐", "搜索", "收藏", "设置")
private const val PAGE = 12

@Composable
fun CarApp() {
    var dark by remember { mutableStateOf(Store.dark) }
    var tab by remember { mutableStateOf(0) }
    var lyricsOpen by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val appVer = remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0) }.getOrNull()
    }
    val pendingUpdate by com.jerryzwj.jiancar.Update.pending.collectAsState()

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(3000)
        com.jerryzwj.jiancar.Update.silentCheck(appVer?.versionCode ?: 0)
    }

    JianTheme(dark) {
        CarBackground(dark) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val navWidth = (maxWidth * 0.14f).coerceIn(132.dp, 200.dp)
                val nowWidth = (maxWidth * 0.30f).coerceIn(260.dp, 400.dp)

                Row(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp)) {
                    NavRail(
                        width = navWidth,
                        selected = tab,
                        onSelect = { tab = it },
                        dark = dark,
                        updateBadge = pendingUpdate != null,
                        onToggleTheme = {
                            dark = !dark
                            Store.dark = dark
                        }
                    )
                    Spacer(Modifier.width(14.dp))
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        when (tab) {
                            0 -> RecommendPane()
                            1 -> SearchPane()
                            2 -> FavoritesPane()
                            else -> SettingsPane()
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    NowPlayingPane(Modifier.width(nowWidth).fillMaxHeight()) {
                        lyricsOpen = true
                    }
                }
            }

            if (lyricsOpen) {
                androidx.activity.compose.BackHandler { lyricsOpen = false }
                LyricsPage(onClose = { lyricsOpen = false })
            }
        }
    }
}

/* ------------------------------ 左侧导航 ------------------------------ */

@Composable
private fun NavRail(
    width: Dp,
    selected: Int,
    onSelect: (Int) -> Unit,
    dark: Boolean,
    updateBadge: Boolean,
    onToggleTheme: () -> Unit,
) {
    Column(
        Modifier
            .width(width)
            .fillMaxHeight()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 18.dp, horizontal = 12.dp)
    ) {
        Text(
            "简·车乐",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 10.dp, bottom = 4.dp)
        )
        Text(
            "海豹车机版",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 10.dp, bottom = 22.dp)
        )

        TABS.forEachIndexed { index, label ->
            val active = index == selected
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        else Color.Transparent
                    )
                    .clickable { onSelect(index) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .width(4.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent)
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    label,
                    fontSize = 17.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (index == TABS.lastIndex && updateBadge) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        Spacer(Modifier.weight(1f))

        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onToggleTheme() }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (dark) "切换到浅色" else "切换到深色",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            "方控 ← → 切歌",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(start = 12.dp, top = 6.dp)
        )
    }
}

/* ------------------------------ 搜索 ------------------------------ */

@Composable
private fun SearchPane() {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Track>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>("输入歌名或歌手，回车搜索") }
    var visible by remember { mutableStateOf(PAGE) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val current by Playback.current.collectAsState()

    fun doSearch() {
        val q = query.trim()
        if (q.isEmpty() || loading) return
        focus.clearFocus()
        loading = true
        hint = null
        scope.launch {
            val list = OpApi.searchMulti(q, Store.platform)
            results = list
            visible = PAGE
            loading = false
            hint = when {
                list.isEmpty() -> "没搜到结果，换个关键词或换个平台"
                list.size > PAGE -> "共 ${list.size} 首（多平台聚合），已显示 $PAGE 首"
                else -> "共 ${list.size} 首（多平台聚合）"
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                placeholder = { Text("搜索歌曲、歌手", fontSize = 16.sp) },
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { doSearch() })
            )
            Spacer(Modifier.width(10.dp))
            Button(
                onClick = { doSearch() },
                modifier = Modifier.height(56.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text("搜索", fontSize = 17.sp)
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "当前音源：${platformLabel(Store.platform)}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (loading) {
                Spacer(Modifier.width(12.dp))
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
            }
        }

        Spacer(Modifier.height(8.dp))

        if (hint != null) {
            Text(
                hint!!,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 10.dp)
            )
        }

        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(results.take(visible), key = { _, t -> t.key }) { index, track ->
                TrackRow(track, playing = current?.key == track.key) {
                    Playback.setQueue(results, index)
                }
            }
            if (results.size > visible) {
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                        Button(
                            onClick = { visible = (visible + PAGE).coerceAtMost(results.size) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(50.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Text("加载更多（还有 ${results.size - visible} 首）", fontSize = 15.sp)
                        }
                    }
                }
            } else if (results.isNotEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "已到底（接口单平台上限 20 首，已聚合多平台）",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/* ------------------------------ 推荐 ------------------------------ */

@Composable
private fun RecommendPane() {
    var items by remember { mutableStateOf<List<Track>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var hint by remember { mutableStateOf<String?>(null) }
    val current by Playback.current.collectAsState()

    LaunchedEffect(Unit) {
        val list = OpApi.recommendations(30)
        items = list
        loading = false
        if (list.isEmpty()) hint = "推荐暂时拉不到，检查车机网络后点搜索试试"
    }

    Column(Modifier.fillMaxSize()) {
        Text(
            "为你推荐",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            "Apple Music 共享推荐源 · 非个人账号画像",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    hint ?: "暂无推荐",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(items, key = { _, t -> t.key }) { index, track ->
                    TrackRow(track, playing = current?.key == track.key) {
                        Playback.setQueue(items, index)
                    }
                }
            }
        }
    }
}

/* ------------------------------ 收藏 ------------------------------ */

@Composable
private fun FavoritesPane() {
    val liked by Playback.liked.collectAsState()
    val list = remember(liked) { Store.likedTracks().filter { it.key in liked } }
    val current by Playback.current.collectAsState()

    Column(Modifier.fillMaxSize()) {
        Text(
            "我的收藏",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            "共 ${list.size} 首",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )

        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "还没有收藏，播放时点右侧「收藏」即可加入",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(list, key = { _, t -> t.key }) { index, track ->
                    TrackRow(track, playing = current?.key == track.key) {
                        Playback.setQueue(list, index)
                    }
                }
            }
        }
    }
}

/* ------------------------------ 设置 ------------------------------ */

@Composable
private fun SettingsPane() {
    var platform by remember { mutableStateOf(Store.platform) }
    var quality by remember { mutableStateOf(Store.quality) }
    var dash by remember { mutableStateOf(Store.dashLyrics) }

    Column(Modifier.fillMaxSize()) {
        Text(
            "设置",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(16.dp))

        SettingTitle("音源平台")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                "applemusic" to "Apple Music",
                "netease" to "网易云",
                "tencent" to "QQ 音乐",
                "bilibili" to "B 站"
            ).take(4).forEach { (id, label) ->
                Chip(label = label, selected = platform == id) {
                    platform = id
                    Store.platform = id
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        SettingTitle("音质（下一首生效）")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                "standard" to "标准",
                "high" to "高品质",
                "lossless" to "无损",
                "hires" to "高解析"
            ).forEach { (id, label) ->
                Chip(label = label, selected = quality == id) {
                    quality = id
                    Playback.setQuality(id)
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        SettingTitle("仪表歌词（用歌词替换媒体标题）")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Chip(label = "开启", selected = dash) {
                dash = true
                Playback.setDashLyrics(true)
            }
            Chip(label = "关闭", selected = !dash) {
                dash = false
                Playback.setDashLyrics(false)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "仪表和通知栏显示的是媒体标题，第三方没有仪表写权限，所以开启后把标题改成当前歌词行、副标题保留“歌名 · 歌手”，仪表显示歌曲信息的位置就变成歌词位。实际是否出现取决于 DiLink 固件会不会镜像媒体信息；关闭后标题恢复歌名。",
            fontSize = 12.sp,
            lineHeight = 19.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(20.dp))
        SettingTitle("更新")
        val appCtx = LocalContext.current
        val pkg = remember {
            runCatching { appCtx.packageManager.getPackageInfo(appCtx.packageName, 0) }.getOrNull()
        }
        val pending by com.jerryzwj.jiancar.Update.pending.collectAsState()
        var updInfo by remember { mutableStateOf<com.jerryzwj.jiancar.Update.Info?>(null) }
        var updFile by remember { mutableStateOf<java.io.File?>(null) }
        var updStatus by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }
        val uscope = rememberCoroutineScope()

        LaunchedEffect(pending) {
            if (pending != null && updInfo == null) {
                updInfo = pending
                updStatus = "发现新版本 v${pending!!.versionName}：${pending!!.notes}"
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "当前版本 v${pkg?.versionName ?: "?"}（${pkg?.versionCode ?: 0}）",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = {
                    if (busy) return@Button
                    val info = updInfo
                    val file = updFile
                    uscope.launch {
                        busy = true
                        try {
                            when {
                                file != null -> {
                                    com.jerryzwj.jiancar.Update.install(appCtx, file)
                                    updStatus = "已拉起系统安装器，按提示完成安装"
                                }
                                info != null -> {
                                    updStatus = "下载中…"
                                    com.jerryzwj.jiancar.Update.download(listOf(info.apk) + info.mirrors) { pct, done ->
                                        updStatus = if (pct >= 0) "下载中 $pct%（${done / 1048576}MB）"
                                        else "下载中 ${done / 1048576}MB"
                                    }.onSuccess {
                                        updFile = it
                                        updStatus = "下载完成，再点一次「安装」"
                                    }.onFailure {
                                        updStatus = "下载失败：${it.message}"
                                    }
                                }
                                else -> {
                                    updStatus = "检查中…"
                                    com.jerryzwj.jiancar.Update.check()
                                        .onSuccess { remote ->
                                            val cur = pkg?.versionCode ?: 0
                                            if (remote.versionCode > cur) {
                                                updInfo = remote
                                                updStatus = "发现新版本 v${remote.versionName}：${remote.notes}"
                                            } else {
                                                updStatus = "已是最新（v${pkg?.versionName}）"
                                            }
                                        }
                                        .onFailure { updStatus = "检查失败：${it.message}" }
                                }
                            }
                        } finally {
                            busy = false
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(44.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Text(
                    when {
                        updFile != null -> "安装"
                        updInfo != null -> "下载更新"
                        else -> "检查更新"
                    },
                    fontSize = 14.sp
                )
            }
            if (busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        }
        updStatus?.let {
            Text(
                it,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        Spacer(Modifier.height(20.dp))
        SettingTitle("关于")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("简·车乐 v${pkg?.versionName ?: ""} · 比亚迪 12.8 寸（1920×1080）横屏适配", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("接口：music.op.wiki（歌词兜底 lrc.cx）", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("方控：方向盘上一首/下一首/播放暂停，长按快进 15 秒", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("仅限个人收听，不提供对外分发", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingTitle(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surface
            )
            .clickable { onClick() }
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
        )
    }
}

/* ------------------------------ 列表行 ------------------------------ */

@Composable
fun TrackRow(track: Track, playing: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = OpApi.absolute(track.cover),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (playing) FontWeight.SemiBold else FontWeight.Normal,
                color = if (playing) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface
            )
            Text(
                track.subtitle.ifBlank { track.platform },
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (playing) {
            PlayingBars(color = MaterialTheme.colorScheme.primary)
        }
    }
}

fun platformLabel(id: String): String = when (id) {
    "applemusic" -> "Apple Music"
    "netease" -> "网易云"
    "tencent" -> "QQ 音乐"
    "bilibili" -> "B 站"
    "youtubemusic" -> "YouTube Music"
    else -> id
}