package com.dong.remna.core.data.network

import com.dong.remna.core.data.auth.AccessToken
import com.dong.remna.core.data.auth.AccessTokenProvider
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * [BearerInterceptor] and [TokenAuthenticator] together, on a real [OkHttpClient], the same way
 * `NetworkModule` builds the product client.
 */
class ProductClientAuthTest {
    private val api = MockWebServer()
    private val otherServer = MockWebServer()
    private val tokens = FakeAccessTokenProvider()
    private lateinit var client: OkHttpClient

    @Before
    fun setUp() {
        api.start()
        otherServer.start()
        val apiBaseUrl = api.url("/api/")
        client = OkHttpClient.Builder()
            .addInterceptor(BearerInterceptor(tokens, apiBaseUrl))
            .authenticator(TokenAuthenticator(tokens, apiBaseUrl))
            .build()
    }

    @After
    fun tearDown() {
        api.close()
        otherServer.close()
    }

    @Test
    fun `a request to the api sends the token in memory`() {
        tokens.token = AccessToken("access-1", USER)
        api.enqueue(MockResponse(code = 200))

        val status = get(api, "/api/items")

        assertEquals(200, status)
        assertEquals("Bearer access-1", api.takeRequest().headers[AUTHORIZATION])
        assertEquals(0, tokens.refreshCalls)
    }

    @Test
    fun `with no token in memory it refreshes first and sends one request`() {
        tokens.afterRefresh = AccessToken("access-2", USER)
        api.enqueue(MockResponse(code = 200))

        val status = get(api, "/api/items")

        assertEquals(200, status)
        assertEquals(1, api.requestCount)
        assertEquals("Bearer access-2", api.takeRequest().headers[AUTHORIZATION])
        assertEquals(1, tokens.refreshCalls)
    }

    @Test
    fun `with no session the request has no token and the 401 is returned`() {
        api.enqueue(MockResponse(code = 401))

        val status = get(api, "/api/items")

        assertEquals(401, status)
        assertEquals(1, api.requestCount)
        assertNull(api.takeRequest().headers[AUTHORIZATION])
        // Only the refresh before the request. The 401 does not start a second one.
        assertEquals(1, tokens.refreshCalls)
    }

    @Test
    fun `a 401 refreshes once and sends the request again with the new token`() {
        tokens.token = AccessToken("expired", USER)
        tokens.afterRefresh = AccessToken("access-2", USER)
        api.enqueue(MockResponse(code = 401))
        api.enqueue(MockResponse(code = 200))

        val status = get(api, "/api/items")

        assertEquals(200, status)
        assertEquals("Bearer expired", api.takeRequest().headers[AUTHORIZATION])
        assertEquals("Bearer access-2", api.takeRequest().headers[AUTHORIZATION])
        assertEquals(1, tokens.refreshCalls)
    }

    @Test
    fun `a second 401 is returned and there is no third request`() {
        tokens.token = AccessToken("expired", USER)
        tokens.afterRefresh = AccessToken("access-2", USER)
        api.enqueue(MockResponse(code = 401))
        api.enqueue(MockResponse(code = 401))

        val status = get(api, "/api/items")

        assertEquals(401, status)
        assertEquals(2, api.requestCount)
        assertEquals(1, tokens.refreshCalls)
    }

    @Test
    fun `a failed refresh returns the 401`() {
        tokens.token = AccessToken("expired", USER)
        tokens.afterRefresh = null
        api.enqueue(MockResponse(code = 401))

        val status = get(api, "/api/items")

        assertEquals(401, status)
        assertEquals(1, api.requestCount)
        assertEquals(1, tokens.refreshCalls)
    }

    @Test
    fun `a 401 for an old token uses the newer token in memory and does not refresh`() {
        tokens.token = AccessToken("expired", USER)
        // Another request refreshes while this one is on the way to the server.
        api.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.headers[AUTHORIZATION] == "Bearer expired") {
                    tokens.token = AccessToken("access-2", USER)
                    return MockResponse(code = 401)
                }
                return MockResponse(code = 200)
            }
        }

        val status = get(api, "/api/items")

        assertEquals(200, status)
        assertEquals(2, api.requestCount)
        assertEquals(0, tokens.refreshCalls)
    }

    /**
     * User A signs out and user B signs in while A's request is on the way. The request must not
     * be sent again with B's token: that would do A's action in B's account.
     */
    @Test
    fun `a 401 is not retried with the token of another user that is in memory`() {
        tokens.token = AccessToken("token-of-a", USER)
        api.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                tokens.token = AccessToken("token-of-b", OTHER_USER)
                return MockResponse(code = 401)
            }
        }

        val status = get(api, "/api/analyses")

        assertEquals(401, status)
        assertEquals(1, api.requestCount)
        assertEquals("Bearer token-of-a", api.takeRequest().headers[AUTHORIZATION])
    }

    @Test
    fun `a 401 is not retried with the token of another user that a refresh returns`() {
        tokens.token = AccessToken("token-of-a", USER)
        tokens.afterRefresh = AccessToken("token-of-b", OTHER_USER)
        api.enqueue(MockResponse(code = 401))

        val status = get(api, "/api/analyses")

        assertEquals(401, status)
        assertEquals(1, api.requestCount)
    }

    @Test
    fun `a request to another server gets no token and a 401 from it is not retried`() {
        tokens.token = AccessToken("access-1", USER)
        otherServer.enqueue(MockResponse(code = 401))

        val status = get(otherServer, "/image.png")

        assertEquals(401, status)
        assertEquals(1, otherServer.requestCount)
        assertNull(otherServer.takeRequest().headers[AUTHORIZATION])
        assertEquals(0, tokens.refreshCalls)
    }

    private fun get(server: MockWebServer, path: String): Int =
        client.newCall(Request.Builder().url(server.url(path)).build()).execute().use { it.code }
}

private const val USER = "user_1"
private const val OTHER_USER = "user_2"

private class FakeAccessTokenProvider : AccessTokenProvider {
    @Volatile
    var token: AccessToken? = null

    /** What [refresh] puts in [token]. Null means the refresh fails. */
    @Volatile
    var afterRefresh: AccessToken? = null

    @Volatile
    var refreshCalls = 0

    override fun current(): AccessToken? = token

    override suspend fun refresh(): AccessToken? {
        refreshCalls++
        token = afterRefresh
        return token
    }
}
