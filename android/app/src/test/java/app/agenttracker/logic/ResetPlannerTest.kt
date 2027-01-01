package app.agenttracker.logic

import app.agenttracker.data.Limit
import app.agenttracker.data.LimitKind
import app.agenttracker.data.Tool
import app.agenttracker.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResetPlannerTest {
    private fun claudeSession(pct: Double, at: Long?) =
        Limit("claude.session", Tool.CLAUDE, "Session (5h)", "session", LimitKind.SESSION, pct, at)
    private fun codexWeekly(pct: Double, at: Long?) =
        Limit("codex.weekly", Tool.CODEX, "Weekly", "weekly", LimitKind.WEEKLY, pct, at)
    private val agy3p5h = Limit("agy.3p.5h", Tool.ANTIGRAVITY, "Claude/GPT · 5h", "Claude/GPT 5h", LimitKind.SESSION, 40.0, NOW + HOUR)

    @Test
    fun usedSessionGetsAlarm() {
        val alarms = plannedResets(snapshot(usage(Tool.CLAUDE, claudeSession(62.0, NOW + HOUR))), Settings(), NOW)
        assertEquals(listOf(ResetAlarm("claude.session", Tool.CLAUDE, "Claude session limit reset", NOW + HOUR)), alarms)
    }

    @Test
    fun unusedLimitGetsNone() =
        assertTrue(plannedResets(snapshot(usage(Tool.CLAUDE, claudeSession(0.0, NOW + HOUR))), Settings(), NOW).isEmpty())

    @Test
    fun notStartedGetsNone() =
        assertTrue(plannedResets(snapshot(usage(Tool.CLAUDE, claudeSession(62.0, null))), Settings(), NOW).isEmpty())

    @Test
    fun pastResetGetsNone() =
        assertTrue(plannedResets(snapshot(usage(Tool.CLAUDE, claudeSession(62.0, NOW - 1))), Settings(), NOW).isEmpty())

    @Test
    fun resetNotifyOffForCodex() {
        val s = snapshot(usage(Tool.CLAUDE, claudeSession(62.0, NOW + HOUR)), usage(Tool.CODEX, codexWeekly(30.0, NOW + 2 * HOUR)))
        val alarms = plannedResets(s, Settings(resetNotify = setOf(Tool.CLAUDE, Tool.ANTIGRAVITY)), NOW)
        assertEquals(listOf("claude.session"), alarms.map { it.limitId })
    }

    @Test
    fun disabledCodexGetsNone() {
        val s = snapshot(usage(Tool.CODEX, codexWeekly(30.0, NOW + 2 * HOUR)))
        assertTrue(plannedResets(s, Settings(enabledTools = setOf(Tool.CLAUDE, Tool.ANTIGRAVITY)), NOW).isEmpty())
    }

    @Test
    fun weeklyKindIncluded() {
        val alarms = plannedResets(snapshot(usage(Tool.CODEX, codexWeekly(30.0, NOW + 2 * HOUR))), Settings(), NOW)
        assertEquals("Codex weekly limit reset", alarms.single().title)
    }

    @Test
    fun antigravityTitle() {
        val alarms = plannedResets(snapshot(usage(Tool.ANTIGRAVITY, agy3p5h)), Settings(), NOW)
        assertEquals("Antigravity Claude/GPT 5h limit reset", alarms.single().title)
    }

    @Test
    fun noSnapshotNoAlarms() = assertTrue(plannedResets(null, Settings(), NOW).isEmpty())

    @Test
    fun stableAcrossCalls() {
        val s = snapshot(usage(Tool.CLAUDE, claudeSession(62.0, NOW + HOUR)), usage(Tool.ANTIGRAVITY, agy3p5h))
        assertEquals(plannedResets(s, Settings(), NOW), plannedResets(s, Settings(), NOW))
    }

    @Test
    fun alreadyFiredResetNotPlannedAgainWhenTimeJitters() {
        // The alarm fired at NOW; the refresh right after reports the same reset a few hundred ms later.
        val s = snapshot(usage(Tool.CLAUDE, claudeSession(62.0, NOW + 437)))
        assertTrue(plannedResets(s, Settings(), NOW, lastFired = mapOf("claude.session" to NOW)).isEmpty())
    }

    @Test
    fun nextWindowStillPlannedAfterFiring() {
        val s = snapshot(usage(Tool.CLAUDE, claudeSession(10.0, NOW + 5 * HOUR)))
        assertEquals(1, plannedResets(s, Settings(), NOW, lastFired = mapOf("claude.session" to NOW)).size)
    }

    @Test
    fun requestCodesStableAndDistinct() {
        assertEquals(alarmRequestCode("claude.session"), alarmRequestCode("claude.session"))
        assertTrue(alarmRequestCode("claude.session") != alarmRequestCode("claude.weekly"))
    }
}
