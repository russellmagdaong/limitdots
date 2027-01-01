package app.agenttracker.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import app.agenttracker.R
import app.agenttracker.data.Snapshot
import app.agenttracker.data.Tool
import app.agenttracker.data.ToolUsage
import app.agenttracker.logic.ShownLimit
import app.agenttracker.logic.formatCountdown
import app.agenttracker.logic.isRed
import app.agenttracker.logic.nextReset
import app.agenttracker.logic.shown
import app.agenttracker.logic.toolHighest
import app.agenttracker.logic.usage
import app.agenttracker.logic.visibleTools
import app.agenttracker.look.Look
import app.agenttracker.look.LookFont
import app.agenttracker.look.Meter
import app.agenttracker.look.resolveLook
import app.agenttracker.render.drawMeterColumn
import app.agenttracker.render.drawMeterRing
import app.agenttracker.render.drawMeterRow
import app.agenttracker.settings.Settings
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Draws each widget as one bitmap so the bundled fonts (Doto, Source Serif 4, Inter) can be used;
 * Glance text can't use custom fonts. Colors, fonts and meter shapes come from the [Look] passed in.
 */
class WidgetArt(context: Context, private val density: Float = context.resources.displayMetrics.density) {
    // Must be initialised before the fonts below, which read it.
    private val context: Context = context.applicationContext ?: context

    private fun font(id: Int, fallback: Typeface) = runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: fallback
    private val dot = font(R.font.doto_black, Typeface.MONOSPACE)
    private val serifSemi = font(R.font.source_serif_4_semibold, Typeface.SERIF)
    private val serifMed = font(R.font.source_serif_4_medium, Typeface.SERIF)
    private val body = font(R.font.inter_regular, Typeface.SANS_SERIF)
    private val bodyMed = font(R.font.inter_medium, Typeface.SANS_SERIF)

    /** False when the bundled fonts couldn't be loaded and system fallbacks are in use. */
    internal val usesBundledFonts: Boolean get() = dot !== Typeface.MONOSPACE && serifSemi !== Typeface.SERIF

    /** The fonts one look draws with. */
    private inner class Faces(look: Look) {
        private val phone = Typeface.DEFAULT
        /** Names and percentages. */
        val display = when (look.font) {
            LookFont.PHONE -> Typeface.create(phone, look.weight, false)
            LookFont.DOT -> dot
            LookFont.INTER -> bodyMed
            LookFont.SERIF -> serifSemi
        }
        val body = when (look.font) { LookFont.PHONE -> phone; LookFont.SERIF -> serifMed; else -> this@WidgetArt.body }
        val bodyMedium = when (look.font) {
            LookFont.PHONE -> Typeface.create(phone, 500, false)
            LookFont.SERIF -> serifMed
            else -> bodyMed
        }
        /** The countdown in the next-reset widget, which pairs the dot font with the serif. */
        val countdown = if (look.font == LookFont.DOT) serifSemi else display
        val countdownLabel = if (look.font == LookFont.DOT) serifMed else body
    }

    private fun dp(v: Float) = v * density

    // ---- A: ring --------------------------------------------------------------------------

    fun ring(
        cfg: WidgetConfig.Ring, snapshot: Snapshot?, settings: Settings, now: Long, wDp: Float, hDp: Float,
        look: Look = resolveLook(settings.look),
    ): Bitmap {
        val faces = Faces(look)
        val inks = look.widget
        val size = max(1, dp(min(wDp, hDp)).roundToInt())
        val (b, c) = canvas(size, size)
        glassCircle(c, size, look)
        val stale = isStale(snapshot, now)

        val t = snapshot?.usage(cfg.tool)
        val enabled = cfg.tool in settings.enabledTools
        val s = if (enabled && t != null && t.ok) pickRingLimit(t, cfg.limitId, now) else null
        val pct = s?.usedPercent
        val red = pct != null && isRed(pct, settings)

        withAlpha(c, stale) {
            drawMeterRing(c, look.meter, size, pct, if (red) inks.red else inks.accent, inks.off)

            val label = (if (s != null) "${cfg.tool.shortName} · ${compactLabel(s.limit)}" else cfg.tool.shortName).let(look::title)
            val labelP = text(look, faces.bodyMedium, size * if (look.font == LookFont.DOT) 0.062f else 0.07f, inks.fg, alpha = 0.85f)
                .apply { if (look.font == LookFont.DOT) letterSpacing = 0.14f }
            val numP = text(look, faces.display, size * 0.27f, inks.fg)
            val pctP = text(look, faces.display, size * 0.105f, inks.fg)
            val subP = text(look, faces.body, size * 0.066f, inks.muted)
            val sub = when {
                !enabled -> "off in settings"
                t == null -> "no data yet"
                !t.ok -> "unavailable"
                s == null -> "no limits"
                else -> resetShort(s, now)
            }
            val gap = size * 0.02f
            val total = labelP.lineHeight() + gap + numP.capHeight() + gap * 3 + subP.lineHeight()
            var y = size / 2f - total / 2f
            y += labelP.lineHeight(); drawCentered(c, label, size / 2f, y - labelP.descent(), labelP, size * 0.62f)
            y += gap + numP.capHeight()
            val num = pct?.let { inks.percent(it.roundToInt(), red).dropLast(1) } ?: "–"
            val pctW = if (pct != null) pctP.measureText("%") else 0f
            shrinkToFit(numP, num, size * 0.72f - pctW) // "! 100" in a wide font
            val numW = numP.measureText(num)
            val x0 = size / 2f - (numW + pctW) / 2f
            c.drawText(num, x0, y, numP)
            if (pct != null) c.drawText("%", x0 + numW, y, pctP)
            y += gap * 3 + subP.lineHeight()
            drawCentered(c, sub, size / 2f, y - subP.descent(), subP, size * 0.6f)
        }
        return b
    }

