package app.agenttracker

import android.app.Application
import android.content.res.Configuration
import app.agenttracker.notify.Channels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AgentTrackerApp : Application() {
    lateinit var graph: AppGraph
        private set
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        Channels.create(this)
        graph = AppGraph(this)
        graph.start(appScope)
        night = nightBits(resources.configuration)
    }

    private var night = 0
    private fun nightBits(c: Configuration) = c.uiMode and Configuration.UI_MODE_NIGHT_MASK

    /** Dark mode switched: redraw widgets that follow it. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val next = nightBits(newConfig)
        if (next == night) return
        night = next
        appScope.launch { graph.redrawWidgets() }
    }
}
