package com.dong.remna.core.data.billing.di

import com.dong.remna.core.data.billing.DevApi
import com.dong.remna.core.data.billing.FakeBilling
import com.dong.remna.core.domain.billing.Billing
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

/**
 * The debug binding of [Billing]. `src/release` has a module of the same name for `PlayBilling`.
 * Google Play has no product for the debug app id, so the debug build cannot buy with Google.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class BillingModule {

    @Binds
    @Singleton
    abstract fun bindsBilling(impl: FakeBilling): Billing

    companion object {
        /** The product Retrofit, so the request has the access token. */
        @Provides
        @Singleton
        fun providesDevApi(retrofit: Retrofit): DevApi = retrofit.create(DevApi::class.java)
    }
}
