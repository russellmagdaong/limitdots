package app.agenttracker.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import app.agenttracker.data.Tool
import app.agenttracker.data.fixtureText
import app.agenttracker.data.parseSnapshot
import app.agenttracker.logic.NOW
import app.agenttracker.look.LookMode
import app.agenttracker.look.LookSettings
import app.agenttracker.look.SystemLook
import app.agenttracker.look.ThemeId
import app.agenttracker.look.Tones
import app.agenttracker.look.resolveLook
import app.agenttracker.settings.Settings
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Writes widget PNGs for eyeballing when -Dwidget.dump=<dir> is set; skipped otherwise. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetPreviewDump {
    @Test
    fun dump() {
        val dir = System.getProperty("widget.dump")
        assumeTrue(dir != null)
        val art = WidgetArt(ApplicationProvider.getApplicationContext(), density = 2.625f)
        val raw = fixtureText()
            .replace("\"usedPercent\": 8", "\"usedPercent\": 62")
            .replace("\"usedPercent\": 2,", "\"usedPercent\": 41,")
        val s = parseSnapshot(raw.replaceFirst("\"usedPercent\": 0", "\"usedPercent\": 18"))
        val settings = Settings()
        fun save(name: String, b: Bitmap) = File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        save("a-ring", art.ring(WidgetConfig.Ring(Tool.CLAUDE, null), s, settings, NOW, 160f, 160f))
        save("a-ring-red", art.ring(WidgetConfig.Ring(Tool.CLAUDE, null), s, settings.copy(redAt = 60), NOW, 160f, 160f))
        save("b-stack", art.stack(WidgetConfig.Stack(Tool.entries.toSet()), s, settings, NOW, 320f, 200f))
        save("c-matrix", art.matrix(s, settings, NOW, 160f, 160f))
        save("d-pill", art.pill(WidgetConfig.Pill(null), s, settings, NOW, 180f, 80f))
    
        // Every theme, on a plain color standing in for the wallpaper.
        val wallpapers = mapOf("dusk" to 0xFF8A4B48.toInt(), "sea" to 0xFF5D9BB3.toInt())
        val warm = SystemLook(
            light = Tones(0xFFFBE7DF.toInt(), 0xFF8F4C38.toInt(), 0xFFFFF8F6.toInt(), 0xFFFBE7DF.toInt()),
            dark = Tones(0xFF3B2822.toInt(), 0xFFFFB59F.toInt(), 0xFF1A110F.toInt(), 0xFF322520.toInt()),
        )
        val cool = SystemLook(
            light = Tones(0xFFDCF0F8.toInt(), 0xFF0F6681.toInt(), 0xFFF5FAFD.toInt(), 0xFFDFEFF6.toInt()),
            dark = Tones(0xFF173641.toInt(), 0xFF8AD0EE.toInt(), 0xFF0F1416.toInt(), 0xFF1B2A31.toInt()),
        )
        for (theme in ThemeId.entries) for (mode in listOf(LookMode.LIGHT, LookMode.DARK)) {
            val (name, color) = if (mode == LookMode.DARK) "dusk" to wallpapers.getValue("dusk") else "sea" to wallpapers.getValue("sea")
            val sys = (if (name == "dusk") warm else cool).copy(wallpaper = color)
            val look = resolveLook(LookSettings(theme, mode), sys)
            val red = settings.copy(redAt = 60)
            val sheet = Bitmap.createBitmap(945, 1218, Bitmap.Config.ARGB_8888)
            val c = Canvas(sheet).apply { drawColor(color) }
            c.drawBitmap(art.stack(WidgetConfig.Stack(Tool.entries.toSet()), s, red, NOW, 328f, 190f, look), 42f, 42f, null)
            c.drawBitmap(art.ring(WidgetConfig.Ring(Tool.CLAUDE, "claude.weekly"), s, red, NOW, 158f, 158f, look), 42f, 567f, null)
            c.drawBitmap(art.matrix(s, red, NOW, 158f, 158f, look), 488f, 567f, null)
            c.drawBitmap(art.pill(WidgetConfig.Pill(null), s, red, NOW, 328f, 64f, look), 42f, 1008f, null)
            save("theme-${theme.name}-${mode.name}", sheet)
        }
    }
}
