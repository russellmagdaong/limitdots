package app.agenttracker.service

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import app.agenttracker.data.UiState
import app.agenttracker.logic.RunMode
import app.agenttracker.logic.chooseRunMode
import app.agenttracker.notify.Channels
import app.agenttracker.notify.QUIET_NOTIFICATION_ID
import app.agenttracker.notify.USAGE_NOTIFICATION_ID
import app.agenttracker.notify.buildUsageNotification
import app.agenttracker.settings.Settings
import app.agenttracker.work.QuietRefreshWorker
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps the app in the right run mode and the usage notification current.
 *
 * FOREGROUND: UsageService owns notification [USAGE_NOTIFICATION_ID] on the LIVE channel.
 * QUIET: no service; notification [QUIET_NOTIFICATION_ID] (a different id, so it never inherits the
 * foreground service's flags or raised importance) on the QUIET channel, refreshed by WorkManager.
 */
class RunModeController(
    context: Context,
    private val settings: suspend () -> Settings,
    private val clock: () -> Long = System::currentTimeMillis,
    private val startQuietWork: (Context) -> Unit = ::enqueueQuietWork,
    private val stopQuietWork: (Context) -> Unit = { WorkManager.getInstance(it).cancelUniqueWork(QUIET_WORK) },
) {
    private val context = context.applicationContext
    private val mutex = Mutex()

    /** The mode the app is in (or switching to). UsageService reads it to decide whether to stay. */
    @Volatile var current: RunMode? = null
        private set

    suspend fun apply(state: UiState) = mutex.withLock {
        val s = settings()
        val now = clock()
        val wanted = chooseRunMode(s, state.snapshot, now)
        val mode = if (wanted != current) switchTo(wanted) else wanted
        current = mode
        val nm = NotificationManagerCompat.from(context)
        when (mode) {
            RunMode.FOREGROUND -> {
                nm.cancel(QUIET_NOTIFICATION_ID)
                post(USAGE_NOTIFICATION_ID, buildUsageNotification(context, state, s, Channels.LIVE, now))
            }
            RunMode.QUIET -> {
                // Without the service the foreground notification must go (cancel is ignored while it's still foreground).
                nm.cancel(USAGE_NOTIFICATION_ID)
                // If the platform refused the service in Ring/Number mode, keep the icon via the LIVE channel.
                val channel = if (wanted == RunMode.FOREGROUND) Channels.LIVE else Channels.QUIET
                post(QUIET_NOTIFICATION_ID, buildUsageNotification(context, state, s, channel, now))
            }
        }
    }

    private fun switchTo(mode: RunMode): RunMode = when (mode) {
        RunMode.FOREGROUND -> try {
            context.startForegroundService(Intent(context, UsageService::class.java))
            stopQuietWork(context)
            RunMode.FOREGROUND
        } catch (e: ForegroundServiceStartNotAllowedException) {
            Log.w(TAG, "foreground service not allowed right now; staying quiet", e)
            startQuietWork(context)
            RunMode.QUIET
        }
        RunMode.QUIET -> {
            // Stopping a service before it has called startForeground crashes the app, so only stop it
            // once it's foreground; otherwise it sees `current == QUIET` and stops itself.
            if (UsageService.isForeground) context.stopService(Intent(context, UsageService::class.java))
            startQuietWork(context)
            RunMode.QUIET
        }
    }

    private fun post(id: Int, notification: Notification) {
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // Notifications not allowed yet; nothing to show.
        }
    }

    companion object {
        const val QUIET_WORK = "quiet-refresh"
        private const val TAG = "RunModeController"

        fun enqueueQuietWork(context: Context) {
            val request = PeriodicWorkRequestBuilder<QuietRefreshWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(QUIET_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
