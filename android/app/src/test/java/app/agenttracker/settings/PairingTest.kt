package app.agenttracker.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PairingTest {
    private val key = "BwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwc"
    private val good = "agenttracker://pair?repo=me%2Flimitdots-data&token=github_pat_abc_DEF123&key=$key"

    @Test
    fun validLink() {
        val expected = Pairing("me/limitdots-data", "github_pat_abc_DEF123", key)
        assertEquals(expected, parsePairingLink(good))
        assertEquals(expected, parsePairingLink("  $good\n"))
    }

    @Test
    fun rejectsWrongScheme() = assertNull(parsePairingLink(good.replace("agenttracker://", "https://")))

    @Test
    fun rejectsMissingParts() {
        assertNull(parsePairingLink("agenttracker://pair?token=t&key=$key"))
        assertNull(parsePairingLink("agenttracker://pair?repo=me%2Fdata&key=$key"))
        assertNull(parsePairingLink("agenttracker://pair?repo=me%2Fdata&token=t"))
        assertNull(parsePairingLink("agenttracker://pair?repo=me%2Fdata&token=&key=$key"))
    }

    @Test
    fun rejectsABadRepoName() {
        assertNull(parsePairingLink(good.replace("me%2Flimitdots-data", "just-a-name")))
        assertNull(parsePairingLink(good.replace("me%2Flimitdots-data", "me%2Fdata%2Fextra")))
        assertNull(parsePairingLink(good.replace("me%2Flimitdots-data", "me%2F..%2Fx")))
    }

    @Test
    fun rejectsAKeyThatIsNot32Bytes() = assertNull(parsePairingLink(good.replace(key, "c2hvcnQ")))

    @Test
    fun rejectsALinkWithAUrlInsteadOfARepo() =
        assertNull(parsePairingLink("agenttracker://pair?url=http%3A%2F%2F192.0.2.1%3A47821&token=abc_DEF-123"))

    @Test
    fun rejectsNonsense() = assertNull(parsePairingLink("hello"))
}
