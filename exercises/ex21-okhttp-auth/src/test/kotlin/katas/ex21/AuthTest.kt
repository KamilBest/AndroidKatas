package katas.ex21

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Before
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InMemoryTokenStore(initial: Tokens?) : TokenStore {
    @Volatile private var tokens = initial
    override fun current() = tokens
    override fun save(tokens: Tokens) { this.tokens = tokens }
    override fun clear() { tokens = null }
}

/**
 * The server answers 200 "ok" only to "Authorization: Bearer new", 200 "login-ok" to /login, and 401 to everything else.
 * The store starts with the expired token "old" (refresh token "r1"); refreshing with "r1" gives "new".
 */
class AuthTest {
    private val server = MockWebServer()
    private val store = InMemoryTokenStore(Tokens("old", "r1"))
    private val refreshCalls = AtomicInteger()
    private var refreshResult: Tokens? = Tokens("new", "r2")
    private var loggedOut = false
    private lateinit var client: OkHttpClient

    @Before fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when {
                request.path == "/login" -> MockResponse().setBody("login-ok")
                request.getHeader("Authorization") == "Bearer new" -> MockResponse().setBody("ok")
                else -> MockResponse().setResponseCode(401)
            }
        }
        server.start()
        client = buildClient(
            store,
            refresh = { refreshToken ->
                refreshCalls.incrementAndGet()
                Thread.sleep(200) // a slow endpoint: gives races a chance
                if (refreshToken == "r1") refreshResult else null
            },
            onLogout = { loggedOut = true },
        )
    }

    @After fun tearDown() = server.shutdown()

    private fun get(path: String, noAuth: Boolean = false) = client.newCall(
        Request.Builder().url(server.url(path)).apply { if (noAuth) header("No-Auth", "true") }.build(),
    ).execute().use { it.code to it.body!!.string() }

    @Test fun `every request gets the bearer token from the store`() {
        store.save(Tokens("new", "r1"))
        assertEquals(200 to "ok", get("/claims"))
        assertEquals("Bearer new", server.takeRequest().getHeader("Authorization"))
    }

    @Test fun `a No-Auth request is sent without a token and without the No-Auth header`() {
        assertEquals(200 to "login-ok", get("/login", noAuth = true))
        val request = server.takeRequest()
        assertNull(request.getHeader("Authorization"))
        assertNull(request.getHeader("No-Auth"))
    }

    @Test fun `a 401 refreshes the token once and retries the request with the new one`() {
        assertEquals(200 to "ok", get("/claims"))
        assertEquals(1, refreshCalls.get())
        assertEquals(Tokens("new", "r2"), store.current())
        assertEquals("Bearer old", server.takeRequest().getHeader("Authorization"))
        assertEquals("Bearer new", server.takeRequest().getHeader("Authorization"))
    }

    @Test fun `five 401s at the same time cause a single refresh`() {
        val pool = Executors.newFixedThreadPool(5)
        val start = CountDownLatch(1)
        val results = (1..5).map { pool.submit<Pair<Int, String>> { start.await(); get("/claims/$it") } }
        start.countDown()
        results.forEach { assertEquals(200 to "ok", it.get(10, TimeUnit.SECONDS)) }
        pool.shutdown()
        assertEquals(1, refreshCalls.get())
    }

    @Test fun `a failed refresh logs out and returns the 401 without retrying`() {
        refreshResult = null
        assertEquals(401, get("/claims").first)
        assertTrue(loggedOut)
        assertNull(store.current())
        assertEquals(1, refreshCalls.get())
        assertEquals(1, server.requestCount)
    }

    @Test fun `without a stored token the request goes without authorization`() {
        store.clear()
        assertEquals(401, get("/claims").first)
        assertNull(server.takeRequest().getHeader("Authorization"))
        assertEquals(0, refreshCalls.get())
    }

    @Test fun `a 401 after the retry is returned, without a second refresh`() {
        refreshResult = Tokens("still-bad", "r2")
        assertEquals(401, get("/claims").first)
        assertEquals(2, server.requestCount)
        assertEquals(1, refreshCalls.get())
    }
}
