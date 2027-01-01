package app.agenttracker.settings

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import app.agenttracker.look.LookFont
import app.agenttracker.look.LookMode
import app.agenttracker.look.LookSettings
import app.agenttracker.look.Meter
import app.agenttracker.look.ThemeId
import org.junit.Assert.assertEquals
import org.junit.Test

class LookStorageTest {
    @Test
    fun newInstallStartsOnThePhonesTheme() =
        assertEquals(LookSettings(ThemeId.ONE_UI, LookMode.PHONE), settingsFrom(mutablePreferencesOf(), ThemeId.ONE_UI).look)

    @Test
    fun newInstallKeepsItsThemeAfterTheFirstSave() {
        val p = mutablePreferencesOf()
        writeSettings(p, settingsFrom(p, ThemeId.ONE_UI).copy(dataRepo = "me/limits"))
        assertEquals(LookSettings(ThemeId.ONE_UI, LookMode.PHONE), settingsFrom(p, ThemeId.ONE_UI).look)
    }

    @Test
    fun installFromBeforeThemesKeepsDots() {
        val p = mutablePreferencesOf(stringPreferencesKey("data_repo") to "me/limits")
        assertEquals(LookSettings(ThemeId.DOTS, LookMode.DARK), settingsFrom(p, ThemeId.ONE_UI).look)
    }

    @Test
    fun everyChoiceSurvivesSavingAndResetClearsIt() {
        val p = mutablePreferencesOf()
        val s = Settings(look = LookSettings(ThemeId.HYPER_OS, LookMode.LIGHT, -1, 0xFF112233.toInt(), 40, 8, Meter.LINE, LookFont.SERIF))
        writeSettings(p, s)
        assertEquals(s, settingsFrom(p, ThemeId.ANDROID))
        val reset = s.copy(look = s.look.withTheme(ThemeId.HYPER_OS))
        writeSettings(p, reset)
        assertEquals(reset, settingsFrom(p, ThemeId.ANDROID))
    }

    @Test
    fun unknownNamesFallBack() {
        val p = mutablePreferencesOf(stringPreferencesKey("look_theme") to "GONE", stringPreferencesKey("look_meter") to "GONE", intPreferencesKey("red_at") to 70)
        assertEquals(LookSettings(), settingsFrom(p, ThemeId.ONE_UI).look)
    }
}
