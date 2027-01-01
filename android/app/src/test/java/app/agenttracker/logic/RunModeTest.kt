package app.agenttracker.logic

import app.agenttracker.data.Tool
import app.agenttracker.settings.Settings
import app.agenttracker.settings.StatusIconMode
import org.junit.Assert.assertEquals
import org.junit.Test

class RunModeTest {
    private val hidden = Settings(statusIcon = StatusIconMode.HIDDEN)
    private fun at(pct: Double) = snapshot(usage(Tool.CLAUDE, limit(Tool.CLAUDE, "claude.session", pct, NOW + HOUR)))

    @Test fun ringIsForeground() = assertEquals(RunMode.FOREGROUND, chooseRunMode(Settings(), null, NOW))
    @Test fun numberIsForeground() = assertEquals(RunMode.FOREGROUND, chooseRunMode(Settings(statusIcon = StatusIconMode.NUMBER), at(1.0), NOW))
    @Test fun hiddenAtThresholdIsQuiet() = assertEquals(RunMode.QUIET, chooseRunMode(hidden, at(75.0), NOW))
    @Test fun hiddenOverThresholdIsForeground() = assertEquals(RunMode.FOREGROUND, chooseRunMode(hidden, at(75.1), NOW))
    @Test fun hiddenWithoutDataIsQuiet() = assertEquals(RunMode.QUIET, chooseRunMode(hidden, null, NOW))

    @Test
    fun hiddenIgnoresDisabledTool() {
        val s = snapshot(
            usage(Tool.CLAUDE, limit(Tool.CLAUDE, "claude.session", 10.0, NOW + HOUR)),
            usage(Tool.CODEX, limit(Tool.CODEX, "codex.session", 99.0, NOW + HOUR)),
            usage(Tool.ANTIGRAVITY, limit(Tool.ANTIGRAVITY, "agy.3p.5h", 10.0, NOW + HOUR)),
        )
        assertEquals(RunMode.QUIET, chooseRunMode(hidden.copy(enabledTools = setOf(Tool.CLAUDE, Tool.ANTIGRAVITY)), s, NOW))
    }
}
