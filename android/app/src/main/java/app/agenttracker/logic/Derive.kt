package app.agenttracker.logic

import app.agenttracker.data.Limit
import app.agenttracker.data.Snapshot
import app.agenttracker.data.Tool
import app.agenttracker.data.ToolUsage
import app.agenttracker.settings.Settings

/** A limit as it should be displayed at [now]. */
data class ShownLimit(
    val limit: Limit,
    val usedPercent: Double,
    val resetsAt: Long?,
    /** The reset time passed without fresh data, so 0% is a guess. */
    val estimated: Boolean,
    /** The window hasn't started (Orca reported no reset time). */
    val notStarted: Boolean,
)

fun shown(limit: Limit, now: Long): ShownLimit {
    val at = limit.resetsAt
    return when {
        at == null -> ShownLimit(limit, limit.usedPercent, null, estimated = false, notStarted = true)
        at <= now -> ShownLimit(limit, 0.0, null, estimated = true, notStarted = false)
        else -> ShownLimit(limit, limit.usedPercent, at, estimated = false, notStarted = false)
    }
}

fun visibleTools(s: Snapshot, settings: Settings): List<ToolUsage> =
    s.tools.filter { it.tool in settings.enabledTools }.sortedBy { it.tool.ordinal }

fun toolHighest(t: ToolUsage, now: Long): Double? = t.limits.maxOfOrNull { shown(it, now).usedPercent }

fun overallHighest(s: Snapshot, settings: Settings, now: Long): Double? =
    visibleTools(s, settings).mapNotNull { toolHighest(it, now) }.maxOrNull()

fun nextReset(s: Snapshot, settings: Settings, now: Long): Pair<ToolUsage, ShownLimit>? =
    visibleTools(s, settings)
        .flatMap { t -> t.limits.map { t to shown(it, now) } }
        .filter { it.second.resetsAt != null }
        .minByOrNull { it.second.resetsAt!! }

fun isRed(pct: Double, settings: Settings): Boolean = pct >= settings.redAt

fun Snapshot.usage(tool: Tool): ToolUsage? = tools.firstOrNull { it.tool == tool }
