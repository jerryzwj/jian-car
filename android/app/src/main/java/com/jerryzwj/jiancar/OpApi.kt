package com.jerryzwj.jiancar

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * music.op.wiki 接口封装。
 *
 * 核心流程：search -> POST /playbacks -> 轮询 status -> completed 时取 audio_url。
 * 注意：
 *  1. audio_url 带 rev，会随重新生成变化，不要持久化 URL，只持久化任务 ID；
 *  2. 任务 404 时用 platform + id + query + quality 重建；
 *  3. 媒体域名与 API 域名不同，必须用响应里给的完整地址。
 */
object OpApi {

    const val BASE = "https://music.op.wiki"
    private const val UA = "JianCar/1.0 (Android)"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    fun absolute(path: String?): String? {
        if (path.isNullOrBlank() || path == "null") return null
        return when {
            path.startsWith("http") -> path
            path.startsWith("/") -> BASE + path
            else -> "$BASE/$path"
        }
    }

    fun coverOf(taskId: String): String = "$BASE/api/v1/playbacks/$taskId/cover"

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    private fun text(url: String, postBody: String? = null): String? {
        repeat(2) { attempt ->
            try {
                val builder = Request.Builder().url(url).header("User-Agent", UA)
                val req = if (postBody == null) {
                    builder.get().build()
                } else {
                    builder.post(postBody.toRequestBody("application/json; charset=utf-8".toMediaType())).build()
                }
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string()
                    if (!resp.isSuccessful || body.isNullOrBlank()) return null
                    return body
                }
            } catch (e: Exception) {
                Thread.sleep(400L * (attempt + 1))
            }
        }
        return null
    }

    /* ------------------------------ 搜索 / 推荐 ------------------------------ */

    suspend fun search(platform: String, query: String, limit: Int = 30): List<Track> =
        withContext(Dispatchers.IO) {
            val body = text("$BASE/api/v1/search?platform=${enc(platform)}&q=${enc(query)}&limit=$limit")
                ?: return@withContext emptyList()
            runCatching { parseTracks(body, platform) }.getOrDefault(emptyList())
        }

    /**
     * 多平台聚合搜索。
     * 该接口单平台最多只回 20 条，且不支持 offset/page（实测 offset/page/skip/start/cursor 均无效），
     * 所以"更多结果"只能靠多平台并发查询再合并去重。
     */
    suspend fun searchMulti(query: String, primary: String): List<Track> = coroutineScope {
        val order = listOf(primary) + listOf("applemusic", "netease", "tencent", "bilibili")
            .filter { it != primary }
        order.map { p ->
            async(Dispatchers.IO) { runCatching { search(p, query, 20) }.getOrDefault(emptyList()) }
        }.awaitAll().flatten().distinctBy { it.key }
    }

    suspend fun recommendations(limit: Int = 24): List<Track> = withContext(Dispatchers.IO) {
        val body = text("$BASE/api/v1/recommendations?platform=applemusic&limit=$limit")
            ?: return@withContext emptyList()
        runCatching { parseTracks(body, "applemusic") }.getOrDefault(emptyList())
    }

    private fun parseTracks(body: String, fallbackPlatform: String): List<Track> {
        val arr = JSONArray(body)
        val out = ArrayList<Track>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val song = o.optString("song")
            if (id.isBlank() || song.isBlank()) continue
            out.add(
                Track(
                    platform = o.optString("platform").ifBlank { fallbackPlatform },
                    id = id,
                    title = song,
                    artist = o.optString("singer"),
                    cover = o.optString("cover"),
                )
            )
        }
        return out.distinctBy { it.key }
    }

    /* ------------------------------ 播放任务 ------------------------------ */

    suspend fun createPlayback(
        platform: String,
        songId: String,
        query: String,
        quality: String,
    ): TaskInfo? = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("platform", platform)
            put("query", query)
            put("selected_id", songId)
            put("quality", quality)
            put("include_cover", false)
        }.toString()

        val body = text("$BASE/api/v1/playbacks", payload) ?: return@withContext null
        runCatching {
            val root = JSONObject(body)
            val playback = root.optJSONObject("playback")
            val id = playback?.optString("id").orEmpty()
            if (id.isBlank()) return@runCatching null
            TaskInfo(
                id = id,
                status = playback?.optString("status").orEmpty().ifBlank { "queued" },
                audioUrl = absolute(root.optString("audio_url").ifBlank { playback?.optString("audio_url") }),
                error = playback?.optString("error")?.takeIf { it.isNotBlank() && it != "null" },
            )
        }.getOrNull()
    }

    suspend fun status(taskId: String): TaskInfo? = withContext(Dispatchers.IO) {
        if (taskId.isBlank()) return@withContext null
        val body = text("$BASE/api/v1/playbacks/$taskId") ?: return@withContext null
        runCatching {
            val o = JSONObject(body)
            TaskInfo(
                id = o.optString("id").ifBlank { taskId },
                status = o.optString("status"),
                audioUrl = absolute(o.optString("audio_url")),
                error = o.optString("error").takeIf { it.isNotBlank() && it != "null" },
            )
        }.getOrNull()
    }

    /* ------------------------------ 歌词 ------------------------------ */

    suspend fun lyricsOfTask(taskId: String): String? = withContext(Dispatchers.IO) {
        if (taskId.isBlank()) return@withContext null
        val body = text("$BASE/api/v1/playbacks/$taskId/lyrics") ?: return@withContext null
        runCatching {
            val o = JSONObject(body)
            if (!o.optBoolean("available", false)) null
            else o.optString("plain").takeIf { it.isNotBlank() && it != "null" }
        }.getOrNull()
    }

    suspend fun lyricsByTrack(track: Track): String? = withContext(Dispatchers.IO) {
        val url = buildString {
            append(BASE).append("/api/v1/lyrics?platform=").append(enc(track.platform))
            append("&track_id=").append(enc(track.id))
            if (track.title.isNotBlank()) append("&title=").append(enc(track.title))
            if (track.artist.isNotBlank()) append("&artist=").append(enc(track.artist))
            if (track.durationSec > 0) append("&duration=").append(track.durationSec)
        }
        val body = text(url) ?: return@withContext null
        runCatching {
            val o = JSONObject(body)
            if (!o.optBoolean("available", false)) null
            else o.optString("plain").takeIf { it.isNotBlank() && it != "null" }
        }.getOrNull()
    }
}