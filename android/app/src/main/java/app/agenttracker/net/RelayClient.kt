package app.agenttracker.net

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface FetchResult {
    data class Ok(val body: String) : FetchResult
    data object Unauthorized : FetchResult
    data object NotFound : FetchResult
    data class Unreachable(val reason: String) : FetchResult
}

/** Reads the encrypted snapshot file from the private GitHub data repo with a read-only token. */
class RelayClient(http: OkHttpClient, private val baseUrl: String = "https://api.github.com") {
    private val http = http.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun fetch(repo: String, token: String): FetchResult = withContext(Dispatchers.IO) {
        if (!REPO.matches(repo) || repo.split('/').any { it == "." || it == ".." }) {
            return@withContext FetchResult.Unreachable("bad repo name")
        }
        val request = runCatching {
            val url = baseUrl.toHttpUrl().newBuilder()
                .addPathSegments("repos/$repo/contents/snapshot.json")
                .addQueryParameter("ref", "data")
                .build()
            Request.Builder().url(url)
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/vnd.github.raw+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .build()
        }.getOrElse { return@withContext FetchResult.Unreachable("bad address") }
        try {
            http.newCall(request).execute().use { res ->
                val rateLimited = res.code == 429 || (res.code == 403 && res.header("x-ratelimit-remaining") == "0")
                when {
                    rateLimited -> FetchResult.Unreachable("rate limited")
                    res.code == 401 || res.code == 403 -> FetchResult.Unauthorized
                    res.code == 404 -> FetchResult.NotFound
                    res.isSuccessful -> FetchResult.Ok(res.body.string())
                    else -> FetchResult.Unreachable("HTTP ${res.code}")
                }
            }
        } catch (e: IOException) {
            FetchResult.Unreachable(e.message ?: e.javaClass.simpleName)
        }
    }

    companion object {
        /** owner/name: letters, digits, dot, dash, underscore. */
        val REPO = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
    }
}
