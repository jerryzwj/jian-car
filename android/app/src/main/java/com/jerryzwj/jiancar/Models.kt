package com.jerryzwj.jiancar

/** 一首歌（搜索结果 / 队列项） */
data class Track(
    val platform: String,
    val id: String,
    val title: String,
    val artist: String,
    val cover: String = "",
    val album: String = "",
    val durationSec: Int = 0,
) {
    val key: String get() = "$platform:$id"

    val subtitle: String
        get() = listOf(artist, album).filter { it.isNotBlank() }.joinToString(" · ")
}

/** 播放任务状态 */
data class TaskInfo(
    val id: String,
    val status: String,
    val audioUrl: String?,
    val error: String? = null,
)