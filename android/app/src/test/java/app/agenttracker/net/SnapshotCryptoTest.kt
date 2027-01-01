package app.agenttracker.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SnapshotCryptoTest {
    // Produced by the helper's crypto.test.js "fixed vector" test: key = 32 bytes of 0x07, iv = 12 bytes of 0x09.
    private val key = "BwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwc"
    private val envelope = """{"v":1,"iv":"CQkJCQkJCQkJCQkJ","ct":"XKfs8dKcrkOaQLxXlIbH_alwyH5NXWSGU3wEHu7mLA9d"}"""

    @Test
    fun decryptsWhatTheHelperEncrypted() = assertEquals("""{"hello":"world"}""", SnapshotCrypto.decrypt(envelope, key))

    @Test
    fun wrongKeyIsRefused() = assertNull(SnapshotCrypto.decrypt(envelope, "CAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAg"))

    @Test
    fun tamperedCiphertextIsRefused() =
        assertNull(SnapshotCrypto.decrypt(envelope.replace("\"XKfs", "\"YKfs"), key))

    @Test
    fun wrongVersionIsRefused() = assertNull(SnapshotCrypto.decrypt(envelope.replace("\"v\":1", "\"v\":2"), key))

    @Test
    fun garbageIsRefused() {
        assertNull(SnapshotCrypto.decrypt("not json", key))
        assertNull(SnapshotCrypto.decrypt("{}", key))
        assertNull(SnapshotCrypto.decrypt("""{"v":1,"iv":"AA","ct":"AA"}""", key))
    }

    @Test
    fun aKeyOfTheWrongLengthIsRefused() = assertNull(SnapshotCrypto.decrypt(envelope, "AAAA"))
}
