package app.agenttracker.widget

import app.agenttracker.data.Limit
import app.agenttracker.data.LimitKind
import app.agenttracker.data.Snapshot
import app.agenttracker.data.Tool
import app.agenttracker.data.ToolUsage
import app.agenttracker.logic.ShownLimit
import app.agenttracker.logic.shown
import app.agenttracker.logic.visibleTools
import app.agenttracker.settings.Settings

sealed interface WidgetConfig {
    /** A: one tool; [limitId] null = whichever limit is closest to full. */
    data class Ring(val tool: Tool, val limitId: String?) : WidgetConfig
    /** B: the chosen tools stacked. */
    data class Stack(val tools: Set<Tool>) : WidgetConfig
    /** C: no options. */
    data object Matrix : WidgetConfig
    /** D: [tool] null = whichever tool resets next. */
    data class Pill(val tool: Tool?) : WidgetConfig
}

fun pickRingLimit(t: ToolUsage, limitId: String?, now: Long): ShownLimit? {
    val all = t.limits.map { shown(it, now) }
    return all.firstOrNull { it.limit.id == limitId } ?: all.maxByOrNull { it.usedPercent }
}

/** Per enabled tool: [session, weekly] shown percentages. Antigravity uses its Claude/GPT pair. */
fun matrixColumns(s: Snapshot, settings: Settings, now: Long): List<Pair<Tool, List<Double?>>> =
    visibleTools(s, settings).map { t ->
        val (sessionId, weeklyId) = when (t.tool) {
            Tool.CLAUDE -> "claude.session" to "claude.weekly"
            Tool.CODEX -> "codex.session" to "codex.weekly"
            Tool.ANTIGRAVITY -> "agy.3p.5h" to "agy.3p.weekly"
        }
        fun pct(id: String) = t.limits.firstOrNull { it.id == id }?.let { shown(it, now).usedPercent }
        t.tool to listOf(pct(sessionId), pct(weeklyId))
    }

/** Short window name for tight spaces: "5h", "wk", "Fable wk", "Gemini wk". */
fun compactLabel(limit: Limit): String {
    val window = if (limit.kind == LimitKind.SESSION) "5h" else "wk"
    return when {
        limit.id == "claude.fableWeekly" -> "Fable $window"
        limit.tool == Tool.ANTIGRAVITY && !limit.id.startsWith("agy.3p.") -> "${limit.shortLabel.substringBeforeLast(' ')} $window"
        else -> window
    }
}
