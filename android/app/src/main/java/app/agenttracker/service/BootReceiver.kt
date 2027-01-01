package app.agenttracker.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.agenttracker.graph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** After a reboot or app update: restore the notification, run mode and alarms from the cached snapshot. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        val graph = context.graph
        CoroutineScope(Dispatchers.Default).launch {
            try {
                graph.onStateChanged(graph.limitsRepo.state.value)
            } finally {
                pending.finish()
            }
        }
    }
}
