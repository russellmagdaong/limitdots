package app.agenttracker.net

import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Opens the helper's envelope: `{"v":1,"iv":"…","ct":"…"}` (base64url), AES-256-GCM with the 16-byte
 * tag appended to the ciphertext. Any problem (wrong key, tampering, malformed input) is just null.
 */
object SnapshotCrypto {
    private const val KEY_BYTES = 32
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun decrypt(envelope: String, key: String): String? = runCatching {
        val json = Json.parseToJsonElement(envelope).jsonObject
        if (json.getValue("v").jsonPrimitive.int != 1) return null
        val decoder = Base64.getUrlDecoder()
        val keyBytes = decoder.decode(key)
        val iv = decoder.decode(json.getValue("iv").jsonPrimitive.content)
        val ct = decoder.decode(json.getValue("ct").jsonPrimitive.content)
        if (keyBytes.size != KEY_BYTES || iv.size != IV_BYTES) return null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BITS, iv))
        String(cipher.doFinal(ct), Charsets.UTF_8)
    }.getOrNull()
}
