package app.agenttracker.notify

import app.agenttracker.data.Tool
import app.agenttracker.data.fixtureText
import app.agenttracker.data.parseSnapshot
import app.agenttracker.logic.NOW
import app.agenttracker.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageNotificationTextTest {
    private val snapshot = parseSnapshot(fixtureText())

    @Test
    fun collapsedLine() {
        // Soonest reset: Claude session at 1795993200000, 4h 29m after NOW.
        assertEquals("Claude 8 · Codex 0 · AGY 0 · next reset 4h 29m", collapsedText(snapshot, Settings(), NOW))
    }

    @Test
    fun disabledToolLeftOut() {
        val settings = Settings(enabledTools = setOf(Tool.CLAUDE, Tool.ANTIGRAVITY))
        assertEquals("Claude 8 · AGY 0 · next reset 4h 29m", collapsedText(snapshot, settings, NOW))
    }

    @Test
    fun noUpcomingResetOmitsTail() {
        val later = 1_796_600_000_000L // after every reset in the fixture
        assertEquals("Claude 0 · Codex 0 · AGY 0", collapsedText(snapshot, Settings(), later))
    }

    @Test
    fun expandedRowLabels() {
        val rows = expandedRows(snapshot, Settings(), NOW)
        assertEquals(listOf("Claude", "", "Codex", "", "AGY", "", ""), rows.map { it.toolLabel })
        assertEquals("5h · 4h 29m", rows[0].resetText)
        assertEquals("wk · not started", rows.first { it.limitId == "agy.3p.weekly" }.resetText)
    }
}
