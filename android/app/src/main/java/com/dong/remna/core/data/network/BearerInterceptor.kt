package com.dong.remna.core.data.network

import com.dong.remna.core.data.auth.AccessTokenProvider
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Adds `Authorization: Bearer <access token>` to every request to the Remnas API.
 *
 * A request to another server is sent unchanged, so the token never leaves the API.
 *
 * With no token in memory it refreshes first. This happens right after a cold start. Without it
 * the first request would be sent, answered 401, and sent again, and `POST analyses` uploads a
 * whole screenshot.
 *
 * The request also gets a tag with the user of the token. [TokenAuthenticator] reads it.
 *
 * `runBlocking` is correct here: OkHttp calls an interceptor on a thread that is allowed to
 * block, and the refresh runs on the auth repository's own scope.
 */
class BearerInterceptor(private val tokens: AccessTokenProvider, private val apiBaseUrl: HttpUrl) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!request.url.isOnServerOf(apiBaseUrl)) return chain.proceed(request)
        val token = tokens.current() ?: runBlocking { tokens.refresh() } ?: return chain.proceed(request)
        return chain.proceed(request.withToken(token))
    }
}
