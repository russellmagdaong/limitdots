package app.agenttracker.alarms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.agenttracker.logic.ResetAlarm
import app.agenttracker.logic.alarmRequestCode

/**
 * Keeps one exact alarm per planned reset. Re-setting an unchanged alarm replaces it (same request
 * code), so refreshes never duplicate; ids that are no longer planned are cancelled.
 */
class ResetScheduler(context: Context) {
    private val context = context.applicationContext
    private val alarms = this.context.getSystemService(AlarmManager::class.java)
    private val prefs = this.context.getSharedPreferences("reset_alarms", Context.MODE_PRIVATE)

    @Synchronized
    fun reschedule(planned: List<ResetAlarm>) {
        val plannedIds = planned.map { it.limitId }.toSet()
        for (id in scheduledIds() - plannedIds) cancel(id)
        for (a in planned) set(a)
        prefs.edit().putStringSet(KEY_IDS, plannedIds).apply()
    }

    /** Debug builds only: a reset notification for Claude's session in one minute. */
    @Synchronized
    fun scheduleTest(now: Long) {
        val a = ResetAlarm("claude.session", app.agenttracker.data.Tool.CLAUDE, "Claude session limit reset", now + 60_000)
        set(a)
        prefs.edit().putStringSet(KEY_IDS, scheduledIds() + a.limitId).apply()
    }

    /** Called by ResetReceiver when a reset alarm fires. */
    fun recordFired(limitId: String, at: Long) {
        prefs.edit().putLong(FIRED_PREFIX + limitId, at).apply()
    }

    /** limit id → when its reset alarm last fired. */
    fun lastFired(): Map<String, Long> = prefs.all.mapNotNull { (k, v) ->
        if (k.startsWith(FIRED_PREFIX) && v is Long) k.removePrefix(FIRED_PREFIX) to v else null
    }.toMap()

    private fun scheduledIds(): Set<String> = prefs.getStringSet(KEY_IDS, emptySet()).orEmpty().toSet()

    private fun set(a: ResetAlarm) {
        val pi = pendingIntent(a.limitId, a.title, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        try {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.at, pi)
        } catch (e: SecurityException) {
            // Exact alarms not permitted (shouldn't happen with USE_EXACT_ALARM); fall back to inexact.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.at, pi)
        }
    }

    private fun cancel(limitId: String) {
        pendingIntent(limitId, null, PendingIntent.FLAG_NO_CREATE)?.let {
            alarms.cancel(it)
            it.cancel()
        }
    }

    private fun pendingIntent(limitId: String, title: String?, flag: Int): PendingIntent? {
        val intent = Intent(context, ResetReceiver::class.java)
            .setAction(ResetReceiver.ACTION)
            .setData(android.net.Uri.parse("agenttracker://reset/$limitId"))
            .putExtra(ResetReceiver.EXTRA_LIMIT_ID, limitId)
            .apply { if (title != null) putExtra(ResetReceiver.EXTRA_TITLE, title) }
        return PendingIntent.getBroadcast(context, alarmRequestCode(limitId), intent, flag or PendingIntent.FLAG_IMMUTABLE)
    }

    private companion object {
        const val KEY_IDS = "scheduled_ids"
        const val FIRED_PREFIX = "fired:"
    }
}
