package app.agenttracker.settings

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.agenttracker.data.Tool
import app.agenttracker.look.LookFont
import app.agenttracker.look.LookMode
import app.agenttracker.look.LookSettings
import app.agenttracker.look.Meter
import app.agenttracker.look.ThemeId
import app.agenttracker.look.themeForBrand
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsStore
    private val newInstallTheme = themeForBrand(Build.MANUFACTURER, Build.BRAND)

    val settings: Flow<Settings> = store.data.map { settingsFrom(it, newInstallTheme) }

    suspend fun current(): Settings = settings.first()

    suspend fun update(transform: (Settings) -> Settings) {
        store.edit { p -> writeSettings(p, transform(settingsFrom(p, newInstallTheme))) }
    }
}

private object Keys {
    val statusIcon = stringPreferencesKey("status_icon")
    val hiddenThreshold = intPreferencesKey("hidden_threshold")
    val redAt = intPreferencesKey("red_at")
    val enabledTools = stringSetPreferencesKey("enabled_tools")
    val resetNotify = stringSetPreferencesKey("reset_notify")
    val dataRepo = stringPreferencesKey("data_repo")
    val theme = stringPreferencesKey("look_theme")
    val mode = stringPreferencesKey("look_mode")
    val accent = intPreferencesKey("look_accent")
    val background = intPreferencesKey("look_background")
    val seeThrough = intPreferencesKey("look_see_through")
    val corners = intPreferencesKey("look_corners")
    val meter = stringPreferencesKey("look_meter")
    val font = stringPreferencesKey("look_font")
}

private inline fun <reified E : Enum<E>> enumOf(name: String?): E? = enumValues<E>().firstOrNull { it.name == name }

/**
 * Missing keys fall back to defaults. With nothing saved at all this is a new install, which starts on
 * [newInstallTheme]; an install from before themes has other keys saved and keeps the look it had.
 */
internal fun settingsFrom(p: Preferences, newInstallTheme: ThemeId): Settings {
    val d = if (p.asMap().isEmpty()) Settings(look = LookSettings(newInstallTheme, LookMode.PHONE)) else Settings()
    return Settings(
        statusIcon = enumOf<StatusIconMode>(p[Keys.statusIcon]) ?: d.statusIcon,
        hiddenThreshold = p[Keys.hiddenThreshold] ?: d.hiddenThreshold,
        redAt = p[Keys.redAt] ?: d.redAt,
        enabledTools = p[Keys.enabledTools]?.toTools() ?: d.enabledTools,
        resetNotify = p[Keys.resetNotify]?.toTools() ?: d.resetNotify,
        dataRepo = p[Keys.dataRepo],
        look = LookSettings(
            theme = enumOf<ThemeId>(p[Keys.theme]) ?: d.look.theme,
            mode = enumOf<LookMode>(p[Keys.mode]) ?: d.look.mode,
            accent = p[Keys.accent],
            background = p[Keys.background],
            seeThrough = p[Keys.seeThrough],
            corners = p[Keys.corners],
            meter = enumOf<Meter>(p[Keys.meter]),
            font = enumOf<LookFont>(p[Keys.font]),
        ),
    )
}

internal fun writeSettings(p: MutablePreferences, s: Settings) {
    fun <T> put(key: Preferences.Key<T>, value: T?) { if (value == null) p.remove(key) else p[key] = value }
    p[Keys.statusIcon] = s.statusIcon.name
    p[Keys.hiddenThreshold] = s.hiddenThreshold
    p[Keys.redAt] = s.redAt
    p[Keys.enabledTools] = s.enabledTools.map { it.name }.toSet()
    p[Keys.resetNotify] = s.resetNotify.map { it.name }.toSet()
    put(Keys.dataRepo, s.dataRepo)
    p[Keys.theme] = s.look.theme.name
    p[Keys.mode] = s.look.mode.name
    put(Keys.accent, s.look.accent)
    put(Keys.background, s.look.background)
    put(Keys.seeThrough, s.look.seeThrough)
    put(Keys.corners, s.look.corners)
    put(Keys.meter, s.look.meter?.name)
    put(Keys.font, s.look.font?.name)
}

private fun Set<String>.toTools(): Set<Tool> = mapNotNull { n -> Tool.entries.firstOrNull { it.name == n } }.toSet()
