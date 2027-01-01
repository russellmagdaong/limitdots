package app.agenttracker.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.agenttracker.R
import app.agenttracker.graph
import app.agenttracker.logic.alarmRequestCode
import app.agenttracker.notify.Channels
import app.agenttracker.notify.mainActivityIntent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Fires at a limit's reset time: posts "<Tool> <limit> limit reset", then refreshes. */
class ResetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val limitId = intent.getStringExtra(EXTRA_LIMIT_ID) ?: return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "A limit reset"
        val id = alarmRequestCode(limitId)
        val notification = NotificationCompat.Builder(context, Channels.RESETS)
            .setSmallIcon(R.drawable.ic_stat_reset)
            .setContentTitle(title)
            .setContentText("Tap to see your limits")
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(mainActivityIntent(context, id))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // Notifications not allowed.
        }
        val graph = context.graph
        graph.resetScheduler.recordFired(limitId, System.currentTimeMillis())
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8_000) { graph.limitsRepo.refresh() }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION = "app.agenttracker.RESET"
        const val EXTRA_LIMIT_ID = "limitId"
        const val EXTRA_TITLE = "title"
    }
}
