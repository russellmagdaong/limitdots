package app.agenttracker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.agenttracker.data.Tool
import app.agenttracker.data.UiState
import app.agenttracker.settings.Settings
import app.agenttracker.settings.StatusIconMode
import app.agenttracker.ui.theme.Fonts
import app.agenttracker.ui.theme.LocalLook
import app.agenttracker.ui.theme.Palette
import app.agenttracker.ui.theme.cardShape

@Composable
fun SettingsScreen(
    settings: Settings,
    state: UiState,
    now: Long,
    onUpdate: ((Settings) -> Settings) -> Unit,
    onSavePairing: (String) -> Boolean,
    onBack: () -> Unit,
    onTestReset: (() -> Unit)? = null,
) {
    BackHandler(onBack = onBack)
    Column(
        Modifier.fillMaxSize().background(Palette.Background).safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Palette.Raised).clickable(onClick = onBack)
                    .semantics { contentDescription = "Back" },
                contentAlignment = Alignment.Center,
            ) { Text("←", color = Palette.Fg, fontSize = 17.sp) }
            Spacer(Modifier.width(12.dp))
            Text(LocalLook.current.title("Settings"), fontFamily = Fonts.Display, fontWeight = Fonts.DisplayWeight, fontSize = 24.sp, color = Palette.Fg)
        }

        LookSection(settings.look, settings.redAt) { look -> onUpdate { it.copy(look = look) } }

        Group("Status bar icon") {
            Segmented(
                options = listOf(StatusIconMode.RING to "Ring", StatusIconMode.NUMBER to "Number", StatusIconMode.HIDDEN to "Hidden"),
                selected = settings.statusIcon,
                onSelect = { mode -> onUpdate { it.copy(statusIcon = mode) } },
            )
            if (settings.statusIcon == StatusIconMode.HIDDEN) {
                Stepper("Show when any limit is over", settings.hiddenThreshold) { v -> onUpdate { it.copy(hiddenThreshold = v) } }
            }
        }

        Group("Turn red at") {
            Stepper("Widgets and notification", settings.redAt) { v -> onUpdate { it.copy(redAt = v) } }
        }

        Group("Tools") {
            Tool.entries.forEach { tool ->
                ToggleRow(tool.displayName, tool in settings.enabledTools) { on ->
                    onUpdate { it.copy(enabledTools = if (on) it.enabledTools + tool else it.enabledTools - tool) }
                }
            }
        }

        Group("Reset notifications") {
            Tool.entries.forEach { tool ->
                ToggleRow(tool.displayName, tool in settings.resetNotify) { on ->
                    onUpdate { it.copy(resetNotify = if (on) it.resetNotify + tool else it.resetNotify - tool) }
                }
            }
        }

        Group("Connection") {
            Text(connectionText(state, now), color = Palette.Muted, fontFamily = Fonts.Body, fontSize = 12.sp)
            PairingField(onSavePairing)
        }

        if (onTestReset != null) {
            Group("Debug") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Fire test reset in 1 min", color = Palette.Fg, fontFamily = Fonts.Body, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    RoundButton("▶", "Fire test reset in one minute", onTestReset)
                }
            }
        }
    }
}

@Composable
internal fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(cardShape(20)).background(Palette.Card).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title.uppercase(), color = Palette.Muted, fontFamily = Fonts.Body, fontSize = 11.sp, letterSpacing = 1.3.sp)
        content()
    }
}

@Composable
internal fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Palette.Well).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(50)).background(if (on) Palette.Action else Color.Transparent)
                    .clickable { onSelect(value) }.padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (on) Palette.OnAction else Palette.Muted, fontFamily = Fonts.Body,
                    fontWeight = if (on) FontWeight.Medium else FontWeight.Normal, fontSize = 12.sp)
            }
        }
    }
}

/** 50–95 in steps of 5. */
@Composable
private fun Stepper(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Palette.Fg, fontFamily = Fonts.Body, fontSize = 13.sp, modifier = Modifier.weight(1f))
        RoundButton("−", "Lower") { onChange((value - 5).coerceIn(50, 95)) }
        Text("$value%", fontFamily = Fonts.Display, fontWeight = Fonts.DisplayWeight, fontSize = 17.sp, color = Palette.Fg, modifier = Modifier.padding(horizontal = 10.dp))
        RoundButton("+", "Raise") { onChange((value + 5).coerceIn(50, 95)) }
    }
}

@Composable
private fun RoundButton(text: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(32.dp).clip(CircleShape).background(Palette.Raised).clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Palette.Fg, fontSize = 16.sp) }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Palette.Fg, fontFamily = Fonts.Body, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Palette.Action, checkedThumbColor = Palette.OnAction, checkedBorderColor = Palette.Action,
                uncheckedTrackColor = Palette.ToggleOff, uncheckedThumbColor = Palette.Muted, uncheckedBorderColor = Palette.ToggleOff,
            ),
        )
    }
}

@Composable
private fun PairingField(onSave: (String) -> Boolean) {
    var text by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    fun save() {
        if (onSave(text)) { text = ""; message = "Saved. Checking your PC…" }
        else message = "That doesn't look like a pairing link."
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it; message = null },
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Paste the pairing link from your PC", fontFamily = Fonts.Body, fontSize = 13.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { save() }),
        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = Fonts.Body, fontSize = 13.sp, color = Palette.Fg),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Palette.Fg, unfocusedBorderColor = Palette.Line,
            focusedPlaceholderColor = Palette.Muted, unfocusedPlaceholderColor = Palette.Muted, cursorColor = Palette.Fg,
        ),
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(message ?: "Found in pairing.txt on your PC. Treat it like a password.", color = Palette.Muted,
            fontFamily = Fonts.Body, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Box(
            Modifier.clip(RoundedCornerShape(50)).background(Palette.Action).clickable { save() }.padding(horizontal = 16.dp, vertical = 8.dp),
        ) { Text("Save", color = Palette.OnAction, fontFamily = Fonts.Body, fontWeight = FontWeight.Medium, fontSize = 12.sp) }
    }
}
