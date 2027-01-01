package app.agenttracker.widget

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import app.agenttracker.data.Tool
import app.agenttracker.data.fixtureText
import app.agenttracker.data.parseSnapshot
import app.agenttracker.logic.NOW
import app.agenttracker.look.LookFont
import app.agenttracker.look.LookSettings
import app.agenttracker.look.Meter
import app.agenttracker.look.ThemeId
import app.agenttracker.look.resolveLook
import app.agenttracker.render.DotColors
import app.agenttracker.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetArtTest {
    private val art = WidgetArt(ApplicationProvider.getApplicationContext(), density = 2f)
    private val snapshot = parseSnapshot(fixtureText())

    private fun Bitmap.hasInk() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
        .any { Color.alpha(it) == 255 && it != Color.BLACK }

    private fun Bitmap.count(color: Int) = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }.count { it == color }

    @Test
    fun bundledFontsLoad() = assertTrue(art.usesBundledFonts)

    @Test
    fun ringDrawsAtRequestedSize() {
        val b = art.ring(WidgetConfig.Ring(Tool.CLAUDE, null), snapshot, Settings(), NOW, 160f, 160f)
        assertEquals(320, b.width)
        assertEquals(320, b.height)
        assertTrue(b.hasInk())
    }

    @Test
    fun ringTurnsRedPastThreshold() {
        val b = art.ring(WidgetConfig.Ring(Tool.CLAUDE, "claude.session"), snapshot, Settings(redAt = 5), NOW, 160f, 160f)
        assertTrue(b.count(DotColors.RED) > 0)
        val calm = art.ring(WidgetConfig.Ring(Tool.CLAUDE, "claude.session"), snapshot, Settings(), NOW, 160f, 160f)
        assertEquals(0, calm.count(DotColors.RED))
    }

    @Test
    fun othersDraw() {
        assertTrue(art.stack(WidgetConfig.Stack(Tool.entries.toSet()), snapshot, Settings(), NOW, 320f, 160f).hasInk())
        assertTrue(art.matrix(snapshot, Settings(), NOW, 160f, 160f).hasInk())
        assertTrue(art.pill(WidgetConfig.Pill(null), snapshot, Settings(), NOW, 160f, 80f).hasInk())
    }

    @Test
    fun backgroundsAreNeutralGlass() {
        // Like Nothing's own widgets — a dark, translucent, colourless tint that lets the
        // wallpaper's colour through darkened (measured ≈ 70–80% darkening on a Nothing phone).
        fun assertNeutral(b: Bitmap, x: Int, y: Int) {
            val p = b.getPixel(x, y)
            assertTrue("pixel ${Integer.toHexString(p)} should be translucent", Color.alpha(p) in 150..220)
            assertTrue("pixel ${Integer.toHexString(p)} should be grey", Color.red(p) == Color.green(p) && Color.green(p) == Color.blue(p))
            assertTrue("pixel ${Integer.toHexString(p)} should be dark", Color.red(p) < 40)
        }
        val ring = art.ring(WidgetConfig.Ring(Tool.CLAUDE, null), snapshot, Settings(), NOW, 160f, 160f)
        assertNeutral(ring, 160, 40)
        val pill = art.pill(WidgetConfig.Pill(null), snapshot, Settings(), NOW, 160f, 80f)
        assertNeutral(pill, 30, 150)
        val matrix = art.matrix(snapshot, Settings(), NOW, 160f, 160f)
        assertNeutral(matrix, 20, 160)
        val stack = art.stack(WidgetConfig.Stack(Tool.entries.toSet()), snapshot, Settings(), NOW, 320f, 160f)
        assertNeutral(stack, 600, 300)
    }

    @Test
    fun noDataStillDraws() {
        assertTrue(art.ring(WidgetConfig.Ring(Tool.CODEX, null), null, Settings(), NOW, 160f, 160f).hasInk())
        assertTrue(art.pill(WidgetConfig.Pill(Tool.CODEX), null, Settings(), NOW, 160f, 80f).hasInk())
        assertTrue(art.stack(WidgetConfig.Stack(setOf(Tool.CODEX)), null, Settings(), NOW, 320f, 160f).hasInk())
        assertTrue(art.matrix(null, Settings(), NOW, 160f, 160f).hasInk())
    }

    @Test
    fun everyThemeDrawsWithEveryMeterAndFont() {
        for (theme in ThemeId.entries) for (meter in Meter.entries) for (font in LookFont.entries) {
            val look = resolveLook(LookSettings(theme, meter = meter, font = font))
            val s = Settings(redAt = 5)
            val at = "$theme $meter $font"
            val ring = art.ring(WidgetConfig.Ring(Tool.CLAUDE, "claude.session"), snapshot, s, NOW, 160f, 160f, look)
            assertTrue(at, ring.count(look.widget.red) > 0)
            val stack = art.stack(WidgetConfig.Stack(Tool.entries.toSet()), snapshot, s, NOW, 320f, 160f, look)
            assertTrue(at, stack.count(look.widget.red) > 0)
            assertTrue(at, art.matrix(snapshot, s, NOW, 160f, 160f, look).count(look.widget.red) > 0)
            assertTrue(at, art.pill(WidgetConfig.Pill(Tool.CLAUDE), snapshot, s, NOW, 160f, 80f, look).count(look.widget.red) > 0)
        }
    }

    @Test
    fun cornersAndSeeThroughApply() {
        fun pill(look: LookSettings) = art.pill(WidgetConfig.Pill(null), null, Settings(), NOW, 160f, 80f, resolveLook(look))
        assertEquals(255, Color.alpha(pill(LookSettings(corners = 0, seeThrough = 0)).getPixel(0, 0)))
        assertEquals(0, Color.alpha(pill(LookSettings(corners = 30, seeThrough = 0)).getPixel(0, 0)))
        assertEquals(0, Color.alpha(pill(LookSettings(corners = 0, seeThrough = 100)).getPixel(0, 0)))
    }
}
