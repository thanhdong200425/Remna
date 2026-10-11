package com.dong.remna.core.data.network

import javax.inject.Qualifier

/**
 * Marks the [okhttp3.OkHttpClient] and [retrofit2.Retrofit] that send no access token.
 *
 * Only the auth routes use them. `POST /auth/refresh` must not pass through
 * [TokenAuthenticator], because the authenticator itself calls that route.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class PlainClient
