package app.agenttracker.logic

import app.agenttracker.data.Snapshot
import app.agenttracker.settings.Settings
import app.agenttracker.settings.StatusIconMode

/**
 * FOREGROUND: foreground service with a status-bar icon (LOW channel).
 * QUIET: no service; ongoing notification on a MIN channel (no status-bar icon), refreshed by WorkManager.
 */
enum class RunMode { FOREGROUND, QUIET }

fun chooseRunMode(settings: Settings, snapshot: Snapshot?, now: Long): RunMode = when (settings.statusIcon) {
    StatusIconMode.RING, StatusIconMode.NUMBER -> RunMode.FOREGROUND
    StatusIconMode.HIDDEN -> {
        val highest = snapshot?.let { overallHighest(it, settings, now) }
        if (highest != null && highest > settings.hiddenThreshold) RunMode.FOREGROUND else RunMode.QUIET
    }
}
