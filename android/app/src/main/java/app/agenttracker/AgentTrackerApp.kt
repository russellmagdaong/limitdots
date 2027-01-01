package app.agenttracker

import android.app.Application
import app.agenttracker.notify.Channels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AgentTrackerApp : Application() {
    lateinit var graph: AppGraph
        private set
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        Channels.create(this)
        graph = AppGraph(this)
        graph.start(appScope)
    }
}