    // ---- B: stacked bars ------------------------------------------------------------------

    fun stack(
        cfg: WidgetConfig.Stack, snapshot: Snapshot?, settings: Settings, now: Long, wDp: Float, hDp: Float,
        look: Look = resolveLook(settings.look),
    ): Bitmap {
        val faces = Faces(look)
        val inks = look.widget
        val w = max(1, dp(wDp).roundToInt())
        val h = max(1, dp(hDp).roundToInt())
        val (b, c) = canvas(w, h)
        glassRect(c, w, h, look)
        val tools = snapshot?.let { s -> visibleTools(s, settings).filter { it.tool in cfg.tools } }.orEmpty()
        if (tools.isEmpty()) {
            emptyMessage(c, w, h, look, faces, if (snapshot == null) "No data yet" else "No tools selected")
            return b
        }
        val pad = dp(16f)
        val rows = tools.sumOf { 1 + max(1, it.limits.size) }
        val rowH = min(dp(17f), (h - 2 * pad) / rows)
        val nameP = text(look, faces.display, rowH * 0.82f, inks.fg).apply { if (look.font == LookFont.DOT) letterSpacing = 0.06f }
        val keyP = text(look, faces.body, rowH * 0.62f, inks.muted)
        val pctP = text(look, faces.body, rowH * 0.62f, inks.fg).apply { textAlign = Paint.Align.RIGHT; fontFeatureSettings = "tnum" }
        val timeP = text(look, faces.body, rowH * 0.62f, inks.muted).apply { textAlign = Paint.Align.RIGHT; fontFeatureSettings = "tnum" }
        val keyW = max(rowH * 2.2f, tools.flatMap { it.limits }.maxOfOrNull { keyP.measureText(look.title(compactLabel(it))) + rowH * 0.6f } ?: 0f)
        val pctW = rowH * 2.4f
        val timeW = rowH * 3.6f
        val barX = pad + keyW
        val barW = w - pad - timeW - pctW - barX - rowH * 0.4f
        withAlpha(c, isStale(snapshot, now)) {
            var y = pad
            for (t in tools) {
                c.drawText(look.title(t.tool.displayName), pad, y + rowH * 0.8f, nameP)
                y += rowH
                if (!t.ok || t.limits.isEmpty()) {
                    c.drawText(ellipsize(t.error ?: "unavailable", keyP, w - 2 * pad), pad, y + rowH * 0.72f, keyP)
                    y += rowH
                    continue
                }
                for (l in t.limits) {
                    val s = shown(l, now)
                    val red = isRed(s.usedPercent, settings)
                    val mid = y + rowH / 2f
                    c.drawText(look.title(compactLabel(l)), pad, mid + keyP.textSize * 0.35f, keyP)
                    drawMeterRow(c, look.meter, barX, mid, barW, rowH, s.usedPercent, 22, rowH * 0.17f, if (red) inks.red else inks.accent, inks.off)
                    // Red dots are warning enough; the other meters color the number too.
                    pctP.color = if (red && look.meter != Meter.DOTS) inks.red else inks.fg
                    c.drawText(inks.percent(s.usedPercent.roundToInt(), red), w - pad - timeW, mid + pctP.textSize * 0.35f, pctP)
                    c.drawText(resetCompact(s, now), w - pad.toFloat(), mid + timeP.textSize * 0.35f, timeP)
                    y += rowH
                }
            }
        }
        return b
    }

