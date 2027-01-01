package app.agenttracker.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Parses the helper's snapshot JSON (the decrypted contents of the relay file). Lenient by design: unknown keys are ignored and a
 * malformed provider only affects that tool.
 */
fun parseSnapshot(json: String): Snapshot {
    val root = Json.parseToJsonElement(json) as? JsonObject ?: error("snapshot is not an object")
    val providers = root["providers"] as? JsonObject
    val tools = if (providers == null) emptyList() else Tool.entries.mapNotNull { tool ->
        val element = providers[providerKey(tool)]
        if (element == null || element is JsonNull) null else parseTool(tool, element)
    }
    return Snapshot(
        fetchedAt = root.long("fetchedAt"),
        checkedAt = root.long("checkedAt"),
        orca = when (root.string("orca")) {
            "ok" -> OrcaState.OK
            "not-running" -> OrcaState.NOT_RUNNING
            else -> OrcaState.ERROR
        },
        error = root.string("error"),
        tools = tools,
    )
}

private fun providerKey(tool: Tool) = when (tool) {
    Tool.CLAUDE -> "claude"
    Tool.CODEX -> "codex"
    Tool.ANTIGRAVITY -> "antigravity"
}

private fun parseTool(tool: Tool, element: JsonElement): ToolUsage = try {
    val p = element as? JsonObject ?: error("not an object")
    val ok = p.string("status") == "ok"
    val extra = p["extraUsage"] as? JsonObject
    ToolUsage(
        tool = tool,
        ok = ok,
        error = p.string("error"),
        plan = p.string("planType")?.takeUnless { it.isBlank() || it.equals("unknown", ignoreCase = true) }
            ?.replaceFirstChar { it.uppercaseChar() },
        credits = extra?.takeIf { it.string("unit") == "credits" }?.double("balance"),
        limits = when (tool) {
            Tool.ANTIGRAVITY -> bucketLimits(p["buckets"] as? JsonArray)
            else -> windowLimits(tool, p)
        },
        updatedAt = p.long("updatedAt"),
    )
} catch (e: Exception) {
    ToolUsage(tool, ok = false, error = "Couldn't read ${tool.displayName} data", plan = null, credits = null,
        limits = emptyList(), updatedAt = null)
}

private fun windowLimits(tool: Tool, p: JsonObject): List<Limit> {
    val prefix = providerKey(tool)
    return listOfNotNull(
        window(p["session"], "$prefix.session", tool, "Session (5h)", "session", LimitKind.SESSION),
        window(p["weekly"], "$prefix.weekly", tool, "Weekly", "weekly", LimitKind.WEEKLY),
        window(p["fableWeekly"], "$prefix.fableWeekly", tool, "Fable · weekly", "Fable weekly", LimitKind.WEEKLY),
    )
}

private fun window(e: JsonElement?, id: String, tool: Tool, label: String, shortLabel: String, kind: LimitKind): Limit? {
    val w = e as? JsonObject ?: return null
    val used = w.double("usedPercent") ?: return null
    return Limit(id, tool, label, shortLabel, kind, used, w.long("resetsAt")?.takeIf { it > 0 })
}

private fun bucketLimits(buckets: JsonArray?): List<Limit> = buckets.orEmpty().mapNotNull { e ->
    val b = e as? JsonObject ?: return@mapNotNull null
    val group = b.string("group") ?: b.string("name") ?: return@mapNotNull null
    val used = b.double("usedPercent") ?: return@mapNotNull null
    val session = b.long("windowMinutes") == 300L
    val (name, slug) = when (group) {
        "Claude and GPT models" -> "Claude/GPT" to "3p"
        "Gemini Models" -> "Gemini" to "gemini"
        else -> group to group.lowercase().filter { it.isLetterOrDigit() }
    }
    val window = if (session) "5h" else "weekly"
    Limit(
        id = "agy.$slug.$window",
        tool = Tool.ANTIGRAVITY,
        label = "$name · $window",
        shortLabel = "$name $window",
        kind = if (session) LimitKind.SESSION else LimitKind.WEEKLY,
        usedPercent = used,
        resetsAt = b.long("resetsAt")?.takeIf { it > 0 },
    )
}

private fun JsonObject.primitive(key: String) = this[key] as? JsonPrimitive
private fun JsonObject.string(key: String) = primitive(key)?.takeIf { it.isString }?.contentOrNull
private fun JsonObject.long(key: String) = primitive(key)?.let { it.longOrNull ?: it.doubleOrNull?.toLong() }
private fun JsonObject.double(key: String) = primitive(key)?.doubleOrNull
