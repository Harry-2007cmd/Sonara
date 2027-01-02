package dev.sonara.player.playback

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import androidx.core.app.NotificationManagerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import dagger.hilt.android.AndroidEntryPoint
import dev.sonara.player.MainActivity
import dev.sonara.player.R
import dev.sonara.player.appearance.AppearanceSettings
import dev.sonara.player.appearance.ThemeCatalog
import dev.sonara.player.audio.DspCore
import dev.sonara.player.audio.SonaraDspProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Foreground service that owns the ExoPlayer instance and the system media session. */
@AndroidEntryPoint
@UnstableApi
class PlaybackService : MediaSessionService() {
    @Inject
    lateinit var playerController: PlayerController

    @Inject
    lateinit var soundSettings: SoundSettings

    @Inject
    lateinit var appearanceSettings: AppearanceSettings

    private val dspProcessor = SonaraDspProcessor()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var player: ExoPlayer? = null
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()

        val defaultNotificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId("sonara_playback")
            .setChannelName(R.string.notification_channel)
            .build()
        setMediaNotificationProvider(
            SonaraMediaNotificationProvider(
                context = this,
                delegate = defaultNotificationProvider,
                accentColor = {
                    val appearance = appearanceSettings.state.value
                    val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                        Configuration.UI_MODE_NIGHT_YES
                    ThemeCatalog.notificationAccent(
                        themeId = appearance.themeId,
                        dynamicColor = appearance.dynamicColor,
                        dark = dark,
                    ).toInt()
                },
            ),
        )

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            .setRenderersFactory(ProcessorRenderersFactory(this, dspProcessor))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { exo ->
                exo.addListener(object : Player.Listener {
                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = pushParams()
                    override fun onTimelineChanged(timeline: Timeline, reason: Int) = pushParams()
                    override fun onPlaybackStateChanged(playbackState: Int) = pushParams()
                })
            }

        scope.launch {
            soundSettings.state.collect { pushParams() }
        }
        scope.launch {
            appearanceSettings.state.collect { triggerNotificationUpdate() }
        }
        pushParams()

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

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        if (isControllerAllowed(packageName, controllerInfo.packageName, controllerInfo.isTrusted)) {
            session
        } else {
            null
        }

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

    /**
     * Pushes the current preferences and the current track's loudness into the DSP processor.
     *
     * ponytail: the per-track gain follows the main-thread media-item callback, while Media3 can
     * buffer a sliver of a gaplessly auto-advanced track on the playback thread before that
     * callback runs. If that window is ever audible, bind the gain to the renderer's stream
     * change (which runs on the playback thread) instead of this listener.
     */
    private fun pushParams() {
        val state = soundSettings.state.value
        val songId = player?.currentMediaItem?.mediaId?.toLongOrNull()
        val gain = songId?.let { state.gains[it] }
        dspProcessor.setParams(
            DspCore.Params(
                eqEnabled = state.eqEnabled,
                bassDb = state.bassDb,
                trebleDb = state.trebleDb,
                normalizationEnabled = state.normalizationEnabled,
                trackGainDb = gain?.gainDb ?: 0f,
                trackPeakDb = gain?.peakDb,
            ),
        )
    }

    /** Stops audio, removes the notification/media controls, and stops the foreground service. */
    private fun stopPlaybackAndSelf() {
        scope.cancel()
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

    /** Audio sink with Sonara's DSP stage; float output stays off so our processor sees every track. */
    @UnstableApi
    private class ProcessorRenderersFactory(
        context: Context,
        private val processor: AudioProcessor,
    ) : DefaultRenderersFactory(context) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioOutputPlaybackParams: Boolean,
        ): AudioSink = DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(false)
            .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
            .setAudioProcessors(arrayOf(processor))
            .build()
    }

    companion object {
        fun sessionToken(context: Context): SessionToken = SessionToken(
            context.applicationContext,
            ComponentName(context.applicationContext, PlaybackService::class.java),
        )
    }
}

/** Accepts controllers from this package or controllers trusted by Media3, rejecting all others. */
internal fun isControllerAllowed(ownPackage: String, controllerPackage: String, trusted: Boolean): Boolean =
    controllerPackage == ownPackage || trusted
