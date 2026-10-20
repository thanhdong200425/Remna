package com.dong.remna.core.data.network

import android.content.Context
import android.net.ConnectivityManager
import com.dong.remna.ApiBaseUrl
import com.dong.remna.BuildConfig
import com.dong.remna.core.data.auth.AccessTokenProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/**
 * One [OkHttpClient] and one [Retrofit] for the whole app, provided as singletons so the connection
 * pool and thread pool are shared — creating a client per call is the usual Android mistake.
 *
 * The analyze call gets a *derived* client rather than a second one, for the same reason: it shares
 * the pool and every interceptor, and changes exactly one setting.
 *
 * The clients, each derived from the one before it with `newBuilder()`:
 *
 * - [PlainClient]: no access token. The auth routes.
 * - no qualifier: adds the access token. Product routes and Coil.
 * - [AnalyzeClient]: the product client with a long read timeout.
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    private const val TIMEOUT_SECONDS = 30L

    /**
     * `POST analyses` is synchronous and can block for about 125 seconds: the backend allows
     * `MAX_ATTEMPTS = 2` model calls at `ATTEMPT_TIMEOUT_MS = 60_000` each, plus upload and image
     * validation. OkHttp's default read timeout is 10 seconds, so on the default client every real
     * analysis would fail with `SocketTimeoutException` — and, because that is an `IOException`,
     * would be reported to the user as "the backend is unreachable" while the backend was in fact
     * busy answering.
     *
     * 150 seconds leaves headroom over the server's own ceiling so the *server's* timeout wins and
     * the user gets `ANALYSIS_TIMEOUT` with an explanation, rather than the client giving up first
     * with nothing to say.
     */
    private const val ANALYZE_READ_TIMEOUT_SECONDS = 150L

    @Provides
    @Singleton
    fun providesConnectivityChecker(@ApplicationContext context: Context): ConnectivityChecker =
        AndroidConnectivityChecker(
            context.getSystemService(ConnectivityManager::class.java),
        )

    /**
     * `ignoreUnknownKeys` matters: the backend returns fields the app does not model, and without
     * it every response carrying an unmapped key fails to deserialize. `explicitNulls = false` is
     * what stops the app sending `"location": null` for fields it simply has no value for.
     */
    @Provides
    @Singleton
    fun providesJson(): Json = Json {
        ignoreUnknownKeys = true
        // Nulls are written out, and this is a contract requirement rather than a preference.
        // The backend's zod schemas declare optional draft fields `.nullable()`, not `.optional()`,
        // so a reservation body that omits `location` is a 422 with `{"location": "Required"}` —
        // which on screen looks like the model produced a bad draft rather than like the client
        // dropped a key. `explicitNulls = false` (the setting this replaces, harmless while M1 only
        // ever sent a body of three non-null strings) omits them. CalendarApiDtoTest pins both
        // halves, including the mistake.
        //
        // Decoding is unaffected: every nullable response field still accepts null, and
        // coerceInputValues keeps a null landing on a non-nullable property with a default from
        // throwing.
        explicitNulls = true
        coerceInputValues = true
    }

    /**
     * The client with no access token. Only the auth routes use it directly.
     *
     * It is also the base of every other client, so all of them share one connection pool.
     */
    @Provides
    @Singleton
    @PlainClient
    fun providesPlainOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .apply {
            if (BuildConfig.DEBUG) {
                // BODY logging prints request and response bodies to Logcat. Debug-only in Monee
                // because a release build would leak tokens; kept debug-only here because a
                // multipart screenshot body is megabytes of base64 in the log.
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.HEADERS
                        // `GET /me` and `DELETE /me` put the access token on this client by hand.
                        redactHeader(AUTHORIZATION)
                    },
                )
            }
        }
        .build()

    /**
     * The client for product routes and for Coil. It sends the access token, and on a 401 it
     * refreshes once and tries again once.
     *
     * It has no qualifier on purpose. Every caller that asks for an [OkHttpClient] gets the token:
     * [RemnaApi], the analyze client, and the image loader that reads screenshots.
     *
     * The logging interceptor of the plain client runs before [BearerInterceptor], so it never
     * prints the `Authorization` header.
     */
    @Provides
    @Singleton
    fun providesOkHttpClient(@PlainClient plain: OkHttpClient, tokens: AccessTokenProvider): OkHttpClient {
        val apiBaseUrl = ApiBaseUrl.VALUE.toHttpUrl()
        return plain.newBuilder()
            .addInterceptor(BearerInterceptor(tokens, apiBaseUrl))
            .authenticator(TokenAuthenticator(tokens, apiBaseUrl))
            .build()
    }

    /**
     * The analyze client: the shared one with a read timeout long enough for the model to answer.
     *
     * `newBuilder()` rather than a fresh `Builder()` so the connection pool, dispatcher and every
     * interceptor are the same objects. Only the read timeout moves — connect and write stay at
     * [TIMEOUT_SECONDS], because a connection that cannot be established in 30 seconds is not going
     * to be established at all, and the upload is a screenshot, not a video.
     */
    @Provides
    @Singleton
    @AnalyzeClient
    fun providesAnalyzeOkHttpClient(client: OkHttpClient): OkHttpClient = client.newBuilder()
        .readTimeout(ANALYZE_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    /**
     * Note the converter call. Retrofit 3's official kotlinx-serialization converter declares
     * `StringFormat.asConverterFactory(MediaType)` as a top-level extension function, annotated
     * `@JvmName("create")` — so `create` is the name Java callers see and `asConverterFactory` is
     * the only name that resolves from Kotlin. Do not add JakeWharton's converter; that was a
     * Retrofit 2 requirement.
     */
    @Provides
    @Singleton
    fun providesRetrofit(client: OkHttpClient, json: Json): Retrofit = retrofit(client, json)

    @Provides
    @Singleton
    @PlainClient
    fun providesPlainRetrofit(@PlainClient client: OkHttpClient, json: Json): Retrofit = retrofit(client, json)

    @Provides
    @Singleton
    @AnalyzeClient
    fun providesAnalyzeRetrofit(@AnalyzeClient client: OkHttpClient, json: Json): Retrofit = retrofit(client, json)

    @Provides
    @Singleton
    fun providesRemnaApi(retrofit: Retrofit): RemnaApi = retrofit.create(RemnaApi::class.java)

    @Provides
    @Singleton
    @AnalyzeClient
    fun providesAnalyzeRemnaApi(@AnalyzeClient retrofit: Retrofit): RemnaApi = retrofit.create(RemnaApi::class.java)

    // ApiBaseUrl.VALUE is generated per build by GenerateLanApiBaseUrlTask and always ends in /api/.
    // Default is this machine's LAN IPv4 (or 10.0.2.2). debug.apiBaseUrl in local.properties replaces it.
    private fun retrofit(client: OkHttpClient, json: Json): Retrofit = Retrofit.Builder()
        .baseUrl(ApiBaseUrl.VALUE)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}
