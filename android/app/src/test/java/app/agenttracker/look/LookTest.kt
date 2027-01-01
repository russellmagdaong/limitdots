package app.agenttracker.look

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTest {
    private val white = -1
    private val black = 0xFF000000.toInt()
    private val wallpapers = listOf(null, white, black, 0xFF8A4B48.toInt(), 0xFF5D9BB3.toInt(), 0xFF808080.toInt(), RED)

    private fun behind(s: LookSettings, sys: SystemLook, l: Look): Int {
        val bg = l.glass or (0xFF shl 24)
        return mix(bg, sys.wallpaper ?: bg, (s.seeThrough ?: s.theme.seeThrough) / 100f)
    }

    @Test
    fun defaultIsTheOriginalLookOnEveryWallpaper() {
        for (w in wallpapers) {
            val l = resolveLook(LookSettings(), SystemLook(night = false, wallpaper = w))
            assertEquals(0xB8000000.toInt(), l.glass)
            assertEquals(Inks(0xFFF4EFE9.toInt(), 0xFFA3958D.toInt(), 0x29F4EFE9, 0xFFF4EFE9.toInt(), 0xFFE0262C.toInt(), false), l.widget)
            assertEquals(0xFFF2ECE8.toInt(), l.app.fg)
            assertEquals(0xFFD4A666.toInt(), l.plan)
            assertEquals(0x1FF2ECE8, l.line)
            assertEquals(black, l.page)
            assertEquals(26, l.corners)
        }
    }

    @Test
    fun everyThemeStaysReadable() {
        for (t in ThemeId.entries) for (m in listOf(LookMode.LIGHT, LookMode.DARK)) for (w in wallpapers) for (see in listOf(null, 0, 50, 100)) {
            val s = LookSettings(t, m, seeThrough = see)
            if (s == LookSettings()) continue // pinned to its original colors
            val sys = SystemLook(wallpaper = w)
            val l = resolveLook(s, sys)
            for ((inks, on) in listOf(l.widget to behind(s, sys, l), l.app to l.card)) {
                val at = "$t $m wallpaper=${w?.let(Integer::toHexString)} see=$see"
                assertTrue("$at text", contrast(inks.fg, on) >= 4.3)
                assertTrue("$at muted", contrast(inks.muted, on) >= 4.0)
                assertTrue("$at accent", contrast(inks.accent, on) >= 2.6)
                assertTrue("$at red", contrast(inks.red, on) >= 2.9)
            }
        }
    }

    @Test
    fun accentSameAsBackgroundStillShows() {
        for (c in wallpapers.filterNotNull()) {
            val l = resolveLook(LookSettings(ThemeId.ONE_UI, accent = c, background = c, seeThrough = 0))
            assertTrue(contrast(l.widget.accent, c) >= 2.6)
            assertTrue(contrast(l.onAction, l.action) >= 4.5)
        }
    }

    @Test
    fun redAccentAddsAMark() {
        val l = resolveLook(LookSettings(ThemeId.ONE_UI, accent = 0xFFD03020.toInt()))
        assertEquals("! 86%", l.widget.percent(86, red = true))
        assertEquals("41%", l.widget.percent(41, red = false))
        val blue = resolveLook(LookSettings(ThemeId.ONE_UI))
        assertEquals("86%", blue.widget.percent(86, red = true))
        assertFalse(isReddish(0xFFF2B90C.toInt()))
        assertFalse(isReddish(0xFF808080.toInt()))
    }

    @Test
    fun androidThemeUsesWallpaperTones() {
        val sys = SystemLook(night = false, light = Tones(0xFFDCF0F8.toInt(), 0xFF0F6681.toInt(), white, white))
        val l = resolveLook(LookSettings(ThemeId.ANDROID, LookMode.PHONE), sys)
        assertFalse(l.dark)
        assertEquals(0xFFDCF0F8.toInt(), l.glass)
        assertEquals(0xFF0F6681.toInt(), l.widget.accent)
    }

    @Test
    fun changesSitOnTopAndResetDropsThem() {
        val s = LookSettings(ThemeId.ONE_UI, LookMode.LIGHT, accent = black, background = white, seeThrough = 100, corners = 99, meter = Meter.DOTS, font = LookFont.SERIF)
        val l = resolveLook(s)
        assertEquals(0, l.glass ushr 24)
        assertEquals(MAX_CORNERS, l.corners)
        assertEquals(Meter.DOTS, l.meter)
        assertEquals(LookFont.SERIF, l.font)
        assertTrue(s.isChanged)
        val reset = s.withTheme(s.theme)
        assertEquals(LookSettings(ThemeId.ONE_UI, LookMode.LIGHT), reset)
        assertFalse(reset.isChanged)
        assertNotEquals(l, resolveLook(reset))
    }

    @Test
    fun brandPicksTheFirstTheme() {
        assertEquals(ThemeId.ONE_UI, themeForBrand("samsung", "samsung"))
        assertEquals(ThemeId.DOTS, themeForBrand("Nothing", "Nothing"))
        assertEquals(ThemeId.HYPER_OS, themeForBrand("Xiaomi", "POCO"))
        assertEquals(ThemeId.COLOR_OS, themeForBrand("OnePlus", "OnePlus"))
        assertEquals(ThemeId.COLOR_OS, themeForBrand("realme", "realme"))
        assertEquals(ThemeId.ANDROID, themeForBrand("Google", "google"))
        assertEquals(ThemeId.ANDROID, themeForBrand("vivo", "vivo"))
        assertEquals(ThemeId.ANDROID, themeForBrand(null, null))
    }
}
