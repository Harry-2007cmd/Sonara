package dev.sonara.player.playback

import android.app.Notification
import android.content.Context
import android.os.Bundle
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList

/**
 * Wraps Media3's default provider to apply Sonara's theme accent and small icon.
 *
 * ponytail: Android 13+ system media controls (notification shade and lock screen) are rendered by
 * SystemUI and cannot be fully re-skinned by apps. The accent color is best-effort; album art and
 * the system's own light/dark styling still follow the OS. A fully custom RemoteViews provider
 * would fight the system and break media controls on newer Android versions.
 */
@UnstableApi
class SonaraMediaNotificationProvider(
    context: Context,
    private val delegate: DefaultMediaNotificationProvider,
    private val accentColor: () -> Int,
) : MediaNotification.Provider {
    private val appContext = context.applicationContext

    override fun createNotification(
        mediaSession: MediaSession,
        mediaButtonPreferences: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        onNotificationChangedCallback: MediaNotification.Provider.Callback,
    ): MediaNotification {
        val themedCallback = MediaNotification.Provider.Callback { notification ->
            onNotificationChangedCallback.onNotificationChanged(applyTheme(notification))
        }
        val created = delegate.createNotification(
            mediaSession,
            mediaButtonPreferences,
            actionFactory,
            themedCallback,
        )
        return applyTheme(created)
    }

    override fun handleCustomCommand(session: MediaSession, action: String, extras: Bundle): Boolean =
        delegate.handleCustomCommand(session, action, extras)

    override fun getNotificationChannelInfo(): MediaNotification.Provider.NotificationChannelInfo =
        delegate.getNotificationChannelInfo()

    private fun applyTheme(notification: MediaNotification): MediaNotification {
        return runCatching {
            // minSdk is 26, so the platform recoverBuilder is available and preserves the Media3
            // MediaStyle, actions and extras while letting us set the accent color.
            val builder = Notification.Builder.recoverBuilder(appContext, notification.notification)
            builder.setColor(accentColor())
            builder.setSmallIcon(dev.sonara.player.R.drawable.ic_stat_sonara)
            MediaNotification(notification.notificationId, builder.build())
        }.getOrDefault(notification)
    }
}
