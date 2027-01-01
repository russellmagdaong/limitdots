package app.agenttracker.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.IBinder
import app.agenttracker.data.ConnectionProblem
import app.agenttracker.graph
import app.agenttracker.logic.RunMode
import app.agenttracker.notify.Channels
import app.agenttracker.notify.USAGE_NOTIFICATION_ID
import app.agenttracker.notify.buildUsageNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * Foreground mode: keeps the status-bar icon alive, refreshes every 4 minutes (10 after three
 * failures in a row), on network changes, and re-renders the notification every minute from cache.
 * It owns notification [USAGE_NOTIFICATION_ID] and removes it when it stops.
 */
class UsageService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loops: Job? = null
    private var callback: ConnectivityManager.NetworkCallback? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val g = graph
        val settings = runBlocking { g.settingsRepo.current() }
        val notification = buildUsageNotification(this, g.limitsRepo.state.value, settings, Channels.LIVE, System.currentTimeMillis())
        // Must be called even if we're about to stop, or the system crashes the app.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(USAGE_NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(USAGE_NOTIFICATION_ID, notification)
        }
        isForeground = true

        // The controller may have switched to quiet mode while we were starting (or the system restarted us).
        if (g.runMode.current == RunMode.QUIET) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (loops == null) {
            loops = scope.launch {
                launch { refreshLoop() }
                launch { renderLoop() }
            }
            registerNetworkCallback()
        }
        return START_STICKY
    }

    private suspend fun refreshLoop() {
        var failures = 0
        while (scope.isActive) {
            val state = graph.limitsRepo.refresh()
            failures = if (state.problem == ConnectionProblem.UNREACHABLE || state.problem == ConnectionProblem.PC_OFFLINE) failures + 1 else 0
            delay(if (failures >= 3) 10 * MINUTE else 4 * MINUTE)
        }
    }

    private suspend fun renderLoop() {
        while (scope.isActive) {
            delay(MINUTE)
            graph.runMode.apply(graph.limitsRepo.state.value)
        }
    }

    private fun registerNetworkCallback() {
        val cm = getSystemService(ConnectivityManager::class.java)
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                scope.launch { graph.limitsRepo.refresh() }
            }
        }
        runCatching { cm.registerDefaultNetworkCallback(cb) }.onSuccess { callback = cb }
    }

    override fun onDestroy() {
        isForeground = false
        callback?.let { cb -> runCatching { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(cb) } }
        scope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        private const val MINUTE = 60_000L

        /** True between startForeground and onDestroy; the controller only calls stopService then. */
        @Volatile var isForeground = false
    }
}
