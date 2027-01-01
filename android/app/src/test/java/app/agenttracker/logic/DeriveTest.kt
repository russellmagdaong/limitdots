package app.agenttracker.logic

import app.agenttracker.data.Limit
import app.agenttracker.data.LimitKind
import app.agenttracker.data.OrcaState
import app.agenttracker.data.Snapshot
import app.agenttracker.data.Tool
import app.agenttracker.data.ToolUsage
import app.agenttracker.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

const val NOW = 1_795_977_033_254L
const val HOUR = 3_600_000L

fun limit(tool: Tool, id: String, pct: Double, resetsAt: Long?, kind: LimitKind = LimitKind.SESSION) =
    Limit(id, tool, id, id, kind, pct, resetsAt)

fun usage(tool: Tool, vararg limits: Limit) =
    ToolUsage(tool, ok = true, error = null, plan = null, credits = null, limits = limits.toList(), updatedAt = NOW)

fun snapshot(vararg tools: ToolUsage) = Snapshot(NOW, NOW, OrcaState.OK, null, tools.toList())

class DeriveTest {

    @Test
    fun estimatedResetAfterPassing() {
        val passed = shown(limit(Tool.CLAUDE, "claude.session", 62.0, NOW - 1), NOW)
        assertEquals(0.0, passed.usedPercent, 0.0)
        assertTrue(passed.estimated)
        assertNull(passed.resetsAt)
        assertFalse(passed.notStarted)

        val notStarted = shown(limit(Tool.CLAUDE, "claude.session", 62.0, null), NOW)
        assertTrue(notStarted.notStarted)
        assertEquals(62.0, notStarted.usedPercent, 0.0)
        assertFalse(notStarted.estimated)

        val future = shown(limit(Tool.CLAUDE, "claude.session", 62.0, NOW + HOUR), NOW)
        assertEquals(62.0, future.usedPercent, 0.0)
        assertEquals(NOW + HOUR, future.resetsAt)
        assertFalse(future.estimated || future.notStarted)
    }

    @Test
    fun disabledToolExcluded() {
        val s = snapshot(
            usage(Tool.CLAUDE, limit(Tool.CLAUDE, "claude.session", 40.0, NOW + HOUR)),
            usage(Tool.CODEX, limit(Tool.CODEX, "codex.session", 90.0, NOW + HOUR)),
        )
        val settings = Settings(enabledTools = setOf(Tool.CLAUDE, Tool.ANTIGRAVITY))
        assertEquals(40.0, overallHighest(s, settings, NOW)!!, 0.0)
        assertEquals(listOf(Tool.CLAUDE), visibleTools(s, settings).map { it.tool })
        assertEquals(90.0, overallHighest(s, Settings(), NOW)!!, 0.0)
    }

    @Test
    fun visibleToolsInToolOrder() {
        val s = snapshot(usage(Tool.ANTIGRAVITY), usage(Tool.CLAUDE))
        assertEquals(listOf(Tool.CLAUDE, Tool.ANTIGRAVITY), visibleTools(s, Settings()).map { it.tool })
    }

    @Test
    fun toolHighestUsesShownValues() {
        val t = usage(Tool.CLAUDE,
            limit(Tool.CLAUDE, "a", 95.0, NOW - 1),
            limit(Tool.CLAUDE, "b", 30.0, NOW + HOUR, LimitKind.WEEKLY))
        assertEquals(30.0, toolHighest(t, NOW)!!, 0.0)
        assertNull(toolHighest(usage(Tool.CLAUDE), NOW))
        assertNull(overallHighest(snapshot(), Settings(), NOW))
    }

    @Test
    fun nextResetSoonest() {
        val s = snapshot(
            usage(Tool.CLAUDE,
                limit(Tool.CLAUDE, "claude.session", 10.0, NOW + 3 * HOUR),
                limit(Tool.CLAUDE, "claude.past", 10.0, NOW - HOUR),
                limit(Tool.CLAUDE, "claude.none", 10.0, null)),
            usage(Tool.CODEX, limit(Tool.CODEX, "codex.session", 10.0, NOW + HOUR)),
            usage(Tool.ANTIGRAVITY, limit(Tool.ANTIGRAVITY, "agy.3p.5h", 10.0, NOW + 2 * HOUR)),
        )
        val (tool, l) = nextReset(s, Settings(), NOW)!!
        assertEquals(Tool.CODEX, tool.tool)
        assertEquals("codex.session", l.limit.id)

        val withoutCodex = nextReset(s, Settings(enabledTools = setOf(Tool.CLAUDE, Tool.ANTIGRAVITY)), NOW)!!
        assertEquals("agy.3p.5h", withoutCodex.second.limit.id)

        assertNull(nextReset(snapshot(usage(Tool.CLAUDE, limit(Tool.CLAUDE, "x", 1.0, null))), Settings(), NOW))
    }

    @Test
    fun redBoundary() {
        assertFalse(isRed(79.9, Settings()))
        assertTrue(isRed(80.0, Settings()))
        assertTrue(isRed(50.0, Settings(redAt = 50)))
    }
}
