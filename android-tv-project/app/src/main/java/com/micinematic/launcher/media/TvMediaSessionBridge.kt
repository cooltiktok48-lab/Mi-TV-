package com.micinematic.launcher.media

import android.app.ActivityManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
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

/**
 * What the launcher knows about music playing in another app. Every field comes from the
 * system media session (or the app's media notification); nothing is invented.
 */
data class ActiveMediaSnapshot(
    val permissionGranted: Boolean = false,
    val hasActiveSession: Boolean = false,
    val sourcePackage: String? = null,
    val sourceAppLabel: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artwork: Bitmap? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val canSeek: Boolean = false,
    /** SystemClock.elapsedRealtime() at which positionMs was reported by the app. */
    val positionUpdatedAtElapsedMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val statusExplanation: String = "",
    /**
     * Android 9/10 never grants Notification Access on TVs marked "low RAM" (the Settings switch
     * flips back to OFF). Then the launcher can only tell THAT music is playing, not what.
     */
    val accessBlockedByLowRam: Boolean = false,
    /** AudioManager.isMusicActive: true when any app is playing audio. Needs no permission. */
    val systemMusicActive: Boolean = false
) {
    /** Current position, advanced by elapsed time while playing. */
    fun livePositionMs(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Long {
        if (!isPlaying || positionUpdatedAtElapsedMs <= 0L) return positionMs
        val advanced = positionMs + ((nowElapsedMs - positionUpdatedAtElapsedMs) * playbackSpeed).toLong()
        return if (durationMs > 0L) advanced.coerceIn(0L, durationMs) else advanced.coerceAtLeast(0L)
    }
}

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
        override fun onQueueChanged(queue: MutableList<MediaSession.QueueItem>?) = pushControllerState()
        override fun onSessionDestroyed() {
            activeController = null
            refreshFromSystemAndNotifications()
        }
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

    /**
     * True when the user allowed Notification Access for this exact app. Checked the same way
     * Android Settings does (enabled_notification_listeners), plus the live bound state.
     */
    fun isNotificationListenerEnabled(): Boolean {
        if (TvMediaNotificationListener.isConnected.value) return true
        val pkgs = runCatching { NotificationManagerCompat.getEnabledListenerPackages(context) }
            .getOrDefault(emptySet())
        if (context.packageName in pkgs) return true
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?: return false
        return flat.split(":").any { entry ->
            ComponentName.unflattenFromString(entry)?.let { it == componentName } == true
        }
    }

    /** Android 9/10 ignores Notification Access on low-RAM devices (AOSP NotificationManagerService). */
    fun isLowRamBlocked(): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q && am.isLowRamDevice
    }

    /** Older builds used another package id; two "MI CINEMATIC LAUNCHER" entries confuse Settings. */
    fun olderCopyInstalled(): String? = listOf("com.micinematic.launcher", "com.micinematic.launcher.debug")
        .firstOrNull { pkg ->
            pkg != context.packageName &&
                runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess
        }

    /**
     * Called on every resume: makes sure the listener component is enabled and, when access is
     * allowed but Android has not bound the service yet, asks Android to bind it again.
     */
    fun ensureListenerBound() {
        runCatching {
            val pm = context.packageManager
            if (pm.getComponentEnabledSetting(componentName) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                pm.setComponentEnabledSetting(
                    componentName,
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
        if (isNotificationListenerEnabled() && !TvMediaNotificationListener.isConnected.value) {
            runCatching { NotificationListenerService.requestRebind(componentName) }
        }
    }

    /**
     * Opens Notification Access, trying the most specific screen first. Mi TV firmwares differ,
     * so several fallbacks are attempted; the returned hint tells the user what to switch on.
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
                    } to "Switch Notification Access ON for MI CINEMATIC LAUNCHER, then press Back."
                )
            }
            add(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) to
                    "Select MI CINEMATIC LAUNCHER and switch Notification Access ON, then press Back."
            )
            add(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                } to "Open Permissions / Special app access -> Notification access -> Allow, then press Back."
            )
            add(
                Intent(Settings.ACTION_SETTINGS) to
                    "Go to Apps -> Special app access -> Notification access -> MI CINEMATIC LAUNCHER -> Allow."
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
        error("This TV did not open the Notification Access screen. Open TV Settings -> Apps -> Special app access -> Notification access -> MI CINEMATIC LAUNCHER.")
    }

    fun startObserving() {
        ensureListenerBound()
        refreshFromSystemAndNotifications()
    }

    /** Re-reads permission and sessions, e.g. when returning from Android settings. */
    fun refresh() = refreshFromSystemAndNotifications()

    private fun refreshFromSystemAndNotifications() {
        val granted = isNotificationListenerEnabled()
        if (!granted) {
            // Without Notification Access Android does not let a launcher read media sessions,
            // so report nothing rather than guessing what is playing.
            activeController?.unregisterCallback(controllerCallback)
            activeController = null
            val lowRam = isLowRamBlocked()
            _snapshot.value = ActiveMediaSnapshot(
                permissionGranted = false,
                hasActiveSession = false,
                accessBlockedByLowRam = lowRam,
                systemMusicActive = audioManager.isMusicActive,
                isPlaying = audioManager.isMusicActive,
                statusExplanation = if (lowRam) {
                    "This TV is set up by its maker as a low-memory device, and Android 9/10 never keeps Notification Access on for any app on such TVs. That's why the switch turns back OFF. Play/pause/next still work, but song names can't be read."
                } else {
                    "Allow Notification Access so the launcher can show the song playing in YouTube Music, Spotify or another music app."
                }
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
            // Some TV ROMs throw here; fall back to the session token from the media notification.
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
        activeController = null
        val usable = controllers.filter { it.packageName != context.packageName }
        val chosen = usable.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: usable.firstOrNull {
            it.metadata != null && it.playbackState?.state.let { s ->
                s == PlaybackState.STATE_PAUSED || s == PlaybackState.STATE_BUFFERING
            }
        }

        if (chosen != null) {
            activeController = chosen
            chosen.registerCallback(controllerCallback)
            pushControllerState()
            return
        }

        bindFromNotificationFallback()
    }

    private fun bindFromNotificationFallback() {
        val notifPayload = TvMediaNotificationListener.latestMediaNotification.value
        if (notifPayload?.sessionToken != null) {
            val tokenController = runCatching { MediaController(context, notifPayload.sessionToken) }.getOrNull()
            if (tokenController != null) {
                activeController?.unregisterCallback(controllerCallback)
                activeController = tokenController
                tokenController.registerCallback(controllerCallback)
                pushControllerState()
                return
            }
        }

        activeController = null
        if (notifPayload != null && notifPayload.title.isNotBlank()) {
            _snapshot.value = ActiveMediaSnapshot(
                permissionGranted = true,
                hasActiveSession = true,
                sourcePackage = notifPayload.packageName,
                sourceAppLabel = appLabel(notifPayload.packageName),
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
            isPlaying = false,
            statusExplanation = "Nothing is playing. Start a song in YouTube Music, Spotify or another music app."
        )
    }

    private fun pushControllerState() {
        val controller = activeController ?: return
        val meta = controller.metadata
        val state = controller.playbackState
        val actions = state?.actions ?: 0L
        val notifFallback = TvMediaNotificationListener.latestMediaNotification.value
            ?.takeIf { it.packageName == controller.packageName }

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

        val playbackCode = state?.state ?: PlaybackState.STATE_NONE
        if (rawTitle.isBlank() && (playbackCode == PlaybackState.STATE_NONE ||
                playbackCode == PlaybackState.STATE_STOPPED)
        ) {
            // A session with nothing loaded is not "now playing".
            _snapshot.value = ActiveMediaSnapshot(
                permissionGranted = true,
                hasActiveSession = false,
                statusExplanation = "Nothing is playing. Start a song in YouTube Music, Spotify or another music app."
            )
            return
        }

        val appName = appLabel(controller.packageName)

        _snapshot.value = ActiveMediaSnapshot(
            permissionGranted = true,
            hasActiveSession = true,
            sourcePackage = controller.packageName,
            sourceAppLabel = appName,
            title = rawTitle.ifBlank { appName },
            artist = rawArtist,
            album = rawAlbum,
            artwork = art,
            isPlaying = playbackCode == PlaybackState.STATE_PLAYING ||
                playbackCode == PlaybackState.STATE_BUFFERING,
            positionMs = (state?.position ?: 0L).coerceAtLeast(0L),
            durationMs = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L),
            canSeek = (actions and PlaybackState.ACTION_SEEK_TO) != 0L,
            positionUpdatedAtElapsedMs = state?.lastPositionUpdateTime ?: 0L,
            playbackSpeed = state?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            statusExplanation = "",
            systemMusicActive = audioManager.isMusicActive
        )
    }

    private fun appLabel(pkg: String?): String {
        if (pkg.isNullOrBlank()) return ""
        return runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)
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
            // No controllable session (or no access): the system media key needs no permission.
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
