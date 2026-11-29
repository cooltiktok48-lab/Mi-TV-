package com.micinematic.launcher.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveMediaSnapshot(
    val permissionGranted: Boolean = false,
    val hasActiveSession: Boolean = false,
    val sourcePackage: String? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artwork: Bitmap? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val canSeek: Boolean = false,
    val statusExplanation: String = ""
)

class TvMediaSessionBridge(private val context: Context) {

    private val componentName = ComponentName(context, TvMediaNotificationListener::class.java)
    private val mediaSessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var activeController: MediaController? = null
    private val _snapshot = MutableStateFlow(ActiveMediaSnapshot())
    val snapshot: StateFlow<ActiveMediaSnapshot> = _snapshot.asStateFlow()

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = pushControllerState()
        override fun onPlaybackStateChanged(state: PlaybackState?) = pushControllerState()
    }

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindBestController(controllers.orEmpty())
        }

    init {
        TvMediaNotificationListener.onListenerEventCallback = {
            refreshFromSystemAndNotifications()
        }
    }

    fun isNotificationListenerEnabled(): Boolean {
        if (TvMediaNotificationListener.isConnected.value) return true
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return flat.contains(componentName.flattenToString()) ||
            flat.contains(context.packageName)
    }

    /**
     * Multi-fallback Notification Access launcher designed for Xiaomi/Mi TV Android 9+ firmwares.
     * Tries direct listener detail screen, standard listener list, special app access, and TV Settings.
     */
    fun openNotificationAccessSettings(): Result<String> = runCatching {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).apply {
                        putExtra(
                            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                            componentName.flattenToString()
                        )
                    } to "Opened Notification Access for MI CINEMATIC LAUNCHER."
                )
            }
            add(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) to
                    "Select MI CINEMATIC LAUNCHER and switch Notification Access ON."
            )
            add(
                Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS") to
                    "Select MI CINEMATIC LAUNCHER and enable Notification Access."
            )
            add(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                } to "On Mi TV: go to Permissions / Special App Access -> Notification Access -> Allow."
            )
            add(
                Intent(Settings.ACTION_SETTINGS) to
                    "On Mi TV: open Apps -> Special app access -> Notification access -> Allow MI CINEMATIC LAUNCHER."
            )
        }

        for ((intent, hint) in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = intent.resolveActivity(context.packageManager) != null
            if (resolved) {
                val started = runCatching { context.startActivity(intent) }.isSuccess
                if (started) return@runCatching hint
            }
        }
        error("Unable to open Notification Access screen automatically. Open Android TV Settings -> Apps -> Special app access -> Notification access -> MI CINEMATIC LAUNCHER.")
    }

    fun startObserving() {
        refreshFromSystemAndNotifications()
    }

    private fun refreshFromSystemAndNotifications() {
        val granted = isNotificationListenerEnabled()
        if (!granted) {
            _snapshot.value = ActiveMediaSnapshot(
                permissionGranted = false,
                hasActiveSession = audioManager.isMusicActive,
                isPlaying = audioManager.isMusicActive,
                title = if (audioManager.isMusicActive) "TV Audio Active (Grant Notification Access for Track Info)" else "",
                artist = if (audioManager.isMusicActive) "System Audio Stream" else "",
                statusExplanation = "Grant Notification Access so MI CINEMATIC LAUNCHER can read live song titles, artist names, and album artwork from Spotify, YouTube Music, JioSaavn, or Plexamp."
            )
            return
        }

        runCatching {
            runCatching {
                mediaSessionManager.removeOnActiveSessionsChangedListener(sessionsChangedListener)
            }
            val sessions = mediaSessionManager.getActiveSessions(componentName)
            mediaSessionManager.addOnActiveSessionsChangedListener(sessionsChangedListener, componentName)
            bindBestController(sessions)
        }.onFailure {
            // Fallback to notification-captured MediaSession.Token if getActiveSessions throws on custom TV ROM
            bindFromNotificationFallback()
        }
    }

    fun stopObserving() {
        runCatching { mediaSessionManager.removeOnActiveSessionsChangedListener(sessionsChangedListener) }
        activeController?.unregisterCallback(controllerCallback)
        activeController = null
    }

    private fun bindBestController(controllers: List<MediaController>) {
        activeController?.unregisterCallback(controllerCallback)
        val chosen = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull()

        if (chosen != null) {
            activeController = chosen
            chosen.registerCallback(controllerCallback)
            pushControllerState()
            return
        }

        // If MediaSessionManager returned no controllers, check active media notifications directly
        bindFromNotificationFallback()
    }

    private fun bindFromNotificationFallback() {
        val notifPayload = TvMediaNotificationListener.latestMediaNotification.value
        if (notifPayload?.sessionToken != null) {
            val tokenController = runCatching { MediaController(context, notifPayload.sessionToken) }.getOrNull()
            if (tokenController != null) {
                activeController = tokenController
                tokenController.registerCallback(controllerCallback)
                pushControllerState()
                return
            }
        }

        if (notifPayload != null) {
            _snapshot.value = ActiveMediaSnapshot(
                permissionGranted = true,
                hasActiveSession = true,
                sourcePackage = notifPayload.packageName,
                title = notifPayload.title,
                artist = notifPayload.artist,
                album = notifPayload.album,
                artwork = notifPayload.artwork,
                isPlaying = audioManager.isMusicActive,
                statusExplanation = ""
            )
            return
        }

        _snapshot.value = ActiveMediaSnapshot(
            permissionGranted = true,
            hasActiveSession = false,
            isPlaying = audioManager.isMusicActive,
            statusExplanation = "Notification Access is active. Start playing music in Spotify, YouTube Music, or any Android TV music app."
        )
    }

    private fun pushControllerState() {
        val controller = activeController ?: return
        val meta = controller.metadata
        val state = controller.playbackState
        val actions = state?.actions ?: 0L
        val notifFallback = TvMediaNotificationListener.latestMediaNotification.value

        val rawTitle = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: notifFallback?.title.orEmpty()
        val rawArtist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: notifFallback?.artist.orEmpty()
        val rawAlbum = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?: notifFallback?.album.orEmpty()
        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: notifFallback?.artwork

        _snapshot.value = ActiveMediaSnapshot(
            permissionGranted = true,
            hasActiveSession = true,
            sourcePackage = controller.packageName,
            title = rawTitle.ifBlank { "Playing Track" },
            artist = rawArtist,
            album = rawAlbum,
            artwork = art,
            isPlaying = state?.state == PlaybackState.STATE_PLAYING || audioManager.isMusicActive,
            positionMs = state?.position ?: 0L,
            durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
            canSeek = (actions and PlaybackState.ACTION_SEEK_TO) != 0L,
            statusExplanation = ""
        )
    }

    private fun sendSystemMediaKey(keyCode: Int) {
        runCatching {
            val now = SystemClock.uptimeMillis()
            val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0)
            val up = KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0)
            audioManager.dispatchMediaKeyEvent(down)
            audioManager.dispatchMediaKeyEvent(up)
        }
    }

    fun togglePlayPause() {
        val c = activeController
        if (c != null) {
            if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
            else c.transportControls.play()
        } else {
            sendSystemMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            refreshFromSystemAndNotifications()
        }
    }

    fun skipNext() {
        val c = activeController
        if (c != null) c.transportControls.skipToNext()
        else sendSystemMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    fun skipPrevious() {
        val c = activeController
        if (c != null) c.transportControls.skipToPrevious()
        else sendSystemMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    fun seekTo(positionMs: Long) {
        activeController?.transportControls?.seekTo(positionMs)
    }
}
