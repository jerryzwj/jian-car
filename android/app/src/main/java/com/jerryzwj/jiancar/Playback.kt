package com.jerryzwj.jiancar

import android.util.Log
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 播放状态中心（进程内单例）。
 *
 * 队列由本类维护，ExoPlayer 里始终只有一个 MediaItem；
 * 切歌通过「解析 URL -> setMediaItem -> prepare -> play」完成。
 * 方控/通知的上一首下一首由 PlayerService 的 MediaSession 回调转到这里。
 */
object Playback {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controller: MediaController? = null
    private var servicePlayer: Player? = null
    private var listenerBound = false

    private val target: Player?
        get() = controller ?: servicePlayer

    private val _queue = MutableStateFlow<List<Track>>(emptyList())
    val queue: StateFlow<List<Track>> = _queue.asStateFlow()

    private val _index = MutableStateFlow(-1)
    val index: StateFlow<Int> = _index.asStateFlow()

    private val _current = MutableStateFlow<Track?>(null)
    val current: StateFlow<Track?> = _current.asStateFlow()

    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _lyrics = MutableStateFlow<List<LrcLine>>(emptyList())
    val lyrics: StateFlow<List<LrcLine>> = _lyrics.asStateFlow()

    private val _lineIndex = MutableStateFlow(-1)
    val lineIndex: StateFlow<Int> = _lineIndex.asStateFlow()

    private val _position = MutableStateFlow(0L)
    val position: StateFlow<Long> = _position.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _liked = MutableStateFlow(Store.liked)
    val liked: StateFlow<Set<String>> = _liked.asStateFlow()

    fun attachController(c: MediaController) {
        controller = c
        c.addListener(playerListener)
        if (listenerBound) return
        listenerBound = true
        restore()
        startTicker()
    }

    fun attachServicePlayer(p: Player) {
        servicePlayer = p
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playing.value = isPlaying
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> _loading.value = true
                Player.STATE_READY -> {
                    _loading.value = false
                    target?.let {
                        _duration.value = it.duration.coerceAtLeast(0L)
                        _position.value = it.currentPosition
                    }
                }
                Player.STATE_ENDED -> {
                    _loading.value = false
                    next(auto = true)
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _loading.value = false
            _message.value = "播放出错，已切到下一首"
            next(auto = true)
        }
    }

    private fun startTicker() {
        scope.launch {
            while (isActive) {
                val p = target
                if (p != null && p.isPlaying) {
                    _position.value = p.currentPosition
                    _duration.value = p.duration.coerceAtLeast(0L)
                    val idx = LrcParser.indexAt(_lyrics.value, p.currentPosition)
                    _lineIndex.value = idx
                    pushDashLyric(idx)
                }
                delay(250)
            }
        }
    }

    private fun restore() {
        val (saved, savedIndex) = Store.loadQueue()
        if (saved.isEmpty()) return
        _queue.value = saved
        val idx = savedIndex.coerceIn(0, saved.lastIndex)
        _index.value = idx
        _current.value = saved[idx]
    }

    /* ------------------------------ 播放控制 ------------------------------ */

    fun setQueue(list: List<Track>, startIndex: Int) {
        if (list.isEmpty()) return
        _queue.value = list
        val i = startIndex.coerceIn(0, list.lastIndex)
        Store.saveQueue(list, i)
        playAt(i)
    }

