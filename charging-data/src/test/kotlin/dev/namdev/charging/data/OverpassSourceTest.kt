package dev.namdev.charging.data

import dev.namdev.charging.core.GeoPoint
import java.net.URLDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class OverpassSourceTest {
    private val server = MockWebServer().apply { start() }
    private val source = OverpassSource(endpoint = server.url("/api/interpreter"), io = Dispatchers.Unconfined)
    private val oslo = GeoPoint(59.9139, 10.7522)

    private fun fixture(name: String) = requireNotNull(javaClass.getResource("/$name")).readText()

    @After
    fun stop() = server.shutdown()

    @Test
    fun `posts the query and parses the stations`() = runBlocking {
        server.enqueue(MockResponse().setBody(fixture("overpass-oslo.json")))
        val stations = source.stationsAround(oslo, 4_000)
        assertEquals(149, stations.size)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals(OverpassSource.DEFAULT_USER_AGENT, request.getHeader("User-Agent"))
        val query = URLDecoder.decode(request.body.readUtf8().removePrefix("data="), "UTF-8")
        assertTrue(query, query.contains("(around:4000,59.91390,10.75220)"))
    }

    @Test
    fun `rate limits and gateway timeouts are busy, with the server's retry hint`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "30"))
        assertEquals(30, expect<OverpassException.Busy> { source.stationsAround(oslo, 4_000) }.retryAfterSeconds)
        server.enqueue(MockResponse().setResponseCode(504))
        assertEquals(null, expect<OverpassException.Busy> { source.stationsAround(oslo, 4_000) }.retryAfterSeconds)
    }

    @Test
    fun `a query that timed out on the server is busy too`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"elements":[],"remark":"runtime error: Query timed out in \"query\" at line 1 after 26 seconds."}""",
            ),
        )
        expect<OverpassException.Busy> { source.stationsAround(oslo, 4_000) }
        Unit
    }

    @Test
    fun `other errors and garbage are told apart`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(400))
        assertEquals(400, expect<OverpassException.Http> { source.stationsAround(oslo, 4_000) }.code)
        server.enqueue(MockResponse().setBody("<html>maintenance</html>"))
        expect<OverpassException.Malformed> { source.stationsAround(oslo, 4_000) }
        Unit
    }

    private suspend inline fun <reified T : Throwable> expect(block: suspend () -> Unit): T {
        try {
            block()
        } catch (e: Throwable) {
            if (e is T) return e
            throw AssertionError("expected ${T::class.simpleName}, got $e", e)
        }
        fail("expected ${T::class.simpleName}")
        error("unreachable")
    }
}
