package app.agenttracker.service

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import app.agenttracker.data.Tool
import app.agenttracker.data.UiState
import app.agenttracker.logic.HOUR
import app.agenttracker.logic.NOW
import app.agenttracker.logic.RunMode
import app.agenttracker.logic.limit
import app.agenttracker.logic.snapshot
import app.agenttracker.logic.usage
import app.agenttracker.notify.Channels
import app.agenttracker.notify.QUIET_NOTIFICATION_ID
import app.agenttracker.notify.USAGE_NOTIFICATION_ID
import app.agenttracker.settings.Settings
import app.agenttracker.settings.StatusIconMode
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class)
class RunModeControllerTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val nm get() = app.getSystemService(NotificationManager::class.java)
    private var settings = Settings()
    private var quietWork = false
    private lateinit var controller: RunModeController

    private val low = UiState(snapshot(usage(Tool.CLAUDE, limit(Tool.CLAUDE, "claude.session", 10.0, NOW + HOUR))), null, NOW)

    @Before fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Channels.create(app)
        UsageService.isForeground = false
        controller = RunModeController(app, settings = { settings }, clock = { NOW },
            startQuietWork = { quietWork = true }, stopQuietWork = { quietWork = false })
    }

    @After fun tearDown() { UsageService.isForeground = false }

    @Test
    fun ringStartsServiceAndUsesForegroundId() = runTest {
        controller.apply(low)
        assertEquals(UsageService::class.java.name, shadowOf(app).nextStartedService.component!!.className)
        assertNotNull(shadowOf(nm).getNotification(USAGE_NOTIFICATION_ID))
        assertNull(shadowOf(nm).getNotification(QUIET_NOTIFICATION_ID))
        assertEquals(RunMode.FOREGROUND, controller.current)
    }

    @Test
    fun hiddenBelowThresholdUsesSeparateQuietNotification() = runTest {
        controller.apply(low)
        settings = Settings(statusIcon = StatusIconMode.HIDDEN)
        controller.apply(low)
        val quiet = shadowOf(nm).getNotification(QUIET_NOTIFICATION_ID)
        assertNotNull(quiet)
        assertEquals(Channels.QUIET, quiet!!.channelId)
        assertNull(shadowOf(nm).getNotification(USAGE_NOTIFICATION_ID))
        assertEquals(true, quietWork)
    }

    @Test
    fun doesNotStopServiceBeforeItIsForeground() = runTest {
        controller.apply(low) // service start requested, not yet foreground
        settings = Settings(statusIcon = StatusIconMode.HIDDEN)
        controller.apply(low)
        assertNull(shadowOf(app).nextStoppedService)
    }

    @Test
    fun stopsServiceOnceForeground() = runTest {
        controller.apply(low)
        UsageService.isForeground = true
        settings = Settings(statusIcon = StatusIconMode.HIDDEN)
        controller.apply(low)
        assertEquals(UsageService::class.java.name, shadowOf(app).nextStoppedService.component!!.className)
    }

    @Test
    fun backToForegroundRemovesQuietNotification() = runTest {
        settings = Settings(statusIcon = StatusIconMode.HIDDEN)
        controller.apply(low)
        settings = Settings()
        controller.apply(low)
        assertNull(shadowOf(nm).getNotification(QUIET_NOTIFICATION_ID))
        assertEquals(false, quietWork)
    }
}
