package app.agenttracker.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.agenttracker.data.Limit
import app.agenttracker.data.LimitKind
import app.agenttracker.data.OrcaState
import app.agenttracker.data.Snapshot
import app.agenttracker.data.Tool
import app.agenttracker.data.ToolUsage
import app.agenttracker.look.LookFont
import app.agenttracker.look.LookMode
import app.agenttracker.look.LookSettings
import app.agenttracker.look.MAX_CORNERS
import app.agenttracker.look.Meter
import app.agenttracker.look.ThemeId
import app.agenttracker.look.resolveLook
import app.agenttracker.settings.Settings
import app.agenttracker.ui.theme.Fonts
import app.agenttracker.ui.theme.Palette
import app.agenttracker.ui.theme.cardShape
import app.agenttracker.ui.theme.displayFamily
import app.agenttracker.ui.theme.rememberSystemLook
import app.agenttracker.widget.WidgetArt
import app.agenttracker.widget.WidgetConfig
import kotlin.math.roundToInt

private val ACCENTS = listOf(
    "White" to 0xFFF4EFE9, "Blue" to 0xFF2F7BF6, "Teal" to 0xFF12A594, "Yellow" to 0xFFF2B90C,
    "Orange" to 0xFFF0722A, "Pink" to 0xFFE75A9C, "Violet" to 0xFF8B6CF0,
).map { it.first to it.second.toInt() }

private val BACKGROUNDS = listOf(
    "Black" to 0xFF000000, "White" to 0xFFFFFFFF, "Navy" to 0xFF1D2B45, "Forest" to 0xFF24382D, "Peach" to 0xFFF3D9C9,
).map { it.first to it.second.toInt() }