    fun playAt(i: Int, auto: Boolean = false) {
        val q = _queue.value
        if (i !in q.indices) return
        val track = q[i]
        _index.value = i
        _current.value = track
        _lyrics.value = emptyList()
        _lineIndex.value = -1
        lastDashLine = Int.MIN_VALUE
        _duration.value = 0L
        _position.value = 0L
        _loading.value = true
        _message.value = "正在准备音频…"
        Store.saveQueue(q, i)

        scope.launch {
            val url = resolve(track)
            if (url.isNullOrBlank()) {
                _loading.value = false
                _message.value = "《${track.title}》暂时拿不到音频"
                return@launch
            }
            val p = target
            if (p == null) {
                _loading.value = false
                _message.value = "播放器还没准备好，请重进应用"
                return@launch
            }
            _message.value = null
            val meta = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
                .setArtworkUri(OpApi.absolute(track.cover)?.toUri())
                .build()
            p.setMediaItem(
                MediaItem.Builder()
                    .setUri(url)
                    .setMediaId(track.key)
                    .setMediaMetadata(meta)
                    .build()
            )
            p.prepare()
            p.play()

            prefetch(i + 1)
            prefetch(i + 2)
            loadLyrics(track)
        }
    }

    /** 方控按键可能同时经由 Activity 与 MediaSession 到达，350ms 内只认一次 */
    private var lastSwitchAt = 0L

    fun next(auto: Boolean = false) {
        val q = _queue.value
        if (q.isEmpty()) return
        if (!auto) {
            val now = android.os.SystemClock.elapsedRealtime()
            if (now - lastSwitchAt < 350) return
            lastSwitchAt = now
        }
        var i = _index.value + 1
        if (i >= q.size) {
            if (auto) {
                _playing.value = false
                return
            }
            i = 0
        }
        playAt(i, auto)
    }

