package app.agenttracker.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

fun fixtureText(name: String = "snapshot-ok.json"): String =
    requireNotNull(SnapshotParserTest::class.java.classLoader!!.getResource(name)).readText()

fun fixtureJson(): JsonObject = Json.parseToJsonElement(fixtureText()).jsonObject

/** Returns a copy of this object with [value] set at [path] (intermediate objects must exist). */
fun JsonObject.with(path: List<String>, value: JsonElement): JsonObject {
    val head = path.first()
    val next = if (path.size == 1) value else (this[head] as JsonObject).with(path.drop(1), value)
    return JsonObject(this + (head to next))
}

class SnapshotParserTest {

    private fun Snapshot.tool(t: Tool) = tools.first { it.tool == t }
    private fun ToolUsage.limit(id: String) = limits.first { it.id == id }

    @Test
    fun parsesFixture() {
        val s = parseSnapshot(fixtureText())
        assertEquals(listOf(Tool.CLAUDE, Tool.CODEX, Tool.ANTIGRAVITY), s.tools.map { it.tool })
        assertEquals(OrcaState.OK, s.orca)
        assertEquals(1795977033254L, s.fetchedAt)

        val claude = s.tool(Tool.CLAUDE)
        assertTrue(claude.ok)
        assertEquals("Pro", claude.plan)
        assertEquals(listOf("claude.session", "claude.weekly"), claude.limits.map { it.id })
        val session = claude.limit("claude.session")
        assertEquals(8.0, session.usedPercent, 0.0)
        assertEquals(1795993200000L, session.resetsAt)
        assertEquals("Session (5h)", session.label)
        assertEquals("session", session.shortLabel)
        assertEquals(LimitKind.SESSION, session.kind)
        assertEquals("Weekly", claude.limit("claude.weekly").label)

        val codex = s.tool(Tool.CODEX)
        assertEquals(24.0, codex.credits!!, 0.0)
        assertEquals("Edu", codex.plan)

        val agy = s.tool(Tool.ANTIGRAVITY)
        assertEquals(listOf("agy.gemini.weekly", "agy.3p.weekly", "agy.3p.5h"), agy.limits.map { it.id })
        assertNull(agy.limit("agy.3p.5h").resetsAt)
        assertEquals(LimitKind.SESSION, agy.limit("agy.3p.5h").kind)
        assertEquals("Claude/GPT 5h", agy.limit("agy.3p.5h").shortLabel)
        assertEquals("Gemini · weekly", agy.limit("agy.gemini.weekly").label)
        assertEquals(1796581645000L, agy.limit("agy.gemini.weekly").resetsAt)
    }

    @Test
    fun fableWeeklyShownWhenPresent() {
        val fable = buildJsonObject { put("usedPercent", 30); put("windowMinutes", 10080); put("resetsAt", 1796446800000L) }
        val json = fixtureJson().with(listOf("providers", "claude", "fableWeekly"), fable)
        val claude = parseSnapshot(json.toString()).tool(Tool.CLAUDE)
        val limit = claude.limit("claude.fableWeekly")
        assertEquals("Fable · weekly", limit.label)
        assertEquals("Fable weekly", limit.shortLabel)
        assertEquals(LimitKind.WEEKLY, limit.kind)
        assertEquals(30.0, limit.usedPercent, 0.0)
    }

    @Test
    fun unavailableTool() {
        val codex = buildJsonObject {
            put("provider", "codex"); put("status", "unavailable"); put("error", "Not signed in")
            put("session", JsonNull); put("weekly", JsonNull)
        }
        val s = parseSnapshot(fixtureJson().with(listOf("providers", "codex"), codex).toString())
        val c = s.tool(Tool.CODEX)
        assertFalse(c.ok)
        assertEquals("Not signed in", c.error)
        assertTrue(c.limits.isEmpty())
        assertTrue(s.tool(Tool.CLAUDE).ok)
        assertEquals(2, s.tool(Tool.CLAUDE).limits.size)
    }

    @Test
    fun malformedProviderOnlyBreaksThatTool() {
        val s = parseSnapshot(fixtureJson().with(listOf("providers", "codex"), JsonPrimitive("garbage")).toString())
        val c = s.tool(Tool.CODEX)
        assertFalse(c.ok)
        assertEquals("Couldn't read Codex data", c.error)
        assertTrue(s.tool(Tool.CLAUDE).ok)
    }

    @Test
    fun unknownGroupAndFields() {
        val base = fixtureJson()
        val agy = base["providers"]!!.jsonObject["antigravity"]!!.jsonObject
        val fancy = buildJsonObject {
            put("name", "Fancy Models"); put("group", "Fancy Models"); put("windowName", "Weekly")
            put("usedPercent", 12); put("windowMinutes", 10080); put("resetsAt", 1796581645000L); put("sparkle", true)
        }
        val buckets = JsonArray(agy["buckets"]!!.jsonArray + fancy)
        val json = base
            .with(listOf("providers", "antigravity", "buckets"), buckets)
            .with(listOf("providers", "antigravity", "newThing"), JsonPrimitive("x"))
            .with(listOf("brandNewTopLevel"), JsonPrimitive(1))
        val limit = parseSnapshot(json.toString()).tool(Tool.ANTIGRAVITY).limit("agy.fancymodels.weekly")
        assertEquals("Fancy Models · weekly", limit.label)
        assertEquals(12.0, limit.usedPercent, 0.0)
    }

    @Test
    fun orcaNotRunning() {
        val s = parseSnapshot(fixtureJson().with(listOf("orca"), JsonPrimitive("not-running")).toString())
        assertEquals(OrcaState.NOT_RUNNING, s.orca)
        assertEquals(3, s.tools.size)

        val empty = fixtureJson().with(listOf("orca"), JsonPrimitive("not-running")).with(listOf("providers"), JsonNull)
        assertTrue(parseSnapshot(empty.toString()).tools.isEmpty())
    }
}
