package app.agenttracker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import app.agenttracker.ui.theme.Palette
import kotlin.math.min
import kotlin.math.roundToInt

/** A row of dots, lit from the left, as in the mockups. */
@Composable
fun DotBar(pct: Double, red: Boolean, modifier: Modifier = Modifier, dots: Int = 30) {
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        val lit = (pct.coerceIn(0.0, 100.0) / 100.0 * dots).roundToInt()
        val step = size.width / dots
        val r = min(size.height / 2f, step * 0.36f)
        val on = if (red) Palette.Red else Palette.DotOn
        for (i in 0 until dots) {
            drawCircle(if (i < lit) on else Palette.DotOff, r, Offset(step * i + step / 2, size.height / 2))
        }
    }
}

fun formatPercent(pct: Double): String = "${pct.roundToInt()}%"

fun formatCredits(balance: Double): String =
    if (balance % 1.0 == 0.0) balance.toLong().toString() else "%.1f".format(balance)