    fun prev() {
        val q = _queue.value
        if (q.isEmpty()) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastSwitchAt < 350) return
        lastSwitchAt = now
        val p = target
        if (p != null && p.currentPosition > 3_000) {
            p.seekTo(0)
            return
        }
        val i = (_index.value - 1 + q.size) % q.size
        playAt(i)
    }

    private var lastToggleAt = 0L

    fun toggle() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastToggleAt < 300) return
        lastToggleAt = now
        val p = target ?: return
        if (p.isPlaying) {
            p.pause()
            return
        }
        if (p.playbackState == Player.STATE_IDLE || p.mediaItemCount == 0) {
            playAt(_index.value.coerceAtLeast(0))
        } else {
            p.play()
        }
    }

    fun resume() {
        val p = target ?: return
        if (p.playbackState == Player.STATE_IDLE) playAt(_index.value.coerceAtLeast(0)) else p.play()
    }

    fun pause() {
        target?.pause()
    }

    fun seekTo(ms: Long) {
        val p = target ?: return
        p.seekTo(ms.coerceIn(0L, maxOf(0L, p.duration)))
    }

    fun seekBy(deltaMs: Long) {
        val p = target ?: return
        p.seekTo((p.currentPosition + deltaMs).coerceIn(0L, maxOf(0L, p.duration)))
    }

    fun setQuality(quality: String) {
        if (Store.quality == quality) return
        Store.quality = quality
        _message.value = "音质已切换为 ${qualityLabel(quality)}，下一首生效"
    }

    fun qualityLabel(q: String): String = when (q) {
        "standard" -> "标准"
        "lossless" -> "无损"
        "hires" -> "高解析"
        else -> "高品质"
    }

    /* ------------------------------ 收藏 ------------------------------ */

    fun toggleLike(track: Track? = _current.value) {
        val t = track ?: return
        val ids = Store.liked.toMutableSet()
        val list = Store.likedTracks().toMutableList()
        if (ids.contains(t.key)) {
            ids.remove(t.key)
            list.removeAll { it.key == t.key }
        } else {
            ids.add(t.key)
            if (list.none { it.key == t.key }) list.add(0, t)
        }
        Store.liked = ids
        Store.setLikedTracks(list)
        _liked.value = ids.toSet()
    }

    /* ------------------------------ 解析与歌词 ------------------------------ */

    private suspend fun resolve(track: Track): String? {
        val cacheKey = "${track.key}|${Store.quality}"
        var taskId = Store.taskId(cacheKey)

        if (taskId != null) {
            val st = OpApi.status(taskId)
            if (st == null) {
                Store.clearTask(cacheKey)
                taskId = null
            } else if (st.status == "completed") {
                return st.audioUrl
            } else if (st.status == "failed") {
                Store.clearTask(cacheKey)
                taskId = null
            }
        }

        if (taskId == null) {
            val created = OpApi.createPlayback(
                platform = track.platform,
                songId = track.id,
                query = "${track.title} ${track.artist}".trim(),
                quality = Store.quality,
            ) ?: return null
            Store.saveTask(cacheKey, created.id)
            taskId = created.id
            if (created.status == "completed") return created.audioUrl
        }

        val id = taskId ?: return null
        repeat(40) {
            delay(1_500)
            val st = OpApi.status(id) ?: return null
            when (st.status) {
                "completed" -> return st.audioUrl
                "failed" -> return null
            }
        }
        return null
    }

    private fun prefetch(i: Int) {
        val q = _queue.value
        if (i !in q.indices) return
        val track = q[i]
        val cacheKey = "${track.key}|${Store.quality}"
        if (Store.taskId(cacheKey) != null) return
        scope.launch(Dispatchers.IO) {
            val created = OpApi.createPlayback(
                platform = track.platform,
                songId = track.id,
                query = "${track.title} ${track.artist}".trim(),
                quality = Store.quality,
            ) ?: return@launch
            Store.saveTask(cacheKey, created.id)
        }
    }

    private suspend fun loadLyrics(track: Track) {
        val cacheKey = "${track.key}|${Store.quality}"
        var plain = Store.taskId(cacheKey)?.let { OpApi.lyricsOfTask(it) }
        if (plain.isNullOrBlank()) plain = OpApi.lyricsByTrack(track)
        if (plain.isNullOrBlank()) plain = LrcFallback.fetch(track.title, track.artist)
        val lines = LrcParser.parse(plain.orEmpty())
        _lyrics.value = lines
        if (lines.isEmpty()) _message.value = "暂无歌词"
    }

    fun currentPosition(): Long = target?.currentPosition ?: _position.value

    /* ---------------- 仪表歌词：用歌词行替换媒体标题 ---------------- */

    /** 最近一次推到系统里的歌词行，避免每 250ms 重复写 */
    private var lastDashLine = Int.MIN_VALUE

    fun setDashLyrics(on: Boolean) {
        Store.dashLyrics = on
        lastDashLine = Int.MIN_VALUE
        val track = _current.value ?: return
        if (on) {
            pushDashLyric(LrcParser.indexAt(_lyrics.value, target?.currentPosition ?: 0L))
        } else {
            pushMeta(track.title, track.artist)
        }
    }

    /**
     * 车机仪表/通知栏读的是 MediaSession 的标题，第三方拿不到仪表写权限，
     * 所以把标题直接写成当前歌词行：仪表显示"歌曲信息"的位置就成了歌词位。
     * 只有整行切换时才写一次，避免高频 IPC。
     */
    private fun pushDashLyric(idx: Int) {
        if (!Store.dashLyrics) return
        if (idx == lastDashLine) return
        val track = _current.value ?: return
        lastDashLine = idx
        val line = _lyrics.value.getOrNull(idx)?.text
        val subtitle = when {
            line == null -> track.artist
            track.artist.isBlank() -> track.title
            else -> "${track.title} · ${track.artist}"
        }
        pushMeta(line ?: track.title, subtitle)
    }

    private fun pushMeta(title: String, subtitle: String) {
        val track = _current.value ?: return
        // 优先用同进程的 ExoPlayer，直连不走 IPC；没有则退回 MediaController
        val p = servicePlayer ?: controller ?: return
        val item = p.currentMediaItem ?: return
        if (item.mediaId != track.key) return
        val meta = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(subtitle)
            .setAlbumTitle(track.album)
            .setArtworkUri(OpApi.absolute(track.cover)?.toUri())
            .build()
        runCatching {
            p.replaceMediaItem(p.currentMediaItemIndex, item.buildUpon().setMediaMetadata(meta).build())
        }.onFailure { Log.w("Playback", "推送仪表歌词失败", it) }
    }
}