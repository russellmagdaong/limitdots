package app.agenttracker.settings

/**
 * The two secrets from the pairing link, kept together in the one encrypted slot of [TokenStore].
 * Neither a GitHub token nor a base64url key contains a dot, so the last dot is a safe separator.
 */
data class RelayCredentials(val token: String, val key: String) {
    fun encode(): String = "$token.$key"

    companion object {
        fun decode(stored: String?): RelayCredentials? {
            val s = stored ?: return null
            val i = s.lastIndexOf('.')
            if (i <= 0 || i == s.length - 1) return null
            return RelayCredentials(s.substring(0, i), s.substring(i + 1))
        }
    }
}
