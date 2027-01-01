package app.agenttracker.widget

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import app.agenttracker.data.Tool
import app.agenttracker.data.fixtureText
import app.agenttracker.data.parseSnapshot
import app.agenttracker.logic.NOW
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
    }
}
