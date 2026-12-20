package com.example.playero

import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private val handler = Handler(Looper.getMainLooper())

    private val tick = object : Runnable {
        override fun run() {
            session?.player?.let { saveState(it) }
            handler.postDelayed(this, 5_000)
        }
    }

    private fun saveState(p: Player) {
        if (p.mediaItemCount == 0) return
        val id = p.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        QueueStore.saveState(id, p.currentPosition.coerceAtLeast(0), p.shuffleModeEnabled, p.repeatMode)
    }

    private fun saveQueue(p: Player) {
        if (p.mediaItemCount == 0) return
        QueueStore.saveQueue((0 until p.mediaItemCount).mapNotNull { p.getMediaItemAt(it).mediaId.toLongOrNull() })
    }

    override fun onCreate() {
        super.onCreate()
        QueueStore.init(this)
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                EqController.attach(audioSessionId)
            }

            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = saveQueue(player)

            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) = saveState(player)

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = saveState(player)

            override fun onRepeatModeChanged(repeatMode: Int) = saveState(player)

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                handler.removeCallbacks(tick)
                saveState(player)
                if (isPlaying) handler.postDelayed(tick, 5_000)
            }
        })
        EqController.attach(player.audioSessionId)
        SleepTimer.player = player

        session = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p != null) saveState(p)
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        session?.player?.let { saveState(it) }
        SleepTimer.set(0)
        SleepTimer.player = null
        EqController.release()
        session?.let {
            it.player.release()
            it.release()
        }
        session = null
        super.onDestroy()
    }
}