/** Everything about how the app and widgets look. Sliders preview live and save when let go. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LookSection(saved: LookSettings, redAt: Int, onChange: (LookSettings) -> Unit) {
    var draft by remember(saved) { mutableStateOf(saved) }
    fun pick(next: LookSettings) { draft = next; onChange(next) }
    val save = { onChange(draft) }
    val now = resolveLook(draft, rememberSystemLook())

    Group("Theme") {
        WidgetPreview(draft, redAt)
        Chips(ThemeId.entries.map { it to it.title }, draft.theme) { pick(draft.withTheme(it)) }
        Text(draft.theme.suits, color = Palette.Muted, fontFamily = Fonts.Body, fontSize = 12.sp)
        Segmented(
            listOf(LookMode.LIGHT to "Light", LookMode.DARK to "Dark", LookMode.PHONE to "Follow phone"), draft.mode,
        ) { pick(draft.copy(mode = it)) }
        if (draft.isChanged) Chip("Reset to theme", false) { pick(draft.withTheme(draft.theme)) }
    }
    Group("Accent color") {
        ColorChoice("accent", ACCENTS, draft.accent, now.widget.accent, { draft = draft.copy(accent = it) }, save) { pick(draft.copy(accent = it)) }
    }
    Group("Meter shape") {
        Chips(Meter.entries.map { it to it.label }, now.meter) { pick(draft.copy(meter = it)) }
    }
    Group("Font") {
        Chips(LookFont.entries.map { it to it.label }, now.font, { displayFamily(it) }) { pick(draft.copy(font = it)) }
    }
    Group("Widget background") {
        ColorChoice("background", BACKGROUNDS, draft.background, now.glass or (0xFF shl 24), { draft = draft.copy(background = it) }, save) {
            pick(draft.copy(background = it))
        }
        val seeThrough = draft.seeThrough ?: draft.theme.seeThrough
        LabeledSlider("See-through", "$seeThrough%", seeThrough / 100f, save) { draft = draft.copy(seeThrough = (it * 20).roundToInt() * 5) }
        LabeledSlider("Corner roundness", "${now.corners}", now.corners / MAX_CORNERS.toFloat(), save) {
            draft = draft.copy(corners = (it * MAX_CORNERS).roundToInt())
        }
    }
}

@Composable
private fun WidgetPreview(look: LookSettings, redAt: Int) {
    val context = LocalContext.current
    val system = rememberSystemLook()
    val art = remember(context) { WidgetArt(context) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().clip(cardShape(16)).background(Color(system.wallpaper ?: 0xFF6B6F76.toInt())).padding(12.dp),
        ) {
            val width = maxWidth.value
            val bitmap = remember(look, system, width, redAt) {
                art.stack(
                    WidgetConfig.Stack(setOf(Tool.CLAUDE, Tool.CODEX)), SAMPLE, Settings(redAt = redAt), 0L, width, 134f, resolveLook(look, system),
                ).asImageBitmap()
            }
            Image(bitmap, "Preview of the bars widget", Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
        Text(if (system.wallpaper != null) "Sample numbers on your wallpaper's main color" else "Sample numbers", color = Palette.Muted, fontFamily = Fonts.Body, fontSize = 11.sp)
    }
}

private val SAMPLE: Snapshot = run {
    fun limit(tool: Tool, kind: LimitKind, pct: Double, minutes: Long) =
        Limit("${tool.name}.$kind", tool, "", "", kind, pct, minutes * 60_000)
    fun usage(tool: Tool, vararg l: Limit) = ToolUsage(tool, true, null, null, null, l.toList(), null)
    Snapshot(
        null, null, OrcaState.OK, null,
        listOf(
            usage(Tool.CLAUDE, limit(Tool.CLAUDE, LimitKind.SESSION, 96.0, 72), limit(Tool.CLAUDE, LimitKind.WEEKLY, 41.0, 7800)),
            usage(Tool.CODEX, limit(Tool.CODEX, LimitKind.SESSION, 18.0, 296), limit(Tool.CODEX, LimitKind.WEEKLY, 34.0, 8640)),
        ),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Chips(options: List<Pair<T, String>>, selected: T, font: @Composable (T) -> FontFamily = { Fonts.Body }, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) -> Chip(label, value == selected, font(value)) { onSelect(value) } }
    }
}

@Composable
private fun Chip(label: String, on: Boolean, font: FontFamily = Fonts.Body, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(if (on) Palette.Action else Palette.Raised).clickable(onClick = onClick)
            .semantics { selected = on }.padding(horizontal = 14.dp, vertical = 10.dp),
    ) { Text(label, color = if (on) Palette.OnAction else Palette.Fg, fontFamily = font, fontWeight = FontWeight.Medium, fontSize = 13.sp) }
}

/** The theme's own color, a few ready ones, or any color by hue, strength and brightness. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorChoice(
    what: String, ready: List<Pair<String, Int>>, picked: Int?, shown: Int,
    onDraft: (Int) -> Unit, onSave: () -> Unit, onPick: (Int?) -> Unit,
) {
    var mixing by rememberSaveable { mutableStateOf(false) }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Chip("From theme", picked == null) { mixing = false; onPick(null) }
        ready.forEach { (name, color) ->
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { mixing = false; onPick(color) }
                    .border(if (picked == color) 3.dp else 0.dp, if (picked == color) Palette.Fg else Color.Transparent, CircleShape)
                    .padding(5.dp).clip(CircleShape).background(Color(color)).border(1.dp, Palette.Line, CircleShape)
                    .semantics { contentDescription = "$name $what"; selected = picked == color },
            )
        }
        Chip("Any color", mixing || (picked != null && ready.none { it.second == picked })) { mixing = !mixing }
    }
    if (mixing) {
        // Kept here rather than worked out from the color, because grey and black have no hue to read back.
        val hsv = remember { mutableStateOf(FloatArray(3).also { android.graphics.Color.colorToHSV(picked ?: shown, it) }) }
        fun set(i: Int, v: Float) {
            hsv.value = hsv.value.copyOf().also { it[i] = v }
            onDraft(android.graphics.Color.HSVToColor(hsv.value))
        }
        LabeledSlider("Hue", "", hsv.value[0] / 360f, onSave) { set(0, it * 360f) }
        LabeledSlider("Strength", "", hsv.value[1], onSave) { set(1, it) }
        LabeledSlider("Brightness", "", hsv.value[2], onSave) { set(2, it) }
    }
}

@Composable
private fun LabeledSlider(label: String, value: String, at: Float, onDone: () -> Unit, onMove: (Float) -> Unit) {
    Column {
        Row {
            Text(label, color = Palette.Fg, fontFamily = Fonts.Body, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(value, color = Palette.Muted, fontFamily = Fonts.Body, fontSize = 13.sp)
        }
        Slider(
            value = at.coerceIn(0f, 1f), onValueChange = onMove, onValueChangeFinished = onDone,
            modifier = Modifier.semantics { contentDescription = label },
            colors = SliderDefaults.colors(thumbColor = Palette.Action, activeTrackColor = Palette.Action, inactiveTrackColor = Palette.ToggleOff),
        )
    }
}