    // ---- C: dot matrix --------------------------------------------------------------------

    fun matrix(
        snapshot: Snapshot?, settings: Settings, now: Long, wDp: Float, hDp: Float,
        look: Look = resolveLook(settings.look),
    ): Bitmap {
        val faces = Faces(look)
        val inks = look.widget
        val w = max(1, dp(wDp).roundToInt())
        val h = max(1, dp(hDp).roundToInt())
        val (b, c) = canvas(w, h)
        glassRect(c, w, h, look)
        val cols = snapshot?.let { matrixColumns(it, settings, now) }.orEmpty()
        if (cols.isEmpty()) {
            emptyMessage(c, w, h, look, faces, "No data yet")
            return b
        }
        val pad = dp(16f)
        val labelH = dp(14f)
        val legendH = if (h > dp(120f)) dp(14f) else 0f
        val availH = h - 2 * pad - labelH - legendH - dp(6f)
        // cell + 0.45 cell gap per dot; columns: 2 bars per tool, 0.45 cell between bars, 1.6 cells between tools.
        val cellByH = availH / (10 + 9 * 0.45f)
        val unitsW = cols.size * (2 + 0.45f) + (cols.size - 1) * 1.6f
        val cell = min(cellByH, (w - 2 * pad) / unitsW)
        val gap = cell * 0.45f
        val gridW = unitsW * cell
        var x = (w - gridW) / 2f
        val top = pad + (availH - (10 * cell + 9 * gap)) / 2f
        val labelP = text(look, faces.display, labelH * if (look.font == LookFont.DOT) 0.85f else 0.72f, inks.fg)
            .apply { textAlign = Paint.Align.CENTER; if (look.font == LookFont.DOT) letterSpacing = 0.05f }
        withAlpha(c, isStale(snapshot, now)) {
            for ((tool, values) in cols) {
                val pairStart = x
                values.forEach { pct ->
                    val red = pct != null && isRed(pct, settings)
                    val box = RectF(x, top, x + cell, top + 10 * cell + 9 * gap)
                    drawMeterColumn(c, look.meter, box, cell, gap, pct, if (red) inks.red else inks.accent, inks.off)
                    x += cell + gap
                }
                val pairW = 2 * cell + gap
                c.drawText(matrixName(tool), pairStart + pairW / 2f, top + 10 * cell + 9 * gap + labelH * 1.1f, labelP)
                x = pairStart + pairW + cell * 1.6f
            }
            if (legendH > 0) {
                val legendP = text(look, faces.body, legendH * 0.68f, inks.muted).apply { textAlign = Paint.Align.CENTER }
                c.drawText("left 5h · right weekly", w / 2f, h - pad + legendH * 0.1f, legendP)
            }
        }
        return b
    }

    // ---- D: next reset pill ---------------------------------------------------------------

    fun pill(
        cfg: WidgetConfig.Pill, snapshot: Snapshot?, settings: Settings, now: Long, wDp: Float, hDp: Float,
        look: Look = resolveLook(settings.look),
    ): Bitmap {
        val faces = Faces(look)
        val inks = look.widget
        val w = max(1, dp(wDp).roundToInt())
        val h = max(1, dp(hDp).roundToInt())
        val (b, c) = canvas(w, h)
        glassRect(c, w, h, look)

        val picked: Pair<ToolUsage, ShownLimit?>? = snapshot?.let { s ->
            if (cfg.tool == null) {
                nextReset(s, settings, now)
            } else if (cfg.tool in settings.enabledTools) {
                s.usage(cfg.tool)?.let { t ->
                    t to t.limits.map { shown(it, now) }.filter { it.resetsAt != null }.minByOrNull { it.resetsAt!! }
                }
            } else null
        }
        val toolName = picked?.first?.tool?.shortName ?: cfg.tool?.shortName
        val big = picked?.second?.resetsAt?.let { formatCountdown(it - now) } ?: "–"
        val sub = when {
            snapshot == null -> "No data yet"
            cfg.tool != null && cfg.tool !in settings.enabledTools -> "${cfg.tool.shortName} is off"
            picked?.second != null -> "$toolName resets"
            toolName != null -> "$toolName: nothing due"
            else -> "Nothing due"
        }
        val pct = picked?.second?.usedPercent ?: picked?.first?.let { toolHighest(it, now) }

        val padX = dp(18f)
        val pctP = text(look, faces.display, min(h * 0.3f, dp(22f)), inks.fg).apply { textAlign = Paint.Align.RIGHT }
        val pctText = pct?.let { inks.percent(it.roundToInt(), isRed(it, settings)) }
        if (pct != null && isRed(pct, settings)) pctP.color = inks.red
        val pctW = pctText?.let { pctP.measureText(it) + dp(12f) } ?: 0f
        val textW = w - 2 * padX - pctW
        val bigP = text(look, faces.countdown, min(h * 0.38f, dp(32f)), inks.fg).apply { letterSpacing = -0.01f }
        shrinkToFit(bigP, big, textW)
        val subP = text(look, faces.countdownLabel, min(h * 0.2f, dp(17f)), inks.fg, alpha = 0.82f)
        shrinkToFit(subP, sub, textW, floorPx = dp(11f))
        val subText = ellipsize(sub, subP, textW)

        withAlpha(c, isStale(snapshot, now)) {
            val blockH = bigP.capHeight() + h * 0.1f + subP.lineHeight()
            val top = (h - blockH) / 2f
            c.drawText(big, padX, top + bigP.capHeight(), bigP)
            c.drawText(subText, padX, top + blockH - subP.descent(), subP)
            if (pctText != null) c.drawText(pctText, w - padX, h / 2f + pctP.capHeight() / 2f, pctP)
        }
        return b
    }

