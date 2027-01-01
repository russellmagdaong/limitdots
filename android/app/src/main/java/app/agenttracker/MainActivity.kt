package app.agenttracker

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.agenttracker.settings.RelayCredentials
import app.agenttracker.settings.parsePairingLink
import app.agenttracker.ui.MainScreen
import app.agenttracker.ui.SettingsScreen
import app.agenttracker.ui.theme.AgentTrackerTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val graph = graph
        setContent {
            // Nothing is drawn until settings load, so the screen never flashes in the wrong theme.
            val loaded by graph.settingsRepo.settings.collectAsStateWithLifecycle(initialValue = null)
            val settings = loaded ?: return@setContent
            AgentTrackerTheme(settings.look) {
                val state by graph.limitsRepo.state.collectAsStateWithLifecycle()
                var showSettings by rememberSaveable { mutableStateOf(false) }
                var refreshing by remember { mutableStateOf(false) }
                var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                val scope = rememberCoroutineScope()

                fun refresh() {
                    scope.launch {
                        refreshing = true
                        graph.limitsRepo.refresh()
                        now = System.currentTimeMillis()
                        refreshing = false
                    }
                }

                val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    if (granted) scope.launch { graph.onStateChanged(graph.limitsRepo.state.value) }
                }
                LaunchedEffect(Unit) {
                    if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                LaunchedEffect(Unit) {
                    while (true) {
                        delay(30_000)
                        now = System.currentTimeMillis()
                    }
                }
                LifecycleResumeEffect(Unit) {
                    refresh()
                    onPauseOrDispose { }
                }

                if (showSettings) {
                    SettingsScreen(
                        settings = settings,
                        state = state,
                        now = now,
                        onUpdate = { transform -> scope.launch { graph.settingsRepo.update(transform) } },
                        onSavePairing = { text ->
                            val parsed = parsePairingLink(text)
                            if (parsed != null) {
                                graph.tokenStore.save(RelayCredentials(parsed.token, parsed.key).encode())
                                scope.launch {
                                    graph.settingsRepo.update { it.copy(dataRepo = parsed.repo) }
                                    graph.limitsRepo.refresh()
                                }
                            }
                            parsed != null
                        },
                        onBack = { showSettings = false },
                        onTestReset = if (BuildConfig.DEBUG) {
                            { graph.resetScheduler.scheduleTest(System.currentTimeMillis()) }
                        } else null,
                    )
                } else {
                    MainScreen(
                        state = state,
                        settings = settings,
                        now = now,
                        refreshing = refreshing,
                        onRefresh = ::refresh,
                        onOpenSettings = { showSettings = true },
                    )
                }
            }
        }
    }
}
