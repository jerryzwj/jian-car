package com.jerryzwj.jiancar

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class JianCarApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Update.init(cacheDir)
        ensureMediaChannel()
    }

    /**
     * 自己先把媒体通知渠道建出来，importance 用 DEFAULT。
     *
     * media3 默认会建同名渠道，但用的是 IMPORTANCE_LOW —— LOW 的通知不占状态栏图标位，
     * 只在通知抽屉里出现。比亚迪 DiLink 的状态栏只读 DEFAULT 及以上，所以这里抢先建好，
     * 系统渠道一旦创建就不能升级 importance，只能先删再建。
     */
    private fun ensureMediaChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val id = PlayerService.CHANNEL_ID
        val exist = nm.getNotificationChannel(id)
        if (exist != null &&
            (exist.importance < NotificationManager.IMPORTANCE_DEFAULT || exist.sound != null)
        ) {
            nm.deleteNotificationChannel(id)
        }
        if (nm.getNotificationChannel(id) == null) {
            val ch = NotificationChannel(
                id,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(ch)
        }
    }
}