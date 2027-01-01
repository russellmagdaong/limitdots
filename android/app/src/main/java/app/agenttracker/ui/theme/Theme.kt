package app.agenttracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.agenttracker.R

object Palette {
    val Background = Color(0xFF000000)
    val Card = Color(0xFF151312)
    val Raised = Color(0xFF1C1A19)
    val Fg = Color(0xFFF2ECE8)
    val Muted = Color(0xFFA3958D)
    val Line = Color(0x1FF2ECE8)
    val DotOn = Color(0xFFF4EFE9)
    val DotOff = Color(0x29F4EFE9)
    val Red = Color(0xFFE0262C)
    val Gold = Color(0xFFD4A666)
    val Green = Color(0xFF3ECF6A)
    val ToggleOff = Color(0xFF3A3634)
}

object Fonts {
    val Dot = FontFamily(Font(R.font.doto_black, FontWeight.Black))
    /** Source Serif 4 at 500/600 only; the thin weights are deliberately not bundled. */
    val Serif = FontFamily(
        Font(R.font.source_serif_4_medium, FontWeight.Medium),
        Font(R.font.source_serif_4_semibold, FontWeight.SemiBold),
    )
    val Body = FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
    )
}

@Composable
fun AgentTrackerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Palette.Background,
            surface = Palette.Card,
            onBackground = Palette.Fg,
            onSurface = Palette.Fg,
            primary = Palette.Fg,
            onPrimary = Color.Black,
        ),
        content = content,
    )
}
