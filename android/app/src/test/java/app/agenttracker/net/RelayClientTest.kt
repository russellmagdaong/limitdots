package app.agenttracker.net

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RelayClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: RelayClient

    @Before fun setUp() {
        server = MockWebServer().apply { start() }
        client = RelayClient(OkHttpClient(), baseUrl = server.url("/").toString().trimEnd('/'))
    }
    @After fun tearDown() { runCatching { server.shutdown() } }

    @Test
    fun asksForTheSnapshotFileOnTheDataBranch() = runTest {
        server.enqueue(MockResponse().setBody("""{"v":1}"""))
        val result = client.fetch("me/data", "t0k")
        assertEquals(FetchResult.Ok("""{"v":1}"""), result)
        val req = server.takeRequest()
        assertEquals("/repos/me/data/contents/snapshot.json?ref=data", req.path)
        assertEquals("Bearer t0k", req.getHeader("Authorization"))
        assertEquals("application/vnd.github.raw+json", req.getHeader("Accept"))
        assertEquals("2022-11-28", req.getHeader("X-GitHub-Api-Version"))
    }

    @Test
    fun badTokenIs401OrForbidden() = runTest {
        server.enqueue(MockResponse().setResponseCode(401))
        assertEquals(FetchResult.Unauthorized, client.fetch("me/data", "t0k"))
        server.enqueue(MockResponse().setResponseCode(403))
        assertEquals(FetchResult.Unauthorized, client.fetch("me/data", "t0k"))
    }

    @Test
    fun rateLimitIsNotABadToken() = runTest {
        server.enqueue(MockResponse().setResponseCode(403).setHeader("x-ratelimit-remaining", "0"))
        assertTrue(client.fetch("me/data", "t0k") is FetchResult.Unreachable)
        server.enqueue(MockResponse().setResponseCode(429))
        assertTrue(client.fetch("me/data", "t0k") is FetchResult.Unreachable)
    }

    @Test
    fun missingFileIs404() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))
        assertEquals(FetchResult.NotFound, client.fetch("me/data", "t0k"))
    }

    @Test
    fun unreachableWhenServerDown() = runTest {
        server.shutdown()
        assertTrue(client.fetch("me/data", "t0k") is FetchResult.Unreachable)
    }

    @Test
    fun serverErrorIsUnreachable() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        assertTrue(client.fetch("me/data", "t0k") is FetchResult.Unreachable)
    }

    @Test
    fun aBadRepoNameNeverSendsARequest() = runTest {
        assertTrue(client.fetch("../etc", "t0k") is FetchResult.Unreachable)
        assertTrue(client.fetch("", "t0k") is FetchResult.Unreachable)
        assertEquals(0, server.requestCount)
    }
}
