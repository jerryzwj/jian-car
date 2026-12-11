package com.jerryzwj.jiancar

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** 轻量本地存储：设置、任务 ID 缓存、收藏、队列与进度 */
object Store {

    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        if (::sp.isInitialized) return
        sp = context.applicationContext.getSharedPreferences("jiancar", Context.MODE_PRIVATE)
    }

    var platform: String
        get() = sp.getString("platform", "applemusic") ?: "applemusic"
        set(value) = sp.edit().putString("platform", value).apply()

    var quality: String
        get() = sp.getString("quality", "high") ?: "high"
        set(value) = sp.edit().putString("quality", value).apply()

    var dark: Boolean
        get() = sp.getBoolean("dark", true)
        set(value) = sp.edit().putBoolean("dark", value).apply()

    /** 仪表歌词：把当前歌词行写进媒体标题，仪表/通知栏读到标题即显示歌词 */
    var dashLyrics: Boolean
        get() = sp.getBoolean("dash_lyrics", true)
        set(value) = sp.edit().putBoolean("dash_lyrics", value).apply()

    var liked: Set<String>
        get() = sp.getStringSet("liked", emptySet())?.toSet() ?: emptySet()
        set(value) = sp.edit().putStringSet("liked", value).apply()

    fun likedTracks(): List<Track> {
        val body = sp.getString("liked_tracks", "") ?: return emptyList()
        return runCatching { decodeQueue(body) }.getOrDefault(emptyList())
    }

    fun setLikedTracks(list: List<Track>) {
        sp.edit().putString("liked_tracks", encodeQueue(list)).apply()
    }

    /** 任务 ID 缓存：key = platform:id|quality */
    fun taskId(key: String): String? = sp.getString("task_$key", null)?.takeIf { it.isNotBlank() }

    fun saveTask(key: String, taskId: String) {
        sp.edit().putString("task_$key", taskId).apply()
    }

    fun clearTask(key: String) {
        sp.edit().remove("task_$key").apply()
    }

    /* ------------------------------ 队列持久化 ------------------------------ */

    fun saveQueue(list: List<Track>, index: Int) {
        sp.edit()
            .putString("queue", encodeQueue(list))
            .putInt("queue_index", index)
            .apply()
    }

    fun loadQueue(): Pair<List<Track>, Int> {
        val body = sp.getString("queue", "") ?: return emptyList<Track>() to -1
        val list = runCatching { decodeQueue(body) }.getOrDefault(emptyList())
        return list to sp.getInt("queue_index", -1)
    }

    var lastPosition: Long
        get() = sp.getLong("position", 0L)
        set(value) = sp.edit().putLong("position", value).apply()

    private fun encodeQueue(list: List<Track>): String {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("platform", t.platform)
                    put("id", t.id)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("cover", t.cover)
                    put("album", t.album)
                    put("durationSec", t.durationSec)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeQueue(body: String): List<Track> {
        if (body.isBlank()) return emptyList()
        val arr = JSONArray(body)
        val out = ArrayList<Track>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            if (id.isBlank()) continue
            out.add(
                Track(
                    platform = o.optString("platform", "applemusic"),
                    id = id,
                    title = o.optString("title"),
                    artist = o.optString("artist"),
                    cover = o.optString("cover"),
                    album = o.optString("album"),
                    durationSec = o.optInt("durationSec", 0),
                )
            )
        }
        return out
    }
}