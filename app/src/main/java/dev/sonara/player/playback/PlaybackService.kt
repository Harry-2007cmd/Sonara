package dev.sonara.player.playback

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import dagger.hilt.android.AndroidEntryPoint
import dev.sonara.player.MainActivity
import dev.sonara.player.R
import javax.inject.Inject

/** Foreground service that owns the ExoPlayer instance and the system media session. */
@AndroidEntryPoint
@UnstableApi
class PlaybackService : MediaSessionService() {
    @Inject
    lateinit var playerController: PlayerController

    private var player: ExoPlayer? = null
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelId("sonara_playback")
                .setChannelName(R.string.notification_channel)
                .build(),
        )

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        session = MediaSession.Builder(this, player!!)
            .setSessionActivity(openApp)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /**
     * Media3's default keeps audio playing when the task is removed during active playback.
     * Sonara must stop whenever the app leaves the Recent apps list.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        // Flush the queue and release the in-app controller. No bound controller may remain, or
        // stopSelf() cannot tear the service down cleanly.
        playerController.onAppTaskRemoved()
        stopPlaybackAndSelf()
        // Do not call super.onTaskRemoved(): after releasing the player/session it would try to
        // pause the released session again. Media3 explicitly supports overriding this without
        // calling super.
    }

    /** Stops audio, removes the notification/media controls, and stops the foreground service. */
    private fun stopPlaybackAndSelf() {
        val currentPlayer = player
        val currentSession = session
        player = null
        session = null

        // Pause first so audio stops immediately even if a client remains bound. Release the
        // session before the player so its player listener is detached while the player is alive.
        currentPlayer?.pause()
        currentSession?.release()
        currentPlayer?.release()
        stopForeground(STOP_FOREGROUND_REMOVE)
        // Media3 cancels both the foreground notification and its posted notification id.
        NotificationManagerCompat.from(this).cancel(DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID)
        stopSelf()
    }

    override fun onDestroy() {
        stopPlaybackAndSelf()
        super.onDestroy()
    }

    companion object {
        fun sessionToken(context: Context): SessionToken = SessionToken(
            context.applicationContext,
            ComponentName(context.applicationContext, PlaybackService::class.java),
        )
    }
}
