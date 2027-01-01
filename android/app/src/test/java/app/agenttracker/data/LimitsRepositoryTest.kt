package app.agenttracker.data

import app.agenttracker.net.RelayClient
import java.io.File
import java.nio.file.Files
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class LimitsRepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var cache: File
    private val key = "BwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwcHBwc"
    private val otherKey = "CAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAg"

    /** The fixture's own checkedAt, so "now" can be set relative to when the PC last reported. */
    private val checkedAt = 1_795_977_033_254L
    private val min = 60_000L

    @Before fun setUp() {
        server = MockWebServer().apply { start() }
        cache = File(Files.createTempDirectory("limits").toFile(), "last_snapshot.json")
    }
    @After fun tearDown() { runCatching { server.shutdown() } }

    /** Encrypts the way the helper does, independently of the production decrypt code. */
    private fun envelope(plain: String, key: String = this.key): String {
        val iv = ByteArray(12) { 5 }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(Base64.getUrlDecoder().decode(key), "AES"), GCMParameterSpec(128, iv))
        val url = Base64.getUrlEncoder().withoutPadding()
        return """{"v":1,"iv":"${url.encodeToString(iv)}","ct":"${url.encodeToString(cipher.doFinal(plain.toByteArray()))}"}"""
    }

    private fun repo(
        source: RelaySource? = RelaySource("me/data", "t0k", key),
        now: Long = checkedAt + min,
    ) = LimitsRepository(
        RelayClient(OkHttpClient(), baseUrl = server.url("/").toString().trimEnd('/')),
        source = { source },
        cacheFile = cache,
        clock = { now },
    )

    private fun enqueueFixture() = server.enqueue(MockResponse().setBody(envelope(fixtureText())))

    @Test
    fun okDecryptsAndStoresSnapshot() = runTest {
        enqueueFixture()
        val state = repo().refresh()
        assertNull(state.problem)
        assertEquals(3, state.snapshot!!.tools.size)
        assertEquals(checkedAt + min, state.lastAttemptAt)
        assertEquals("/repos/me/data/contents/snapshot.json?ref=data", server.takeRequest().path)
    }

    @Test
    fun cacheHoldsThePlainSnapshotNotTheEnvelope() = runTest {
        enqueueFixture()
        repo().refresh()
        assertEquals(fixtureText(), cache.readText())
    }

    @Test
    fun unreachableKeepsLast() = runTest {
        val r = repo()
        enqueueFixture()
        val first = r.refresh().snapshot
        server.shutdown()
        val state = r.refresh()
        assertEquals(first, state.snapshot)
        assertEquals(ConnectionProblem.UNREACHABLE, state.problem)
        assertEquals(state, r.state.value)
    }

    @Test
    fun rejectedTokenKeepsLast() = runTest {
        val r = repo()
        enqueueFixture()
        r.refresh()
        server.enqueue(MockResponse().setResponseCode(401))
        val state = r.refresh()
        assertEquals(ConnectionProblem.UNAUTHORIZED, state.problem)
        assertNotNull(state.snapshot)
    }

    @Test
    fun wrongKeyIsUnauthorizedAndKeepsLast() = runTest {
        val r = repo()
        enqueueFixture()
        val first = r.refresh().snapshot
        server.enqueue(MockResponse().setBody(envelope(fixtureText(), otherKey)))
        val state = r.refresh()
        assertEquals(ConnectionProblem.UNAUTHORIZED, state.problem)
        assertEquals(first, state.snapshot)
    }

    @Test
    fun noDataYetIsNotFound() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        val state = repo().refresh()
        assertEquals(ConnectionProblem.NOT_FOUND, state.problem)
        assertNull(state.snapshot)
    }

    @Test
    fun aPcThatStoppedReportingIsOfflineButStillShown() = runTest {
        enqueueFixture()
        val state = repo(now = checkedAt + 13 * min).refresh()
        assertEquals(ConnectionProblem.PC_OFFLINE, state.problem)
        assertNotNull(state.snapshot)
        assertEquals(fixtureText(), cache.readText())
    }

    @Test
    fun aPcThatReportedWithinTheHeartbeatIsFine() = runTest {
        enqueueFixture()
        assertNull(repo(now = checkedAt + 11 * min).refresh().problem)
    }

    @Test
    fun cacheSurvivesRestart() = runTest {
        enqueueFixture()
        val first = repo().refresh().snapshot
        assertEquals(first, repo().state.value.snapshot)
    }

    @Test
    fun corruptCacheIgnored() = runTest {
        cache.writeText("{")
        assertNull(repo().state.value.snapshot)
    }

    @Test
    fun notSetUp() = runTest {
        assertEquals(ConnectionProblem.NOT_SET_UP, repo(source = null).refresh().problem)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun badJsonInsideAValidEnvelopeKeepsLast() = runTest {
        val r = repo()
        enqueueFixture()
        val first = r.refresh().snapshot
        server.enqueue(MockResponse().setBody(envelope("not json")))
        val state = r.refresh()
        assertEquals(first, state.snapshot)
        assertEquals(ConnectionProblem.UNREACHABLE, state.problem)
    }

    @Test
    fun listenersCalledAfterRefresh() = runTest {
        val r = repo(source = null)
        val seen = mutableListOf<UiState>()
        r.addListener { seen += it }
        r.refresh()
        assertEquals(1, seen.size)
        assertEquals(ConnectionProblem.NOT_SET_UP, seen[0].problem)
    }

    @Test
    fun concurrentRefreshesShareOneRequest() = runTest {
        server.enqueue(MockResponse().setBody(envelope(fixtureText())).setHeadersDelay(200, java.util.concurrent.TimeUnit.MILLISECONDS))
        enqueueFixture()
        val r = repo()
        listOf(async { r.refresh() }, async { r.refresh() }).awaitAll()
        assertEquals(1, server.requestCount)
    }
}
