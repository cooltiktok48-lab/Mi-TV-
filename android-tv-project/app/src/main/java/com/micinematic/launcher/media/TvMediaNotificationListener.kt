package com.micinematic.launcher.media

import android.service.notification.NotificationListenerService

/**
 * Bound by Android system when the user grants Notification Access.
 * Enables MediaSessionManager.getActiveSessions(ComponentName) on Android 9+ TV devices
 * so Mi Cinematic Launcher can display real album art, metadata, playback state, and controls.
 */
class TvMediaNotificationListener : NotificationListenerService()
