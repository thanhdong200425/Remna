package com.dong.remna.core.data.network

import com.dong.remna.core.data.auth.AccessToken
import com.dong.remna.core.data.auth.AccessTokenProvider
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.HttpUrl
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

/**
 * The 401 rule of the auth contract for product routes: refresh once, then send the request
 * again once.
 *
 * OkHttp calls this for every 401. Returning null gives the 401 to the caller, where `apiCall`
 * maps it to a `DomainError`.
 *
 * A request is only sent again for the user who sent it first. The session can change while a
 * request is on the way: user A signs out and user B signs in. A's request then gets a 401, and
 * the token in memory is B's. Sending A's request with B's token would do A's action in B's
 * account, for example save A's screenshot there.
 */
class TokenAuthenticator(private val tokens: AccessTokenProvider, private val apiBaseUrl: HttpUrl) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        val request = response.request
        if (!request.url.isOnServerOf(apiBaseUrl)) return null
        // This request is already the second try.
        if (response.priorResponse != null) return null

        // No tag: the request was sent without a token, so no session existed. BearerInterceptor
        // has already tried a refresh for it.
        val sender = request.tag(TokenOwner::class.java) ?: return null

        val sent = request.header(AUTHORIZATION)
        val token = runBlocking {
            // Another request can have refreshed while this one was on the way. Then the token in
            // memory is already new, and a second refresh would only cost a round trip.
            tokens.current()?.takeIf { bearer(it.value) != sent } ?: tokens.refresh()
        } ?: return null
        if (token.userId != sender.userId) return null
        return request.withToken(token)
    }
}

/** The user whose token a request was sent with. A request tag, never a header. */
internal class TokenOwner(val userId: String)

internal const val AUTHORIZATION = "Authorization"

internal fun bearer(token: String): String = "Bearer $token"

internal fun Request.withToken(token: AccessToken): Request = newBuilder()
    .header(AUTHORIZATION, bearer(token.value))
    .tag(TokenOwner::class.java, TokenOwner(token.userId))
    .build()

/** Same host and same port. The path is not compared. */
internal fun HttpUrl.isOnServerOf(other: HttpUrl): Boolean = host == other.host && port == other.port