    // ---- helpers --------------------------------------------------------------------------

    private fun canvas(w: Int, h: Int): Pair<Bitmap, Canvas> {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        return b to Canvas(b)
    }

    private fun glassRect(c: Canvas, w: Int, h: Int, look: Look) {
        val r = dp(look.corners.toFloat())
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, fill(look.glass))
    }

    private fun glassCircle(c: Canvas, size: Int, look: Look) {
        c.drawCircle(size / 2f, size / 2f, size / 2f, fill(look.glass))
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }

    private fun text(look: Look, face: Typeface, sizePx: Float, color: Int, alpha: Float = 1f) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = face; textSize = sizePx; this.color = color
            if (alpha < 1f) this.alpha = (alpha * 255).roundToInt()
            if (look.shadow) setShadowLayer(dp(1.5f), 0f, dp(0.5f), if (look.widget.fg == -1) 0x99000000.toInt() else 0x99FFFFFF.toInt())
        }

    private fun Paint.lineHeight() = fontMetrics.let { it.descent - it.ascent }
    private fun Paint.capHeight(): Float = textSize * 0.72f
    private fun Paint.descent(): Float = fontMetrics.descent

    private fun drawCentered(c: Canvas, s: String, cx: Float, baseline: Float, p: Paint, maxW: Float) {
        val t = ellipsize(s, p, maxW)
        c.drawText(t, cx - p.measureText(t) / 2f, baseline, p)
    }

    private fun ellipsize(s: String, p: Paint, maxW: Float): String {
        if (p.measureText(s) <= maxW) return s
        var t = s
        while (t.isNotEmpty() && p.measureText("$t…") > maxW) t = t.dropLast(1)
        return "$t…"
    }

    private fun shrinkToFit(p: Paint, s: String, maxW: Float, floorPx: Float = 8f) {
        while (p.textSize * 0.92f >= floorPx && p.measureText(s) > maxW) p.textSize *= 0.92f
    }

    private fun emptyMessage(c: Canvas, w: Int, h: Int, look: Look, faces: Faces, message: String) {
        val p = text(look, faces.body, dp(13f), look.widget.muted)
        drawCentered(c, message, w / 2f, h / 2f + p.textSize * 0.35f, p, w - dp(24f))
    }

    private inline fun withAlpha(c: Canvas, dim: Boolean, block: () -> Unit) {
        val save = if (dim) c.saveLayerAlpha(null, 140) else c.save()
        block()
        c.restoreToCount(save)
    }

    private fun isStale(s: Snapshot?, now: Long) = s?.fetchedAt?.let { now - it > STALE_MS } ?: false

    private fun resetShort(s: ShownLimit, now: Long) = when {
        s.notStarted -> "not started"
        s.estimated -> "reset (est.)"
        else -> "resets ${formatCountdown(s.resetsAt!! - now)}"
    }

    private fun resetCompact(s: ShownLimit, now: Long) = when {
        s.notStarted -> "—"
        s.estimated -> "reset"
        else -> formatCountdown(s.resetsAt!! - now)
    }

    private fun matrixName(t: Tool) = when (t) {
        Tool.CLAUDE -> "CLA"
        Tool.CODEX -> "CDX"
        Tool.ANTIGRAVITY -> "AGY"
    }

    companion object {
        private const val STALE_MS = 15 * 60_000L
    }
}
