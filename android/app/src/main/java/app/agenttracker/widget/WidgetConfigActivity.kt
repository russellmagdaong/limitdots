package app.agenttracker.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import app.agenttracker.data.Tool
import app.agenttracker.graph
import app.agenttracker.logic.usage
import app.agenttracker.ui.theme.AgentTrackerTheme
import app.agenttracker.ui.theme.Fonts
import app.agenttracker.ui.theme.LocalLook
import app.agenttracker.ui.theme.Palette
import app.agenttracker.ui.theme.cardShape
import kotlinx.coroutines.launch

/** Options for widgets A (ring), B (bars) and D (next reset), shown when the widget is added or reconfigured. */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }

        val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider?.className
        val kind = when (provider) {
            RingWidgetReceiver::class.java.name -> Kind.RING
            StackWidgetReceiver::class.java.name -> Kind.STACK
            PillWidgetReceiver::class.java.name -> Kind.PILL
            else -> { finish(); return }
        }
        enableEdgeToEdge()
        setContent {
            val settings by graph.settingsRepo.settings.collectAsState(initial = null)
            AgentTrackerTheme(settings?.look ?: return@setContent) {
                val scope = rememberCoroutineScope()
                val uiState by graph.limitsRepo.state.collectAsState()
                var tool by remember { mutableStateOf<Tool?>(if (kind == Kind.PILL) null else Tool.CLAUDE) }
                var limitId by remember { mutableStateOf<String?>(null) }
                var tools by remember { mutableStateOf(Tool.entries.toSet()) }

                fun save() = scope.launch {
                    val glanceId = GlanceAppWidgetManager(this@WidgetConfigActivity).getGlanceIdBy(appWidgetId)
                    updateAppWidgetState(this@WidgetConfigActivity, glanceId) { p ->
                        when (kind) {
                            Kind.RING -> {
                                p[WidgetKeys.TOOL] = (tool ?: Tool.CLAUDE).name
                                limitId?.let { p[WidgetKeys.LIMIT_ID] = it } ?: p.remove(WidgetKeys.LIMIT_ID)
                            }
                            Kind.STACK -> p[WidgetKeys.TOOLS] = tools.map { it.name }.toSet()
                            Kind.PILL -> tool?.let { p[WidgetKeys.TOOL] = it.name } ?: p.remove(WidgetKeys.TOOL)
                        }
                    }
                    when (kind) {
                        Kind.RING -> RingWidget().update(this@WidgetConfigActivity, glanceId)
                        Kind.STACK -> StackWidget().update(this@WidgetConfigActivity, glanceId)
                        Kind.PILL -> PillWidget().update(this@WidgetConfigActivity, glanceId)
                    }
                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                    finish()
                }

                Column(
                    Modifier.fillMaxSize().background(Palette.Background).safeDrawingPadding().verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(LocalLook.current.title(kind.title), fontFamily = Fonts.Display, fontWeight = Fonts.DisplayWeight, fontSize = 24.sp, color = Palette.Fg)
                    when (kind) {
                        Kind.RING -> {
                            Group("Tool") {
                                Tool.entries.forEach { t -> Choice(t.displayName, tool == t) { tool = t; limitId = null } }
                            }
                            val limits = uiState.snapshot?.usage(tool ?: Tool.CLAUDE)?.limits.orEmpty()
                            Group("Limit") {
                                Choice("Closest to full", limitId == null) { limitId = null }
                                limits.forEach { l -> Choice(l.label, limitId == l.id) { limitId = l.id } }
                            }
                        }
                        Kind.STACK -> Group("Show") {
                            Tool.entries.forEach { t ->
                                Choice(t.displayName, t in tools) {
                                    val next = if (t in tools) tools - t else tools + t
                                    if (next.isNotEmpty()) tools = next
                                }
                            }
                        }
                        Kind.PILL -> Group("Count down to") {
                            Choice("Whichever resets next", tool == null) { tool = null }
                            Tool.entries.forEach { t -> Choice(t.displayName, tool == t) { tool = t } }
                        }
                    }
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Palette.Action).clickable { save() }.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("Add widget", color = Palette.OnAction, fontFamily = Fonts.Body, fontWeight = FontWeight.Medium, fontSize = 14.sp) }
                }
            }
        }
    }

    private enum class Kind(val title: String) { RING("Agent ring"), STACK("Agent bars"), PILL("Next reset") }
}

@Composable
private fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(cardShape(20)).background(Palette.Card).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title.uppercase(), color = Palette.Muted, fontFamily = Fonts.Body, fontSize = 11.sp, letterSpacing = 1.3.sp)
        content()
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Palette.Fg, fontFamily = Fonts.Body, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Box(Modifier.size(12.dp).clip(CircleShape).background(if (selected) Palette.Action else Palette.DotOff))
    }
}
