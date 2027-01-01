package app.agenttracker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import app.agenttracker.look.Meter
import app.agenttracker.render.drawMeterRow
import app.agenttracker.ui.theme.LocalLook

/** How full a limit is, in the current look's meter shape. */
@Composable
fun MeterBar(pct: Double, red: Boolean, modifier: Modifier = Modifier, dots: Int = 30) {
    val look = LocalLook.current
    val height = when (look.meter) { Meter.DOTS -> 6.dp; Meter.BAR -> 7.dp; Meter.THICK -> 13.dp; Meter.BLOCKS -> 9.dp; Meter.LINE -> 3.dp }
    Canvas(modifier.fillMaxWidth().height(height)) {
        drawIntoCanvas {
            drawMeterRow(
                it.nativeCanvas, look.meter, 0f, size.height / 2, size.width, 18.dp.toPx(), pct,
                dots, size.height / 2, if (red) look.app.red else look.app.accent, look.app.off,
            )
        }
    }
}

fun formatCredits(balance: Double): String =
    if (balance % 1.0 == 0.0) balance.toLong().toString() else "%.1f".format(balance)
