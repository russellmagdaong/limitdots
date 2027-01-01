package app.agenttracker.settings

import app.agenttracker.data.Tool
import app.agenttracker.look.LookSettings

enum class StatusIconMode { RING, NUMBER, HIDDEN }

data class Settings(
    val statusIcon: StatusIconMode = StatusIconMode.RING,
    /** Hidden mode shows the status icon only when some limit is over this percentage. */
    val hiddenThreshold: Int = 75,
    /** Percentages at or above this are drawn red. */
    val redAt: Int = 80,
    val enabledTools: Set<Tool> = Tool.entries.toSet(),
    val resetNotify: Set<Tool> = Tool.entries.toSet(),
    val dataRepo: String? = null,
    val look: LookSettings = LookSettings(),
)
