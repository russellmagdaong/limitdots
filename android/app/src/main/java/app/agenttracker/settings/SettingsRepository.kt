package app.agenttracker.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.agenttracker.data.Tool
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsStore

    private object Keys {
        val statusIcon = stringPreferencesKey("status_icon")
        val hiddenThreshold = intPreferencesKey("hidden_threshold")
        val redAt = intPreferencesKey("red_at")
        val enabledTools = stringSetPreferencesKey("enabled_tools")
        val resetNotify = stringSetPreferencesKey("reset_notify")
        val dataRepo = stringPreferencesKey("data_repo")
    }

    val settings: Flow<Settings> = store.data.map { currentFrom(it) }

    suspend fun current(): Settings = settings.first()

    suspend fun update(transform: (Settings) -> Settings) {
        store.edit { p ->
            val s = transform(currentFrom(p))
            p[Keys.statusIcon] = s.statusIcon.name
            p[Keys.hiddenThreshold] = s.hiddenThreshold
            p[Keys.redAt] = s.redAt
            p[Keys.enabledTools] = s.enabledTools.map { it.name }.toSet()
            p[Keys.resetNotify] = s.resetNotify.map { it.name }.toSet()
            if (s.dataRepo == null) p.remove(Keys.dataRepo) else p[Keys.dataRepo] = s.dataRepo
        }
    }

    private fun currentFrom(p: Preferences): Settings {
        val d = Settings()
        return Settings(
            statusIcon = p[Keys.statusIcon]?.let { runCatching { StatusIconMode.valueOf(it) }.getOrNull() } ?: d.statusIcon,
            hiddenThreshold = p[Keys.hiddenThreshold] ?: d.hiddenThreshold,
            redAt = p[Keys.redAt] ?: d.redAt,
            enabledTools = p[Keys.enabledTools]?.toTools() ?: d.enabledTools,
            resetNotify = p[Keys.resetNotify]?.toTools() ?: d.resetNotify,
            dataRepo = p[Keys.dataRepo],
        )
    }

    private fun Set<String>.toTools(): Set<Tool> = mapNotNull { n -> Tool.entries.firstOrNull { it.name == n } }.toSet()
}
