package app.agenttracker

import android.app.WallpaperManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import app.agenttracker.alarms.ResetScheduler
import app.agenttracker.data.LimitsRepository
import app.agenttracker.data.UiState
import app.agenttracker.logic.plannedResets
import app.agenttracker.net.RelayClient
import app.agenttracker.data.RelaySource
import app.agenttracker.settings.RelayCredentials
import app.agenttracker.service.RunModeController
import app.agenttracker.settings.SettingsRepository
import app.agenttracker.settings.TokenStore
import app.agenttracker.widget.WidgetTickReceiver
import app.agenttracker.widget.WidgetUpdater
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

/** Hand-wired singletons, created once by [AgentTrackerApp]. */
class AppGraph(context: Context) {
    private val app = context.applicationContext
    val settingsRepo = SettingsRepository(app)
    val tokenStore = TokenStore(app)
    val limitsRepo = LimitsRepository(
        client = RelayClient(OkHttpClient()),
        source = {
            val repo = settingsRepo.current().dataRepo
            val credentials = RelayCredentials.decode(tokenStore.load())
            if (repo.isNullOrBlank() || credentials == null) null else RelaySource(repo, credentials.token, credentials.key)
        },
        cacheFile = File(app.filesDir, "last_snapshot.json"),
    )
    val runMode = RunModeController(app, settings = { settingsRepo.current() })
    val resetScheduler = ResetScheduler(app)

    /** Everything that redraws or reschedules from the latest state: notification, alarms, widgets. */
    private val sinks: List<suspend (UiState) -> Unit> = listOf(
        { runMode.apply(it) },
        { resetScheduler.reschedule(plannedResets(it.snapshot, settingsRepo.current(), System.currentTimeMillis(), resetScheduler.lastFired())) },
        { WidgetUpdater.updateAll(app) },
    )

    suspend fun onStateChanged(state: UiState) {
        for (sink in sinks) {
            try {
                sink(state)
            } catch (e: Exception) {
                Log.w("AppGraph", "state sink failed", e)
            }
        }
    }

    suspend fun redrawWidgets() = WidgetUpdater.updateAll(app)

    /** Called once from Application.onCreate. */
    fun start(scope: CoroutineScope) {
        limitsRepo.addListener { onStateChanged(it) }
        WidgetTickReceiver.schedule(app)
        // Widgets are pictures, so they need redrawing when the colors they came from change.
        // If the app isn't running at the time, the next tick does it.
        WallpaperManager.getInstance(app).addOnColorsChangedListener({ _, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) scope.launch { redrawWidgets() }
        }, Handler(Looper.getMainLooper()))
        // Settings changes (and the first read at startup) re-apply everything from the cached state.
        scope.launch {
            settingsRepo.settings.distinctUntilChanged().collect { onStateChanged(limitsRepo.state.value) }
        }
    }
}

val Context.graph: AppGraph get() = (applicationContext as AgentTrackerApp).graph
