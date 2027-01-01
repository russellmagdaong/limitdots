package app.agenttracker.widget

import app.agenttracker.data.LimitKind
import app.agenttracker.data.Tool
import app.agenttracker.logic.HOUR
import app.agenttracker.logic.NOW
import app.agenttracker.logic.limit
import app.agenttracker.logic.snapshot
import app.agenttracker.logic.usage
import app.agenttracker.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetConfigTest {
    private val codex = usage(Tool.CODEX,
        limit(Tool.CODEX, "codex.session", 20.0, NOW + HOUR),
        limit(Tool.CODEX, "codex.weekly", 55.0, NOW + 50 * HOUR, LimitKind.WEEKLY))

    @Test fun ringDefaultsToHighest() = assertEquals("codex.weekly", pickRingLimit(codex, null, NOW)!!.limit.id)
    @Test fun ringUsesChosenLimit() = assertEquals("codex.session", pickRingLimit(codex, "codex.session", NOW)!!.limit.id)
    @Test fun ringFallsBackWhenLimitMissing() = assertEquals("codex.weekly", pickRingLimit(codex, "codex.gone", NOW)!!.limit.id)
    @Test fun ringEmptyTool() = assertNull(pickRingLimit(usage(Tool.CODEX), null, NOW))

    @Test
    fun matrixColumnsPerTool() {
        val s = snapshot(
            usage(Tool.CLAUDE,
                limit(Tool.CLAUDE, "claude.session", 62.0, NOW + HOUR),
                limit(Tool.CLAUDE, "claude.weekly", 41.0, NOW + 90 * HOUR, LimitKind.WEEKLY)),
            codex,
            usage(Tool.ANTIGRAVITY,
                limit(Tool.ANTIGRAVITY, "agy.gemini.weekly", 9.0, NOW + 90 * HOUR, LimitKind.WEEKLY),
                limit(Tool.ANTIGRAVITY, "agy.3p.weekly", 33.0, NOW + 90 * HOUR, LimitKind.WEEKLY),
                limit(Tool.ANTIGRAVITY, "agy.3p.5h", 86.0, NOW + HOUR)),
        )
        val cols = matrixColumns(s, Settings(enabledTools = setOf(Tool.CLAUDE, Tool.ANTIGRAVITY)), NOW)
        assertEquals(listOf(Tool.CLAUDE, Tool.ANTIGRAVITY), cols.map { it.first })
        assertEquals(listOf(62.0, 41.0), cols[0].second)
        assertEquals(listOf(86.0, 33.0), cols[1].second)
    }

    @Test
    fun matrixMissingLimitIsNull() {
        val s = snapshot(usage(Tool.CLAUDE, limit(Tool.CLAUDE, "claude.session", 10.0, NOW + HOUR)))
        assertEquals(listOf(10.0, null), matrixColumns(s, Settings(), NOW).single().second)
    }
}
