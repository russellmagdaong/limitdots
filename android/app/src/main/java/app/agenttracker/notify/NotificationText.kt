package app.agenttracker.notify

import app.agenttracker.data.LimitKind
import app.agenttracker.data.Snapshot
import app.agenttracker.logic.formatCountdown
import app.agenttracker.logic.isRed
import app.agenttracker.logic.nextReset
import app.agenttracker.logic.shown
import app.agenttracker.logic.toolHighest
import app.agenttracker.logic.visibleTools
import app.agenttracker.settings.Settings
import kotlin.math.roundToInt

/** "Claude 62 · Codex 54 · AGY 86 · next reset 41m" */
fun collapsedText(snapshot: Snapshot, settings: Settings, now: Long): String {
    val parts = visibleTools(snapshot, settings).map { t ->
        "${t.tool.shortName} ${toolHighest(t, now)?.roundToInt() ?: "–"}"
    }.toMutableList()
    nextReset(snapshot, settings, now)?.let { (_, s) -> parts += "next reset ${formatCountdown(s.resetsAt!! - now)}" }
    return parts.joinToString(" · ")
}

/** One row of the expanded notification. [toolLabel] is set only on a tool's first row. */
data class ExpandedRow(val limitId: String, val toolLabel: String, val usedPercent: Double, val red: Boolean, val resetText: String)

fun expandedRows(snapshot: Snapshot, settings: Settings, now: Long): List<ExpandedRow> =
    visibleTools(snapshot, settings).flatMap { t ->
        t.limits.mapIndexed { i, limit ->
            val s = shown(limit, now)
            val window = if (limit.kind == LimitKind.SESSION) "5h" else "wk"
            val reset = when {
                s.notStarted -> "not started"
                s.estimated -> "reset"
                else -> formatCountdown(s.resetsAt!! - now)
            }
            ExpandedRow(limit.id, if (i == 0) t.tool.shortName else "", s.usedPercent, isRed(s.usedPercent, settings), "$window · $reset")
        }
    }
