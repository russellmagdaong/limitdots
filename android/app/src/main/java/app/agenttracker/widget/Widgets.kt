package app.agenttracker.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.glance.layout.fillMaxSize
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import app.agenttracker.MainActivity
import app.agenttracker.data.Snapshot
import app.agenttracker.data.Tool
import app.agenttracker.graph
import app.agenttracker.look.Look
import app.agenttracker.look.readSystemLook
import app.agenttracker.look.resolveLook
import app.agenttracker.settings.Settings

object WidgetKeys {
    /** Bumped by WidgetUpdater so every widget recomposes (countdowns move on). */
    val TICK = longPreferencesKey("tick")
    val TOOL = stringPreferencesKey("tool")
    val LIMIT_ID = stringPreferencesKey("limit_id")
    val TOOLS = stringSetPreferencesKey("tools")
}

private fun toolOf(name: String?): Tool? = Tool.entries.firstOrNull { it.name == name }

fun ringConfig(p: Preferences) = WidgetConfig.Ring(toolOf(p[WidgetKeys.TOOL]) ?: Tool.CLAUDE, p[WidgetKeys.LIMIT_ID])
fun stackConfig(p: Preferences) = WidgetConfig.Stack(p[WidgetKeys.TOOLS]?.mapNotNull(::toolOf)?.toSet() ?: Tool.entries.toSet())
fun pillConfig(p: Preferences) = WidgetConfig.Pill(toolOf(p[WidgetKeys.TOOL]))

/** Each widget is a single image drawn by [WidgetArt]; tapping opens the app. Reads only cached data. */
abstract class ArtWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    abstract fun draw(art: WidgetArt, prefs: Preferences, snapshot: Snapshot?, settings: Settings, now: Long, size: DpSize, look: Look): Bitmap
    abstract fun describe(prefs: Preferences): String

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph = context.graph
        val art = WidgetArt(context)
        val initialSettings = graph.settingsRepo.current()
        provideContent {
            val prefs = currentState<Preferences>()
            prefs[WidgetKeys.TICK] // read so a tick recomposes
            val state by graph.limitsRepo.state.collectAsState()
            val settings by graph.settingsRepo.settings.collectAsState(initialSettings)
            val look = resolveLook(settings.look, readSystemLook(context.applicationContext))
            val bitmap = draw(art, prefs, state.snapshot, settings, System.currentTimeMillis(), LocalSize.current, look)
            Image(
                provider = ImageProvider(bitmap),
                contentDescription = describe(prefs),
                modifier = GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>()),
            )
        }
    }
}

class RingWidget : ArtWidget() {
    override fun draw(art: WidgetArt, prefs: Preferences, snapshot: Snapshot?, settings: Settings, now: Long, size: DpSize, look: Look) =
        art.ring(ringConfig(prefs), snapshot, settings, now, size.width.value, size.height.value, look)
    override fun describe(prefs: Preferences) = "${ringConfig(prefs).tool.displayName} usage ring"
}

class StackWidget : ArtWidget() {
    override fun draw(art: WidgetArt, prefs: Preferences, snapshot: Snapshot?, settings: Settings, now: Long, size: DpSize, look: Look) =
        art.stack(stackConfig(prefs), snapshot, settings, now, size.width.value, size.height.value, look)
    override fun describe(prefs: Preferences) = "Usage bars"
}

class MatrixWidget : ArtWidget() {
    override fun draw(art: WidgetArt, prefs: Preferences, snapshot: Snapshot?, settings: Settings, now: Long, size: DpSize, look: Look) =
        art.matrix(snapshot, settings, now, size.width.value, size.height.value, look)
    override fun describe(prefs: Preferences) = "Usage grid"
}

class PillWidget : ArtWidget() {
    override fun draw(art: WidgetArt, prefs: Preferences, snapshot: Snapshot?, settings: Settings, now: Long, size: DpSize, look: Look) =
        art.pill(pillConfig(prefs), snapshot, settings, now, size.width.value, size.height.value, look)
    override fun describe(prefs: Preferences) = "Next limit reset"
}

class RingWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = RingWidget() }
class StackWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = StackWidget() }
class MatrixWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MatrixWidget() }
class PillWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = PillWidget() }
