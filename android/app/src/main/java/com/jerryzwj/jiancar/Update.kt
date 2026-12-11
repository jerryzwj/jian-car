package com.jerryzwj.jiancar

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * 内置更新：读 version.json，比对 versionCode，下载 APK 并拉起系统安装器。
 *
 * version.json 放在 GitHub 仓库根目录，示例：
 * { "versionCode": 3, "versionName": "1.0.2",
 *   "apk": "https://github.com/…/releases/download/v1.0.2/…apk",
 *   "size": 9261085, "notes": "…" }
 *
 * 车机上第三方 App 不能静默安装，所以下载完只能拉起系统安装器，需要用户点两下；
 * 首次会要求"允许安装未知应用"，这一步绕不过去。
 */
object Update {

    /**
     * 主源 jsDelivr（GitHub 镜像，国内可直连），次源 GitHub raw，最后个人站点。
     * 车机走移动网络时裸 GitHub 常被墙，所以默认优先 jsDelivr。
     */
    /**
     * 第一源走 GitHub 内容 API：它是动态接口、没有 CDN 缓存，发版后立刻能读到新版本号；
     * jsDelivr 有 12 小时边缘缓存（连 ?t= 都不绕），只能当兜底。
     */
    private const val API_SOURCE = "https://api.github.com/repos/jerryzwj/jian-car/contents/version.json?ref=main"

    private val SOURCES = listOf(
        API_SOURCE,
        "https://cdn.jsdelivr.net/gh/jerryzwj/jian-car@main/version.json",
        "https://raw.githubusercontent.com/jerryzwj/jian-car/main/version.json",
        "https://winjun.page.gd/jian-car/version.json",
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    data class Info(
        val versionCode: Int,
        val versionName: String,
        val apk: String,
        val mirrors: List<String>,
        val size: Long,
        val notes: String,
    )

    /** 静默检查到的新版本，用于导航栏小红点 */
    private val _pending = MutableStateFlow<Info?>(null)
    val pending: StateFlow<Info?> = _pending.asStateFlow()

    /** 启动时静默检查一次，只在发现新版时留下状态，不打扰用户 */
    suspend fun silentCheck(currentCode: Int) {
        check().onSuccess { info ->
            if (info.versionCode > currentCode) _pending.value = info
        }
    }

    /** 成功则返回远端版本信息（可能不比当前新，由调用方判断） */
    suspend fun check(): Result<Info> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for (url in SOURCES) {
            val r = runCatching {
                // 带时间戳绕过 jsDelivr / 运营商缓存，否则发版后会读到旧版本号
                val bust = if (url.contains("?")) "&t=" else "?t="
                val req = Request.Builder()
                    .url(url + bust + System.currentTimeMillis())
                    .header("User-Agent", "JianCar")
                    .header("Cache-Control", "no-cache")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body?.string().orEmpty()
                    // 内容 API 返回 {"content":"<base64>","encoding":"base64"}，需要解码后再解析
                    val json = if (body.contains("\"content\"")) {
                        val b64 = JSONObject(body).optString("content").replace("\n", "")
                        if (b64.isEmpty()) error("空内容")
                        String(android.util.Base64.decode(b64, android.util.Base64.DEFAULT), Charsets.UTF_8)
                    } else body
                    val o = JSONObject(json)
                    val mirrors = buildList {
                        val arr = o.optJSONArray("mirrors")
                        if (arr != null) for (i in 0 until arr.length()) {
                            arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                    Info(
                        versionCode = o.optInt("versionCode"),
                        versionName = o.optString("versionName"),
                        apk = o.optString("apk"),
                        mirrors = mirrors,
                        size = o.optLong("size"),
                        notes = o.optString("notes"),
                    )
                }
            }
            if (r.isSuccess) return@withContext r
            lastError = r.exceptionOrNull()
        }
        Result.failure(lastError ?: IllegalStateException("检查更新失败"))
    }

    /** 依次尝试主地址与镜像，任一成功即返回；失败会把每个地址的错误信息拼起来 */
    suspend fun download(urls: List<String>, onProgress: (Int, Long) -> Unit): Result<File> =
        withContext(Dispatchers.IO) {
            val dir = File(APP_CACHE, "update").apply { mkdirs() }
            val out = File(dir, "jian-car-update.apk")
            var last: Throwable? = null
            for (url in urls.distinct().filter { it.isNotBlank() }) {
                val r = runCatching {
                    if (out.exists()) out.delete()
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", "Mozilla/5.0 JianCar")
                        .header("Accept", "*/*")
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code}")
                        val total = resp.body?.contentLength() ?: -1L
                        resp.body?.byteStream()?.use { input ->
                            out.outputStream().use { os ->
                                val buf = ByteArray(64 * 1024)
                                var read: Int
                                var done = 0L
                                var lastTick = 0L
                                while (input.read(buf).also { read = it } > 0) {
                                    os.write(buf, 0, read)
                                    done += read
                                    val now = System.currentTimeMillis()
                                    if (now - lastTick > 150) {
                                        lastTick = now
                                        val pct = if (total > 0) ((done * 100) / total).toInt() else -1
                                        onProgress(pct, done)
                                    }
                                }
                            }
                        }
                    }
                    if (out.length() < 1024 * 512) error("文件不完整 ${out.length()}B")
                    onProgress(100, out.length())
                    out
                }
                if (r.isSuccess) return@withContext r
                last = r.exceptionOrNull()
            }
            Result.failure(last ?: IllegalStateException("下载失败"))
        }

    /** 拉起系统安装器；没有"安装未知应用"权限时先跳去授权 */
    fun install(context: Context, file: File): Result<Unit> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            error("已跳转到「安装未知应用」授权，允许后回来再点安装")
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /** App 启动时塞进来的 cache 目录（Android 12 起不能跨进程硬编码路径） */
    lateinit var APP_CACHE: File
        private set

    fun init(cacheDir: File) {
        APP_CACHE = cacheDir
    }
}