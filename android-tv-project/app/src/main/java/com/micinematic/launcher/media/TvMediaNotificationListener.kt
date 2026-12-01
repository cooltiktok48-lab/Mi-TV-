package com.micinematic.launcher.media

import android.app.Notification
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.media.session.MediaSession
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NotificationMediaPayload(
    val packageName: String,
    val title: String,
    val artist: String,
    val album: String,
    val artwork: Bitmap?,
    val sessionToken: MediaSession.Token?,
    val postedAtMs: Long
)

/**
 * Active NotificationListenerService bound by Android TV when the user grants Notification Access.
 *
 * In addition to unlocking MediaSessionManager.getActiveSessions(ComponentName), this service
 * directly inspects posted media notifications (Notification.EXTRA_MEDIA_SESSION, EXTRA_TITLE,
 * EXTRA_TEXT, large icon) so music apps on Xiaomi/Mi TV Android 9+ always report live song info.
 */
class TvMediaNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        scanActiveNotifications()
        onListenerEventCallback?.invoke()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
        _latestMediaNotification.value = null
        onListenerEventCallback?.invoke()
        // If Android unbinds us (e.g. memory pressure) while access is still allowed, ask to be
        // bound again so the switch in Settings and the music info stay ON.
        runCatching {
            NotificationListenerService.requestRebind(android.content.ComponentName(this, TvMediaNotificationListener::class.java))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn != null) {
            extractMediaPayload(sbn)?.let { payload ->
                _latestMediaNotification.value = payload
            }
        }
        onListenerEventCallback?.invoke()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        scanActiveNotifications()
        onListenerEventCallback?.invoke()
    }

    private fun scanActiveNotifications() {
        val list = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        val best = list.mapNotNull { extractMediaPayload(it) }
            .sortedByDescending { it.sessionToken != null }
            .firstOrNull()
        _latestMediaNotification.value = best
    }

    private fun extractMediaPayload(sbn: StatusBarNotification): NotificationMediaPayload? {
        val notif = sbn.notification ?: return null
        val extras = notif.extras ?: return null

        @Suppress("DEPRECATION")
        val token: MediaSession.Token? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
        } else {
            extras.getParcelable(Notification.EXTRA_MEDIA_SESSION) as? MediaSession.Token
        }

        val isMediaCategory = notif.category == Notification.CATEGORY_TRANSPORT ||
            token != null ||
            extras.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
            notif.extras?.getString(Notification.EXTRA_TEMPLATE)?.contains("MediaStyle") == true

        if (!isMediaCategory) return null

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val artist = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
        val album = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty().trim()

        if (title.isBlank() && token == null) return null

        val largeBitmap: Bitmap? = runCatching {
            val largeIcon = notif.getLargeIcon()
            val drawable = largeIcon?.loadDrawable(applicationContext)
            (drawable as? BitmapDrawable)?.bitmap
        }.getOrNull()

        return NotificationMediaPayload(
            packageName = sbn.packageName,
            title = title,
            artist = artist,
            album = album,
            artwork = largeBitmap,
            sessionToken = token,
            postedAtMs = sbn.postTime
        )
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _latestMediaNotification = MutableStateFlow<NotificationMediaPayload?>(null)
        val latestMediaNotification: StateFlow<NotificationMediaPayload?> = _latestMediaNotification.asStateFlow()

        var onListenerEventCallback: (() -> Unit)? = null
    }
}
