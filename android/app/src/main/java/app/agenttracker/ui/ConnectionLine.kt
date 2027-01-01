package app.agenttracker.ui

import app.agenttracker.data.ConnectionProblem
import app.agenttracker.data.OrcaState
import app.agenttracker.data.UiState
import app.agenttracker.logic.formatAge

/** The one-line connection status shown under "LIMITS" and in settings. */
fun connectionText(state: UiState, now: Long): String {
    val age = formatAge(state.snapshot?.fetchedAt, now)
    return when (state.problem) {
        ConnectionProblem.NOT_SET_UP -> "Not set up — add your PC in settings"
        ConnectionProblem.UNAUTHORIZED -> "Can't read your PC's data — pair again in settings"
        ConnectionProblem.NOT_FOUND -> "No data from your PC yet — is the helper running?"
        ConnectionProblem.PC_OFFLINE -> "Your PC isn't reporting · updated $age"
        ConnectionProblem.UNREACHABLE -> "Can't connect · updated $age"
        null -> if (state.snapshot == null) "Checking your PC…" else when (state.snapshot.orca) {
            OrcaState.NOT_RUNNING -> "Orca isn't running on your PC · updated $age"
            OrcaState.ERROR -> "Orca reported an error · updated $age"
            else -> "PC connected · updated $age"
        }
    }
}

/** True only when the PC's data is fresh and Orca answered. */
fun isConnected(state: UiState): Boolean = state.problem == null && state.snapshot?.orca == OrcaState.OK
