package app.agenttracker.data

import android.util.Log
import app.agenttracker.net.FetchResult
import app.agenttracker.net.RelayClient
import app.agenttracker.net.SnapshotCrypto
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Where to read the snapshot and how to open it, as paired from the PC. */
data class RelaySource(val repo: String, val token: String, val key: String)

/**
 * NOT_SET_UP: never paired. UNREACHABLE: couldn't get to GitHub. UNAUTHORIZED: GitHub refused the token or
 * the key doesn't open the data. NOT_FOUND: no snapshot has been uploaded. PC_OFFLINE: the data is there but
 * the PC stopped refreshing it.
 */
enum class ConnectionProblem { NOT_SET_UP, UNREACHABLE, UNAUTHORIZED, NOT_FOUND, PC_OFFLINE }

/** The helper re-publishes at least every 5 minutes; allow a couple of missed beats before calling the PC offline. */
const val PC_SILENT_AFTER_MS = 12 * 60_000L

data class UiState(val snapshot: Snapshot?, val problem: ConnectionProblem?, val lastAttemptAt: Long?)

/**
 * Fetches the encrypted snapshot from the GitHub relay, decrypts it, and keeps the last good snapshot (also on disk, so it survives
 * restarts and the PC being off). Never throws from [refresh].
 */
class LimitsRepository(
    private val client: RelayClient,
    private val source: suspend () -> RelaySource?,
    private val cacheFile: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var inFlight: Deferred<UiState>? = null
    private val listeners = CopyOnWriteArrayList<suspend (UiState) -> Unit>()

    private val _state = MutableStateFlow(UiState(loadCache(), problem = null, lastAttemptAt = null))
    val state: StateFlow<UiState> = _state.asStateFlow()

    fun addListener(l: suspend (UiState) -> Unit) {
        listeners += l
    }

    suspend fun refresh(): UiState {
        val job = mutex.withLock {
            inFlight?.takeIf { it.isActive } ?: scope.async { doRefresh() }.also { inFlight = it }
        }
        return job.await()
    }

    private suspend fun doRefresh(): UiState {
        val now = clock()
        val previous = _state.value.snapshot
        val src = runCatching { source() }.getOrNull()
        val next = if (src == null) {
            UiState(previous, ConnectionProblem.NOT_SET_UP, now)
        } else when (val r = client.fetch(src.repo, src.token)) {
            is FetchResult.Ok -> {
                val plain = SnapshotCrypto.decrypt(r.body, src.key)
                if (plain == null) {
                    UiState(previous, ConnectionProblem.UNAUTHORIZED, now)
                } else {
                    val parsed = runCatching { parseSnapshot(plain) }.getOrNull()
                    if (parsed == null) {
                        UiState(previous, ConnectionProblem.UNREACHABLE, now)
                    } else {
                        saveCache(plain)
                        val silent = parsed.checkedAt?.let { now - it > PC_SILENT_AFTER_MS } ?: true
                        UiState(parsed, if (silent) ConnectionProblem.PC_OFFLINE else null, now)
                    }
                }
            }
            FetchResult.Unauthorized -> UiState(previous, ConnectionProblem.UNAUTHORIZED, now)
            FetchResult.NotFound -> UiState(previous, ConnectionProblem.NOT_FOUND, now)
            is FetchResult.Unreachable -> UiState(previous, ConnectionProblem.UNREACHABLE, now)
        }
        _state.value = next
        for (l in listeners) {
            try {
                l(next)
            } catch (e: Exception) {
                runCatching { Log.w(TAG, "listener failed", e) }
            }
        }
        return next
    }

    private fun loadCache(): Snapshot? =
        runCatching { if (cacheFile.exists()) parseSnapshot(cacheFile.readText()) else null }.getOrNull()

    private fun saveCache(json: String) {
        runCatching {
            cacheFile.parentFile?.mkdirs()
            val tmp = File(cacheFile.path + ".tmp")
            tmp.writeText(json)
            if (!tmp.renameTo(cacheFile)) {
                cacheFile.writeText(json)
                tmp.delete()
            }
        }
    }

    private companion object { const val TAG = "LimitsRepository" }
}
