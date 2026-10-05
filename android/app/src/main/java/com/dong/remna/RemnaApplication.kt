package com.dong.remna

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.dong.remna.core.domain.auth.AuthRepository
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import javax.inject.Inject

/**
 * Coil is built here rather than left to its own default so it shares the app's [OkHttpClient] —
 * one connection pool, one set of timeouts, one place that knows how to talk to this backend.
 *
 * It matters more here than in most apps. A screenshot is not a plain URL: the backend mints a
 * fresh 32-byte token on every single-item read, the client sends it back in the
 * `x-remna-screenshot-token` header, and the response carries `Cache-Control: private, no-store`.
 * So the loader that fetches one needs a custom fetcher and its disk cache turned off. **Neither is
 * wired yet** — that is M3, with the detail screens that display a screenshot. What is here is the
 * shared call factory those will hang off.
 */
@HiltAndroidApp
class RemnaApplication :
    Application(),
    SingletonImageLoader.Factory {
    @Inject
    lateinit var okHttpClient: OkHttpClient

    @Inject
    lateinit var authRepository: AuthRepository

    override fun onCreate() {
        super.onCreate()
        authRepository.restoreSession()
    }

    override fun newImageLoader(context: Context): ImageLoader = ImageLoader.Builder(context)
        .components { add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient })) }
        .build()
}
