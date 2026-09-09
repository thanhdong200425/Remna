package com.dong.remna.core.data.network

import javax.inject.Qualifier

/**
 * Marks the [okhttp3.OkHttpClient] / [retrofit2.Retrofit] / [RemnaApi] derived for `POST analyses`.
 *
 * Qualified rather than global because the raised read timeout it carries is wrong for every other
 * call: a `GET calendar-items` that hangs for two minutes is a bug the user should be told about,
 * not waited out. See [NetworkModule.providesAnalyzeOkHttpClient].
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AnalyzeClient
