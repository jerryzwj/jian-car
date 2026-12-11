package com.jerryzwj.jiancar

import android.app.PendingIntent
import android.content.Intent
import android.view.KeyEvent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionResult

/**
 * 播放服务。
 *
 * 方控切歌走两条路：
 *  1. onMediaButtonEvent：方向盘/蓝牙发来的原始按键（KEYCODE_MEDIA_NEXT 等），最直接；
 *  2. onPlayerCommandRequest：通知栏、车机媒体面板发出的 seekToNext/Previous 指令。
 * 两条都转到 Playback 的队列逻辑上，保证「上一首/下一首」在我们自己的队列里走。
 */
class PlayerService : MediaSessionService() {

    companion object {
        /** 与 JianCarApp 里预建的渠道保持一致 */
        const val CHANNEL_ID = "jian_car_media"
        const val NOTIFICATION_ID = 1001
    }

    private var player: ExoPlayer? = null
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        Store.init(this)

        // 媒体通知：显式渠道 + 单色 smallIcon。默认渠道是 LOW 且用彩色启动图当小图标，
        // 车机状态栏既不显示图标，也会因为不是 MediaStyle 而不给媒体卡片。
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider(
                this,
                { NOTIFICATION_ID },
                CHANNEL_ID,
                R.string.notif_channel_name
            ).apply { setSmallIcon(R.drawable.ic_stat_music) }
        )

        val exo = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        player = exo
        Playback.attachServicePlayer(exo)

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        session = MediaSession.Builder(this, exo)
            .setSessionActivity(sessionActivity)
            .setCallback(SessionCallback())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** 划掉任务卡片时保持后台播放（车机场景必须） */
    override fun onTaskRemoved(rootIntent: Intent?) {
        // 不 stopSelf，让 MediaSessionService 继续以前台服务播放
    }

    override fun onDestroy() {
        session?.release()
        session = null
        player?.release()
        player = null
        super.onDestroy()
    }

    private inner class SessionCallback : MediaSession.Callback {

        override fun onMediaButtonEvent(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            intent: Intent,
        ): Boolean {
            @Suppress("DEPRECATION")
            val event = intent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT)
                ?: return super.onMediaButtonEvent(session, controller, intent)

            // 只在按下时动作，抬起直接吞掉，避免一次按键触发两次
            if (event.action == KeyEvent.ACTION_UP) return true

            return when (event.keyCode) {
                KeyEvent.KEYCODE_MEDIA_NEXT -> {
                    Playback.next()
                    true
                }
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                    Playback.prev()
                    true
                }
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_HEADSETHOOK -> {
                    Playback.toggle()
                    true
                }
                KeyEvent.KEYCODE_MEDIA_PLAY -> {
                    Playback.resume()
                    true
                }
                KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                    Playback.pause()
                    true
                }
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                    Playback.seekBy(15_000)
                    true
                }
                KeyEvent.KEYCODE_MEDIA_REWIND -> {
                    Playback.seekBy(-15_000)
                    true
                }
                else -> super.onMediaButtonEvent(session, controller, intent)
            }
        }

        override fun onPlayerCommandRequest(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            command: Int,
        ): Int = when (command) {
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> {
                Playback.next()
                SessionResult.RESULT_SUCCESS
            }
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> {
                Playback.prev()
                SessionResult.RESULT_SUCCESS
            }
            else -> super.onPlayerCommandRequest(session, controller, command)
        }
    }
}