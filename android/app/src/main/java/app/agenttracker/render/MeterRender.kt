package app.agenttracker.render

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import app.agenttracker.look.Meter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }

private fun lit(pct: Double, of: Int) = (pct.coerceIn(0.0, 100.0) / 100 * of).roundToInt()

/**
 * A horizontal meter centred on [cy]. [rowH] is the height of the text row it sits in and sets how thick it is;
 * [dotRadius] and [dots] only apply to dots. Shared by the widgets and the app.
 */
fun drawMeterRow(
    c: Canvas, meter: Meter, x: Float, cy: Float, width: Float, rowH: Float, pct: Double,
    dots: Int, dotRadius: Float, on: Int, off: Int,
) {
    val onP = fill(on)
    val offP = fill(off)
    when (meter) {
        Meter.DOTS -> {
            val n = lit(pct, dots)
            val step = width / dots
            val r = min(dotRadius, step * 0.36f)
            for (i in 0 until dots) c.drawCircle(x + step * i + step / 2, cy, r, if (i < n) onP else offP)
        }
        Meter.BLOCKS -> {
            val count = 16
            val n = lit(pct, count)
            val step = width / count
            val h = rowH * 0.5f
            for (i in 0 until count) {
                val left = x + step * i
                c.drawRoundRect(RectF(left, cy - h / 2, left + step * 0.8f, cy + h / 2), h * 0.2f, h * 0.2f, if (i < n) onP else offP)
            }
        }
        Meter.BAR, Meter.THICK, Meter.LINE -> {
            val h = rowH * when (meter) { Meter.BAR -> 0.38f; Meter.THICK -> 0.7f; else -> 0.17f }
            val r = if (meter == Meter.THICK) h * 0.36f else h / 2
            val track = RectF(x, cy - h / 2, x + width, cy + h / 2)
            filledTrack(c, track, RectF(track).apply { right = left + width * part(pct) }, r, meter, onP, offP)
        }
    }
}

/** A vertical meter filling [box] from the bottom: ten cells, or one bar. */
fun drawMeterColumn(c: Canvas, meter: Meter, box: RectF, cell: Float, gap: Float, pct: Double?, on: Int, off: Int) {
    val onP = fill(on)
    val offP = fill(off)
    if (meter == Meter.DOTS || meter == Meter.BLOCKS) {
        val n = pct?.let { lit(it, 10) } ?: 0
        for (row in 0 until 10) {
            val y = box.top + row * (cell + gap)
            c.drawRoundRect(RectF(box.left, y, box.left + cell, y + cell), cell * 0.22f, cell * 0.22f, if (9 - row < n) onP else offP)
        }
        return
    }
    val w = cell * when (meter) { Meter.BAR -> 0.7f; Meter.THICK -> 1f; else -> 0.28f }
    val r = if (meter == Meter.THICK) w * 0.3f else w / 2
    val track = RectF(box.centerX() - w / 2, box.top, box.centerX() + w / 2, box.bottom)
    filledTrack(c, track, RectF(track).apply { top = bottom - height() * part(pct ?: 0.0) }, r, meter, onP, offP)
}

/** A round meter starting at 12 o'clock. [size] is the widget's side; proportions are taken from a 150-unit drawing. */
fun drawMeterRing(c: Canvas, meter: Meter, size: Int, pct: Double?, on: Int, off: Int) {
    val u = size / 150f
    val mid = size / 2f
    val r = size * 64f / 150f
    if (meter == Meter.DOTS) {
        val n = 44
        val count = pct?.let { lit(it, n) } ?: 0
        val dotR = size * 2.6f / 150f
        for (i in 0 until n) {
            val a = -PI / 2 + i * 2 * PI / n
            c.drawCircle(mid + (r * cos(a)).toFloat(), mid + (r * sin(a)).toFloat(), dotR, fill(if (i < count) on else off))
        }
        return
    }
    fun stroke(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; style = Paint.Style.STROKE; strokeWidth = width
    }
    val box = RectF(mid - r, mid - r, mid + r, mid + r)
    if (meter == Meter.BLOCKS) {
        val n = 24
        val count = pct?.let { lit(it, n) } ?: 0
        val step = 360f / n
        for (i in 0 until n) c.drawArc(box, -90f + i * step, step * 0.8f, false, stroke(if (i < count) on else off, 9 * u))
        return
    }
    val w = u * when (meter) { Meter.BAR -> 8f; Meter.THICK -> 13f; else -> 3f }
    c.drawCircle(mid, mid, r, stroke(off, w))
    val sweep = 360f * part(pct ?: 0.0)
    if (sweep > 0) c.drawArc(box, -90f, sweep, false, stroke(on, w).apply { strokeCap = Paint.Cap.ROUND })
}

private fun part(pct: Double) = (pct.coerceIn(0.0, 100.0) / 100).toFloat()

/** The filled part is clipped to the track, so a few percent doesn't poke out of its rounded ends. */
private fun filledTrack(c: Canvas, track: RectF, filled: RectF, r: Float, meter: Meter, on: Paint, off: Paint) {
    c.drawRoundRect(track, r, r, off)
    if (filled.width() <= 0 || filled.height() <= 0) return
    val save = c.save()
    c.clipPath(android.graphics.Path().apply { addRoundRect(track, r, r, android.graphics.Path.Direction.CW) })
    val inner = if (meter == Meter.THICK) 0f else r
    c.drawRoundRect(filled, inner, inner, on)
    c.restoreToCount(save)
}
