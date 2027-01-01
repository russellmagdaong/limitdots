package app.agenttracker.ui

import app.agenttracker.data.ConnectionProblem
import app.agenttracker.data.OrcaState
import app.agenttracker.data.Snapshot
import app.agenttracker.data.UiState
import org.junit.Assert.assertEquals
import org.junit.Test

class ConnectionLineTest {
    private val now = 1_795_977_033_254L
    private val min = 60_000L
    private fun snap(orca: OrcaState, fetchedAgo: Long) = Snapshot(now - fetchedAgo, now, orca, null, emptyList())

    @Test
    fun connected() = assertEquals("PC connected · updated 2m ago",
        connectionText(UiState(snap(OrcaState.OK, 2 * min), null, now), now))

    @Test
    fun orcaNotRunning() = assertEquals("Orca isn't running on your PC · updated 3h ago",
        connectionText(UiState(snap(OrcaState.NOT_RUNNING, 180 * min), null, now), now))

    @Test
    fun orcaError() = assertEquals("Orca reported an error · updated 3h ago",
        connectionText(UiState(snap(OrcaState.ERROR, 180 * min), null, now), now))

    @Test
    fun unreachable() = assertEquals("Can't connect · updated 3h ago",
        connectionText(UiState(snap(OrcaState.OK, 180 * min), ConnectionProblem.UNREACHABLE, now), now))

    @Test
    fun pcOffline() = assertEquals("Your PC isn't reporting · updated 3h ago",
        connectionText(UiState(snap(OrcaState.OK, 180 * min), ConnectionProblem.PC_OFFLINE, now), now))

    @Test
    fun unauthorized() = assertEquals("Can't read your PC's data — pair again in settings",
        connectionText(UiState(snap(OrcaState.OK, 180 * min), ConnectionProblem.UNAUTHORIZED, now), now))

    @Test
    fun notFound() = assertEquals("No data from your PC yet — is the helper running?",
        connectionText(UiState(null, ConnectionProblem.NOT_FOUND, now), now))

    @Test
    fun firstCheckInProgress() = assertEquals("Checking your PC…",
        connectionText(UiState(null, null, null), now))

    @Test
    fun notSetUp() = assertEquals("Not set up — add your PC in settings",
        connectionText(UiState(null, ConnectionProblem.NOT_SET_UP, now), now))
}
