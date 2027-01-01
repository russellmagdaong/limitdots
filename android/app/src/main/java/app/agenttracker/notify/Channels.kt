package app.agenttracker.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

/** Foreground mode: owned by UsageService. */
const val USAGE_NOTIFICATION_ID = 1
/** Quiet mode: posted by RunModeController, never by the service. */
const val QUIET_NOTIFICATION_ID = 2

object Channels {
    /**
     * Persistent notification with a status-bar icon. DEFAULT importance (so it isn't pushed
     * into the status-bar overflow behind chat apps) but with no sound or vibration, so it stays silent.
     * A new id because Android doesn't let apps raise an existing channel's importance.
     */
    const val LIVE = "usage_live_v2"
    private val RETIRED = listOf("usage_live")
    /** Persistent notification without a status-bar icon (Hidden mode below threshold). Silent. */
    const val QUIET = "usage_quiet"
    /** Reset notifications: the only ones allowed to alert. */
    const val RESETS = "resets"

    fun create(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        RETIRED.forEach { runCatching { nm.deleteNotificationChannel(it) } }
        nm.createNotificationChannels(listOf(
            NotificationChannel(LIVE, "Usage (status bar)", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Your limits, with a small icon next to the clock."
                setSound(null, null); enableVibration(false); setShowBadge(false)
            },
            NotificationChannel(QUIET, "Usage (no icon)", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Your limits in the shade only, used by Hidden mode."
                setSound(null, null); enableVibration(false); setShowBadge(false)
            },
            NotificationChannel(RESETS, "Limit resets", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Tells you when a limit you've used resets."
            },
        ))
    }
}
