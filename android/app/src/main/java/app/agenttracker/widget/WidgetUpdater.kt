package app.agenttracker.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object WidgetUpdater {
    private val widgets = listOf(RingWidget(), StackWidget(), MatrixWidget(), PillWidget())

    /** Re-renders every placed widget from the cached state. No network. */
    suspend fun updateAll(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        val now = System.currentTimeMillis()
        for (w in widgets) {
            for (id in manager.getGlanceIds(w.javaClass)) {
                updateAppWidgetState(context, id) { it[WidgetKeys.TICK] = now }
                w.update(context, id)
            }
        }
    }
}

/** Every ~5 minutes (inexact, never wakes the phone) re-render widgets so countdowns keep moving in quiet mode. */
class WidgetTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                WidgetUpdater.updateAll(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val INTERVAL = 5 * 60_000L

        fun schedule(context: Context) {
            val pi = PendingIntent.getBroadcast(
                context, 0, Intent(context, WidgetTickReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            context.getSystemService(AlarmManager::class.java).setInexactRepeating(
                AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + INTERVAL, INTERVAL, pi,
            )
        }
    }
}
