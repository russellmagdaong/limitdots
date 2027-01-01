package app.agenttracker.notify

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ChannelsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val nm get() = app.getSystemService(NotificationManager::class.java)

    @Test
    fun liveChannelRanksAboveLowButIsSilent() {
        Channels.create(app)
        val live = nm.getNotificationChannel(Channels.LIVE)!!
        // One step above LOW so the icon isn't pushed into the status-bar overflow.
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, live.importance)
        assertNull(live.sound)
        assertFalse(live.shouldVibrate())
    }

    @Test
    fun oldLowLiveChannelIsRemoved() {
        nm.createNotificationChannel(NotificationChannel("usage_live", "old", NotificationManager.IMPORTANCE_LOW))
        Channels.create(app)
        assertNull(nm.getNotificationChannel("usage_live"))
    }

    @Test
    fun quietChannelStaysMin() {
        Channels.create(app)
        assertEquals(NotificationManager.IMPORTANCE_MIN, nm.getNotificationChannel(Channels.QUIET)!!.importance)
    }
}
