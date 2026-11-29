package com.micinematic.launcher.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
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

    fun isNotificationListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return flat.contains(componentName.flattenToString()) ||
            flat.contains(context.packageName)
    }

    fun openNotificationAccessSettings(): Result<Unit> = runCatching {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun startObserving() {
        if (!isNotificationListenerEnabled()) {
            _snapshot.value = ActiveMediaSnapshot(
                permissionGranted = false,
                statusExplanation = "Enable Notification Access for MI CINEMATIC LAUNCHER in Android TV Settings so the launcher can read active sessions from Spotify, YouTube Music, or Plexamp."
            )
            return
        }
        runCatching {
            val sessions = mediaSessionManager.getActiveSessions(componentName)
            bindBestController(sessions)
            mediaSessionManager.addOnActiveSessionsChangedListener(sessionsChangedListener, componentName)
        }.onFailure { err ->
            _snapshot.value = ActiveMediaSnapshot(
                permissionGranted = false,
                statusExplanation = "Android TV firmware denied MediaSession access: ${err.message ?: "SecurityException"}"
            )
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

        activeController = chosen
        if (chosen == null) {
            _snapshot.value = ActiveMediaSnapshot(
                permissionGranted = true,
                hasActiveSession = false,
                statusExplanation = "No active music session detected. Start playback in Spotify, YouTube Music, or another Android TV media app."
            )
            return
        }
        chosen.registerCallback(controllerCallback)
        pushControllerState()
    }

    private fun pushControllerState() {
        val controller = activeController ?: return
        val meta = controller.metadata
        val state = controller.playbackState
        val actions = state?.actions ?: 0L
        _snapshot.value = ActiveMediaSnapshot(
            permissionGranted = true,
            hasActiveSession = true,
            sourcePackage = controller.packageName,
            title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty().ifBlank { "Untitled Track" },
            artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
            album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),
            artwork = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART),
            isPlaying = state?.state == PlaybackState.STATE_PLAYING,
            positionMs = state?.position ?: 0L,
            durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
            canSeek = (actions and PlaybackState.ACTION_SEEK_TO) != 0L,
            statusExplanation = ""
        )
    }

    fun togglePlayPause() {
        val c = activeController ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
        else c.transportControls.play()
    }

    fun skipNext() { activeController?.transportControls?.skipToNext() }
    fun skipPrevious() { activeController?.transportControls?.skipToPrevious() }
    fun seekTo(positionMs: Long) { activeController?.transportControls?.seekTo(positionMs) }
}
