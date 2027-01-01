package app.agenttracker.logic

import app.agenttracker.data.Snapshot
import app.agenttracker.data.Tool
import app.agenttracker.settings.Settings

data class ResetAlarm(val limitId: String, val tool: Tool, val title: String, val at: Long)

/** A reset within this distance of one that already fired for the same limit is the same reset. */
const val SAME_RESET_WINDOW_MS = 10 * 60_000L

/**
 * Alarms for limits you've used whose reset is still ahead, for tools that are on and have reset
 * notifications on. [lastFired] (limit id → when its alarm fired) stops a reset whose time jitters
 * slightly between fetches from alerting twice.
 */
fun plannedResets(snapshot: Snapshot?, settings: Settings, now: Long, lastFired: Map<String, Long> = emptyMap()): List<ResetAlarm> {
    snapshot ?: return emptyList()
    return visibleTools(snapshot, settings)
        .filter { it.tool in settings.resetNotify }
        .flatMap { t ->
            t.limits.mapNotNull { l ->
                val at = l.resetsAt
                val fired = lastFired[l.id]
                if (at == null || at <= now || l.usedPercent <= 0.0) null
                else if (fired != null && kotlin.math.abs(at - fired) < SAME_RESET_WINDOW_MS) null
                else ResetAlarm(l.id, t.tool, "${t.tool.displayName} ${l.shortLabel} limit reset", at)
            }
        }
}

/** Stable PendingIntent request code per limit id (String.hashCode is specified, so it survives restarts). */
fun alarmRequestCode(limitId: String): Int = ("reset:$limitId").hashCode()
