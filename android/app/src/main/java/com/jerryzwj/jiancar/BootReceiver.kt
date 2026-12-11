package com.jerryzwj.jiancar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 开机恢复。车机断电重启后，队列与进度已由 Store 持久化，
 * 这里只做状态预热，不自动起播（避免点火瞬间突然响）。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        Store.init(context)
        // 队列与进度已落盘，用户打开应用后点播放即可从上次位置继续
    }
}