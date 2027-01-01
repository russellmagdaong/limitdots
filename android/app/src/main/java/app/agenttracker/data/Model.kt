package app.agenttracker.data

enum class Tool(val displayName: String, val shortName: String) {
    CLAUDE("Claude", "Claude"),
    CODEX("Codex", "Codex"),
    ANTIGRAVITY("Antigravity", "AGY"),
}

enum class LimitKind { SESSION, WEEKLY }

/** One usage window. [resetsAt] is epoch ms; null means the window hasn't started. */
data class Limit(
    val id: String,
    val tool: Tool,
    val label: String,
    val shortLabel: String,
    val kind: LimitKind,
    val usedPercent: Double,
    val resetsAt: Long?,
)

data class ToolUsage(
    val tool: Tool,
    val ok: Boolean,
    val error: String?,
    val plan: String?,
    val credits: Double?,
    val limits: List<Limit>,
    val updatedAt: Long?,
)

enum class OrcaState { OK, NOT_RUNNING, ERROR }

data class Snapshot(
    val fetchedAt: Long?,
    val checkedAt: Long?,
    val orca: OrcaState,
    val error: String?,
    val tools: List<ToolUsage>,
)
