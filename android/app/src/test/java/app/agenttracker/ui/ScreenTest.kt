package app.agenttracker.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import app.agenttracker.data.UiState
import app.agenttracker.data.fixtureText
import app.agenttracker.data.parseSnapshot
import app.agenttracker.logic.NOW
import app.agenttracker.look.LookMode
import app.agenttracker.look.LookSettings
import app.agenttracker.look.ThemeId
import app.agenttracker.look.resolveLook
import app.agenttracker.settings.Settings
import app.agenttracker.ui.theme.AgentTrackerTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws the real screens in each theme. With `-Pwidget.dump=<dir>` it also saves them as PNGs. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenTest {
    private val snapshot = parseSnapshot(
        fixtureText().replace("\"usedPercent\": 8", "\"usedPercent\": 62").replace("\"usedPercent\": 2,", "\"usedPercent\": 41,"),
    )

    private fun render(name: String, look: LookSettings, content: @Composable () -> Unit): Bitmap {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent { AgentTrackerTheme(look) { content() } }
        shadowOf(Looper.getMainLooper()).idle()
        val v = activity.window.decorView
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b))
        System.getProperty("widget.dump")?.let { dir -> File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        activity.finish()
        return b
    }

    @Test
    @Config(qualifiers = "w400dp-h800dp-420dpi")
    fun mainScreenInEveryTheme() {
        for (theme in ThemeId.entries) for (mode in listOf(LookMode.LIGHT, LookMode.DARK)) {
            val look = LookSettings(theme, mode)
            val b = render("app-$theme-$mode", look) { MainScreen(UiState(snapshot, null, NOW), Settings(redAt = 60), NOW, false, {}, {}) }
            if (theme != ThemeId.ANDROID) assertEquals(resolveLook(look).page, b.getPixel(4, b.height / 2))
        }
    }

    @Test
    @Config(qualifiers = "w400dp-h1900dp-420dpi")
    fun settingsScreenDraws() {
        for (look in listOf(LookSettings(), LookSettings(ThemeId.ONE_UI, LookMode.LIGHT, accent = 0xFFE75A9C.toInt()))) {
            val b = render("settings-${look.theme}", look) {
                SettingsScreen(Settings(look = look), UiState(snapshot, null, NOW), NOW, {}, { true }, {})
            }
            assertEquals(resolveLook(look).page, b.getPixel(4, b.height / 2))
        }
    }
}
