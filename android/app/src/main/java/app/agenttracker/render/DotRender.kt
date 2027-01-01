package app.agenttracker.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object DotColors {
    const val ON = 0xFFF4EFE9.toInt()
    const val OFF = 0x29F4EFE9
    const val RED = 0xFFE0262C.toInt()
    /** Status bar icons are tinted by the system; only alpha matters there. */
    const val STATUS_ON = 0xFFFFFFFF.toInt()
    const val STATUS_OFF = 0x55FFFFFF
}

private fun litCount(pct: Double, dots: Int) = (pct.coerceIn(0.0, 100.0) / 100.0 * dots).roundToInt()

private fun bitmap(w: Int, h: Int) = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)

private fun fill(color: Int, antiAlias: Boolean = true) =
    Paint().apply { this.color = color; style = Paint.Style.FILL; isAntiAlias = antiAlias }

/** Ring of [dots] starting at 12 o'clock, clockwise; the first round(pct% × dots) are lit. */
fun renderRing(pct: Double, dots: Int, sizePx: Int, red: Boolean, dotRadiusPx: Float): Bitmap {
    val b = bitmap(sizePx, sizePx)
    val c = Canvas(b)
    val on = fill(if (red) DotColors.RED else DotColors.ON)
    val off = fill(DotColors.OFF)
    val lit = litCount(pct, dots)
    val centre = sizePx / 2f
    val r = centre - dotRadiusPx - 1f
    for (i in 0 until dots) {
        val a = -PI / 2 + i * 2 * PI / dots
        c.drawCircle(centre + (r * cos(a)).toFloat(), centre + (r * sin(a)).toFloat(), dotRadiusPx, if (i < lit) on else off)
    }
    return b
}

/** Horizontal row of [dots], lit from the left. */
fun renderDotBar(
    pct: Double, dots: Int, widthPx: Int, heightPx: Int, red: Boolean,
    onColor: Int = DotColors.ON, offColor: Int = DotColors.OFF,
): Bitmap {
    val b = bitmap(widthPx, heightPx)
    val c = Canvas(b)
    val on = fill(if (red) DotColors.RED else onColor)
    val off = fill(offColor)
    val lit = litCount(pct, dots)
    val step = widthPx.toFloat() / dots
    val radius = min(heightPx / 2f, step * 0.36f)
    for (i in 0 until dots) {
        c.drawCircle(step * i + step / 2, heightPx / 2f, radius, if (i < lit) on else off)
    }
    return b
}

/** One column per value, each [rows] dots tall, filled bottom-up. A null column is all off. */
fun renderMatrix(columns: List<Double?>, rows: Int = 10, cellPx: Int, gapPx: Int, red: (Int) -> Boolean): Bitmap {
    val w = columns.size * cellPx + (columns.size - 1).coerceAtLeast(0) * gapPx
    val h = rows * cellPx + (rows - 1) * gapPx
    val b = bitmap(w, h)
    val c = Canvas(b)
    val off = fill(DotColors.OFF)
    val radius = cellPx / 2f - 0.5f
    columns.forEachIndexed { col, pct ->
        val on = fill(if (red(col)) DotColors.RED else DotColors.ON)
        val lit = pct?.let { litCount(it, rows) } ?: 0
        val cx = col * (cellPx + gapPx) + cellPx / 2f
        for (row in 0 until rows) {
            val fromBottom = rows - 1 - row
            val cy = row * (cellPx + gapPx) + cellPx / 2f
            c.drawCircle(cx, cy, radius, if (fromBottom < lit) on else off)
        }
    }
    return b
}

/** 12-dot ring for the status bar: white only, off dots translucent. Null = all off. */
fun renderStatusRing(pct: Double?, sizePx: Int): Bitmap {
    val b = bitmap(sizePx, sizePx)
    val c = Canvas(b)
    val on = fill(DotColors.STATUS_ON, antiAlias = false)
    val off = fill(DotColors.STATUS_OFF, antiAlias = false)
    val lit = pct?.let { litCount(it, 12) } ?: 0
    val dotR = sizePx / 11f
    val centre = sizePx / 2f
    val r = centre - dotR - 0.5f
    for (i in 0 until 12) {
        val a = -PI / 2 + i * 2 * PI / 12
        c.drawCircle(centre + (r * cos(a)).toFloat(), centre + (r * sin(a)).toFloat(), dotR, if (i < lit) on else off)
    }
    return b
}

private val DIGITS = arrayOf(
    "111101101101111", "010110010010111", "111001111100111", "111001111001111", "101101111001001",
    "111100111001111", "111100111101111", "111001001001001", "111101111101111", "111101111001111",
)

/** Percentage as 3×5 dot-matrix digits (max "99"), white only. */
fun renderStatusNumber(pct: Int, sizePx: Int): Bitmap {
    val b = bitmap(sizePx, sizePx)
    val c = Canvas(b)
    val on = fill(DotColors.STATUS_ON, antiAlias = false)
    val text = pct.coerceIn(0, 99).toString()
    val cols = text.length * 3 + (text.length - 1)
    val cell = sizePx.toFloat() / 8f
    val x0 = (sizePx - cols * cell) / 2f
    val y0 = (sizePx - 5 * cell) / 2f
    text.forEachIndexed { d, ch ->
        val glyph = DIGITS[ch - '0']
        for (row in 0 until 5) for (col in 0 until 3) {
            if (glyph[row * 3 + col] == '1') {
                val cx = x0 + (d * 4 + col) * cell + cell / 2
                val cy = y0 + row * cell + cell / 2
                c.drawCircle(cx, cy, cell * 0.45f, on)
            }
        }
    }
    return b
}

/** Text drawn to a tight bitmap, so widgets can use bundled fonts (Doto, Source Serif 4). */
fun renderText(text: String, typeface: Typeface, textSizePx: Float, color: Int): Bitmap {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = typeface; textSize = textSizePx; this.color = color }
    val fm = paint.fontMetrics
    val b = bitmap(ceil(paint.measureText(text)).toInt() + 2, ceil(fm.descent - fm.ascent).toInt())
    Canvas(b).drawText(text, 1f, -fm.ascent, paint)
    return b
}
