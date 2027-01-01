package app.agenttracker.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RelayCredentialsTest {
    @Test
    fun roundTrips() {
        val c = RelayCredentials("github_pat_ab_CD", "key-_123")
        assertEquals(c, RelayCredentials.decode(c.encode()))
    }

    @Test
    fun anOldStyleHelperTokenIsNotCredentials() {
        assertNull(RelayCredentials.decode("x".repeat(43)))
    }

    @Test
    fun emptyOrMissingIsNull() {
        assertNull(RelayCredentials.decode(null))
        assertNull(RelayCredentials.decode(""))
        assertNull(RelayCredentials.decode(".key"))
        assertNull(RelayCredentials.decode("token."))
    }
}
