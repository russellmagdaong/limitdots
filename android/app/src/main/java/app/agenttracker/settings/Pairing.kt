package app.agenttracker.settings

import app.agenttracker.net.RelayClient
import java.net.URI
import java.net.URLDecoder
import java.util.Base64

/** What the phone needs to read the relay: the repo, a read-only GitHub token and the AES key. */
data class Pairing(val repo: String, val token: String, val key: String)

/**
 * Reads `agenttracker://pair?repo=<owner/name>&token=<read-only token>&key=<base64url key>`, or null.
 */
fun parsePairingLink(text: String): Pairing? {
    val uri = runCatching { URI(text.trim()) }.getOrNull() ?: return null
    if (uri.scheme != "agenttracker" || uri.host != "pair") return null
    val params = uri.rawQuery.orEmpty().split('&').mapNotNull { part ->
        val i = part.indexOf('=')
        if (i <= 0) null else part.substring(0, i) to URLDecoder.decode(part.substring(i + 1), Charsets.UTF_8)
    }.toMap()
    val repo = params["repo"]?.takeIf { RelayClient.REPO.matches(it) && it.split('/').none { p -> p == "." || p == ".." } } ?: return null
    val token = params["token"]?.takeIf { it.isNotBlank() } ?: return null
    val key = params["key"]?.takeIf { runCatching { Base64.getUrlDecoder().decode(it).size == 32 }.getOrDefault(false) } ?: return null
    return Pairing(repo, token, key)
}
