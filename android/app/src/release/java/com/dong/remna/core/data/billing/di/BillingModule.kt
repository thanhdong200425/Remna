package com.dong.remna.core.data.billing.di

import com.dong.remna.core.data.billing.NoBilling
import com.dong.remna.core.domain.billing.Billing
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** The release binding of [Billing]. `src/debug` has a module of the same name for `FakeBilling`. */
@Module
@InstallIn(SingletonComponent::class)
abstract class BillingModule {

    @Binds
    @Singleton
    abstract fun bindsBilling(impl: NoBilling): Billing
}
