package com.jerryzwj.jiancar

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/** 一行歌词 */
data class LrcLine(val timeMs: Long, val text: String)

/**
 * LRC 解析。
 * 支持一行多时间戳、[00:22.756] 与 [00:22:75] 两种毫秒写法，跳过 [Verse] 这类段落标记，
 * 并过滤掉《晴天》那种纯注音行（ㄖㄨㄟ ㄙㄡ …）。
 */
object LrcParser {

    private val TIME_TAG = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val BOPOMOFO = Regex("[ㄅ-ㄩˊˇˋ˙]")

    fun parse(lrc: String): List<LrcLine> {
        if (lrc.isBlank()) return emptyList()
        val out = ArrayList<LrcLine>()
        lrc.lineSequence().forEach lineLoop@ { raw ->
            val tags = TIME_TAG.findAll(raw).toList()
            if (tags.isEmpty()) return@lineLoop
            val text = raw.substring(tags.last().range.last + 1).trim()
            if (text.isEmpty()) return@lineLoop
            if (isBopomofo(text)) return@lineLoop

            tags.forEach tagLoop@ { m ->
                val min = m.groupValues[1].toLongOrNull() ?: return@tagLoop
                val sec = m.groupValues[2].toLongOrNull() ?: return@tagLoop
                val frac = m.groupValues[3]
                val ms = when {
                    frac.isEmpty() -> 0L
                    frac.length == 1 -> frac.toLong() * 100
                    frac.length == 2 -> frac.toLong() * 10
                    else -> frac.take(3).toLong()
                }
                out.add(LrcLine(min * 60_000 + sec * 1_000 + ms, text))
            }
        }
        return out.sortedBy { it.timeMs }.distinctBy { it.timeMs to it.text }
    }

    /** 纯注音行：去掉注音字符和非字母后为空 */
    private fun isBopomofo(text: String): Boolean {
        if (!BOPOMOFO.containsMatchIn(text)) return false
        val remain = text.replace(BOPOMOFO, "").replace(Regex("[\\s·\\-]"), "")
        return remain.isEmpty()
    }

    /** 二分查找当前时间对应的歌词行 */
    fun indexAt(lines: List<LrcLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var lo = 0
        var hi = lines.size - 1
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            if (lines[mid].timeMs <= positionMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }
}

/** lrc.cx 兜底歌词源：主接口拿不到时用 */
object LrcFallback {

    private const val TAG = "LrcFallback"
    private const val BASE = "https://api.lrc.cx"

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun fetch(title: String, artist: String): String? = withContext(Dispatchers.IO) {
        if (title.isBlank()) return@withContext null
        val url = buildString {
            append(BASE).append("/lyrics?title=").append(enc(title))
            if (artist.isNotBlank()) append("&artist=").append(enc(artist))
        }
        runCatching {
            val req = Request.Builder().url(url).header("User-Agent", "JianCar/1.0").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string() ?: return@runCatching null
                if (body.trimStart().startsWith("{") && body.contains("\"detail\"")) return@runCatching null
                body.takeIf { it.contains("[") }
            }
        }.onFailure { Log.w(TAG, "兜底歌词失败", it) }.getOrNull()
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}