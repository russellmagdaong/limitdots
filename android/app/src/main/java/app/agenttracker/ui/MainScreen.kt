package app.agenttracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.agenttracker.data.ToolUsage
import app.agenttracker.data.UiState
import app.agenttracker.logic.ShownLimit
import app.agenttracker.logic.formatCountdown
import app.agenttracker.logic.formatResetClock
import app.agenttracker.logic.isRed
import app.agenttracker.logic.shown
import app.agenttracker.logic.visibleTools
import app.agenttracker.look.LookFont
import app.agenttracker.settings.Settings
import app.agenttracker.ui.theme.Fonts
import app.agenttracker.ui.theme.LocalLook
import app.agenttracker.ui.theme.Palette
import app.agenttracker.ui.theme.cardShape
import java.time.ZoneId
import kotlin.math.roundToInt

private const val STALE_MS = 15 * 60_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    state: UiState,
    settings: Settings,
    now: Long,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val snapshot = state.snapshot
    val stale = snapshot?.fetchedAt?.let { now - it > STALE_MS } ?: true
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize().background(Palette.Background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Header(state, now, onOpenSettings) }
            val tools = snapshot?.let { visibleTools(it, settings) }.orEmpty()
            if (tools.isEmpty()) {
                item {
                    Text(
                        if (snapshot == null) "No numbers yet. Once your PC answers, your limits show up here."
                        else "All tools are switched off in settings.",
                        color = Palette.Muted, fontFamily = Fonts.Body, fontSize = 13.sp,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
            items(tools, key = { it.tool.name }) { ToolCard(it, settings, now, stale) }
        }
    }
}

@Composable
private fun Header(state: UiState, now: Long, onOpenSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(LocalLook.current.title("Limits"), fontFamily = Fonts.Display, fontWeight = Fonts.DisplayWeight, fontSize = 24.sp, color = Palette.Fg, lineHeight = 24.sp)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (isConnected(state)) Palette.Green else Palette.Muted))
                Spacer(Modifier.width(6.dp))
                Text(connectionText(state, now), color = Palette.Muted, fontFamily = Fonts.Body, fontSize = 12.sp)
            }
        }
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(Palette.Raised).clickable(onClick = onOpenSettings)
                .semantics { contentDescription = "Settings" },
            contentAlignment = Alignment.Center,
        ) { Text("⚙", color = Palette.Fg, fontSize = 17.sp) }
    }
}

@Composable
private fun ToolCard(t: ToolUsage, settings: Settings, now: Long, stale: Boolean) {
    Column(
        Modifier.fillMaxWidth().clip(cardShape()).background(Palette.Card).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(LocalLook.current.title(t.tool.displayName), fontFamily = Fonts.Display, fontWeight = Fonts.DisplayWeight, fontSize = 16.sp,
                letterSpacing = if (LocalLook.current.font == LookFont.DOT) 0.8.sp else 0.sp,
                color = Palette.Fg, modifier = Modifier.weight(1f))
            t.plan?.let { PlanChip(it) }
        }
        if (!t.ok) {
            Text(t.error ?: "${t.tool.displayName} isn't available", color = Palette.Muted, fontFamily = Fonts.Body, fontSize = 12.sp)
        } else {
            Column(Modifier.alpha(if (stale) 0.55f else 1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                t.limits.forEach { LimitRow(shown(it, now), settings, now) }
            }
        }
        t.credits?.let {
            HorizontalDivider(color = Palette.Line, thickness = 1.dp)
            Text("${formatCredits(it)} credits left", color = Palette.Muted, fontFamily = Fonts.Body, fontSize = 12.sp)
        }
    }
}

@Composable
private fun PlanChip(plan: String) {
    Text(
        plan.uppercase(),
        style = TextStyle(fontFamily = Fonts.Body, fontWeight = FontWeight.Medium, fontSize = 10.sp, letterSpacing = 0.8.sp),
        color = Palette.Plan,
        modifier = Modifier.border(1.dp, Palette.Plan.copy(alpha = 0.35f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun LimitRow(s: ShownLimit, settings: Settings, now: Long) {
    val red = isRed(s.usedPercent, settings)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.limit.label, color = Palette.Fg, fontFamily = Fonts.Body, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(LocalLook.current.app.percent(s.usedPercent.roundToInt(), red), fontFamily = Fonts.Display, fontWeight = Fonts.DisplayWeight, fontSize = 18.sp, color = if (red) Palette.Red else Palette.Fg)
        }
        MeterBar(s.usedPercent, red)
        Text(resetLine(s, now), color = Palette.Muted, fontFamily = Fonts.Body, fontSize = 11.sp)
    }
}

fun resetLine(s: ShownLimit, now: Long, zone: ZoneId = ZoneId.systemDefault()): String = when {
    s.notStarted -> "not started"
    s.estimated -> "reset (estimated)"
    else -> "resets in ${formatCountdown(s.resetsAt!! - now)} · ${formatResetClock(s.resetsAt, now, zone)}"
}
