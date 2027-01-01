package app.agenttracker.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.agenttracker.graph

/** Quiet mode: refresh every 15 minutes; the repository listeners re-post the notification. */
class QuietRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        applicationContext.graph.limitsRepo.refresh()
        return Result.success()
    }
}
