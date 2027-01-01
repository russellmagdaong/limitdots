package app.agenttracker.ui.theme

import android.app.Activity
import android.app.WallpaperManager
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.agenttracker.R
import app.agenttracker.look.Look
import app.agenttracker.look.LookFont
import app.agenttracker.look.LookSettings
import app.agenttracker.look.SystemLook
import app.agenttracker.look.readSystemLook
import app.agenttracker.look.resolveLook

val LocalLook = staticCompositionLocalOf { resolveLook(LookSettings()) }

/** The current look's colors. */
object Palette {
    private val look: Look @Composable @ReadOnlyComposable get() = LocalLook.current
    val Background: Color @Composable @ReadOnlyComposable get() = Color(look.page)
    val Card: Color @Composable @ReadOnlyComposable get() = Color(look.card)
    val Raised: Color @Composable @ReadOnlyComposable get() = Color(look.raised)
    /** The sunken track behind a row of choices. */
    val Well: Color @Composable @ReadOnlyComposable get() = Color(look.well)
    val Fg: Color @Composable @ReadOnlyComposable get() = Color(look.app.fg)
    val Muted: Color @Composable @ReadOnlyComposable get() = Color(look.app.muted)
    val Line: Color @Composable @ReadOnlyComposable get() = Color(look.line)
    val DotOff: Color @Composable @ReadOnlyComposable get() = Color(look.app.off)
    val Red: Color @Composable @ReadOnlyComposable get() = Color(look.app.red)
    val Plan: Color @Composable @ReadOnlyComposable get() = Color(look.plan)
    /** Selected choices, switches and buttons, and the text on them. */
    val Action: Color @Composable @ReadOnlyComposable get() = Color(look.action)
    val OnAction: Color @Composable @ReadOnlyComposable get() = Color(look.onAction)
    val ToggleOff: Color @Composable @ReadOnlyComposable get() = Color(look.toggleOff)
    val Green = Color(0xFF3ECF6A)
}

private val DotFamily = FontFamily(Font(R.font.doto_black, FontWeight.Black))
/** Source Serif 4 at 500/600 only; the thin weights are deliberately not bundled. */
private val SerifFamily = FontFamily(
    Font(R.font.source_serif_4_medium, FontWeight.Medium),
    Font(R.font.source_serif_4_semibold, FontWeight.SemiBold),
)
private val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
)

fun displayFamily(font: LookFont): FontFamily = when (font) {
    LookFont.PHONE -> FontFamily.Default
    LookFont.DOT -> DotFamily
    LookFont.INTER -> InterFamily
    LookFont.SERIF -> SerifFamily
}

object Fonts {
    /** Titles and percentages. */
    val Display: FontFamily @Composable @ReadOnlyComposable get() = displayFamily(LocalLook.current.font)
    val DisplayWeight: FontWeight @Composable @ReadOnlyComposable get() = when (LocalLook.current.font) {
        LookFont.PHONE -> FontWeight(LocalLook.current.weight)
        LookFont.DOT -> FontWeight.Black
        LookFont.INTER -> FontWeight.Medium
        LookFont.SERIF -> FontWeight.SemiBold
    }
    val Body: FontFamily @Composable @ReadOnlyComposable get() =
        LocalLook.current.font.let { if (it == LookFont.DOT) InterFamily else displayFamily(it) }
}

/** Corners for app cards, in proportion to the widget corners the look asks for (26 there is [atDefault] here). */
@Composable
fun cardShape(atDefault: Int = 22) = RoundedCornerShape((LocalLook.current.corners * atDefault / 26f).dp)

/** The phone's side of the look, re-read when dark mode or the wallpaper colors change. */
@Composable
fun rememberSystemLook(): SystemLook {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    var changes by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val manager = WallpaperManager.getInstance(context)
        val listener = WallpaperManager.OnColorsChangedListener { _, _ -> changes++ }
        manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        onDispose { manager.removeOnColorsChangedListener(listener) }
    }
    return remember(context, configuration, changes) { readSystemLook(context) }
}

@Composable
fun AgentTrackerTheme(settings: LookSettings, content: @Composable () -> Unit) {
    val system = rememberSystemLook()
    val look = remember(settings, system) { resolveLook(settings, system) }
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = !look.dark
                isAppearanceLightNavigationBars = !look.dark
            }
        }
    }
    CompositionLocalProvider(LocalLook provides look) {
        val base = if (look.dark) darkColorScheme() else lightColorScheme()
        MaterialTheme(
            colorScheme = base.copy(
                background = Palette.Background,
                surface = Palette.Card,
                onBackground = Palette.Fg,
                onSurface = Palette.Fg,
                primary = Palette.Action,
                onPrimary = Palette.OnAction,
            ),
            content = content,
        )
    }
}
