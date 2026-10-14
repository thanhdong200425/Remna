package com.dong.remna.core.data.billing.di

import com.dong.remna.core.data.billing.BillingGateway
import com.dong.remna.core.data.billing.GooglePlayBillingGateway
import com.dong.remna.core.data.billing.PlayBilling
import com.dong.remna.core.domain.billing.Billing
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * The release binding of [Billing]: Google Play Billing. `src/debug` has a module of the same name
 * for `FakeBilling`. Both classes of Google Play are in `src/main`. Only this binding is per build.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class BillingModule {

    @Binds
    @Singleton
    abstract fun bindsBilling(impl: PlayBilling): Billing

    @Binds
    @Singleton
    abstract fun bindsBillingGateway(impl: GooglePlayBillingGateway): BillingGateway
}
