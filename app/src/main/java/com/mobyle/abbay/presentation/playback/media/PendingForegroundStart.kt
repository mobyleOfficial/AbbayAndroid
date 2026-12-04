package com.mobyle.abbay.presentation.playback.media

import android.app.Notification
import android.app.Service
import android.content.pm.ServiceInfo
import androidx.annotation.OptIn
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import com.mobyle.abbay.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A media key (widget, headset, Bluetooth) starts the service with `startForegroundService`, but Media3 only calls
 * `startForeground` once something plays. When there is nothing to resume the system then kills the app
 * (`ForegroundServiceDidNotStartInTimeException`). This goes into the foreground right away with a placeholder in Media3's
 * own notification slot, which Media3 replaces when it shows the player, and leaves it again if nothing gets loaded.
 */
@OptIn(UnstableApi::class)
class PendingForegroundStart(
    private val service: Service,
    private val scope: CoroutineScope,
    private val hasMedia: () -> Boolean,
) {
    private var timeout: Job? = null

    val isPending: Boolean
        get() = timeout?.isActive == true

    fun begin() {
        if (isPending) return
        val isForeground = runCatching {
            ServiceCompat.startForeground(
                service,
                DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID,
                placeholder(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        }.isSuccess
        if (!isForeground) return
        timeout = scope.launch {
            delay(TIMEOUT_MS)
            if (!hasMedia()) leave()
        }
    }

    /** Nothing could be loaded: leaves the foreground and stops, so the placeholder doesn't stay behind. */
    fun abandon() {
        if (!isPending) return
        timeout?.cancel()
        leave()
    }

    private fun leave() {
        ServiceCompat.stopForeground(service, ServiceCompat.STOP_FOREGROUND_REMOVE)
        service.stopSelf()
    }

    private fun placeholder(): Notification {
        createChannel()
        return NotificationCompat.Builder(service, DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID)
            .setSmallIcon(androidx.media3.session.R.drawable.media3_notification_small_icon)
            .setContentTitle(service.getString(R.string.app_name))
            .setSilent(true)
            .build()
    }

    /** Same channel Media3 creates for the player notification, so the placeholder doesn't add one to the settings. */
    private fun createChannel() {
        val channel = NotificationChannelCompat.Builder(
            DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID,
            NotificationManagerCompat.IMPORTANCE_LOW,
        ).setName(service.getString(androidx.media3.session.R.string.default_notification_channel_name)).build()
        NotificationManagerCompat.from(service).createNotificationChannel(channel)
    }

    private companion object {
        /** Long enough for the last book to load, well inside the system's own limit once we are in the foreground. */
        const val TIMEOUT_MS = 10_000L
    }
}
