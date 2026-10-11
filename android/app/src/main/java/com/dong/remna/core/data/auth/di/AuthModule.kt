package com.dong.remna.core.data.auth.di

import com.dong.remna.core.data.auth.AccessTokenProvider
import com.dong.remna.core.data.auth.AndroidKeystoreTokenCipher
import com.dong.remna.core.data.auth.AuthApi
import com.dong.remna.core.data.auth.CredentialManagerGoogleSignIn
import com.dong.remna.core.data.auth.CredentialManagerPasswordSaver
import com.dong.remna.core.data.auth.DataStoreDeviceIdStore
import com.dong.remna.core.data.auth.DefaultAuthRepository
import com.dong.remna.core.data.auth.EncryptedAuthSessionStore
import com.dong.remna.core.data.auth.InMemoryAuthCodeRejection
import com.dong.remna.core.data.auth.InMemorySignUpPasswordStore
import com.dong.remna.core.data.auth.TokenCipher
import com.dong.remna.core.data.network.NetworkModule
import com.dong.remna.core.data.network.PlainClient
import com.dong.remna.core.domain.auth.AuthCodeRejection
import com.dong.remna.core.domain.auth.AuthRepository
import com.dong.remna.core.domain.auth.AuthSessionStore
import com.dong.remna.core.domain.auth.DeviceIdStore
import com.dong.remna.core.domain.auth.GoogleSignIn
import com.dong.remna.core.domain.auth.PasswordSaver
import com.dong.remna.core.domain.auth.SignUpPasswordStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {
    @Binds
    @Singleton
    abstract fun bindsAuthRepository(impl: DefaultAuthRepository): AuthRepository

    /** The same object as [AuthRepository], so both see one access token and one refresh. */
    @Binds
    abstract fun bindsAccessTokenProvider(impl: DefaultAuthRepository): AccessTokenProvider

    @Binds
    @Singleton
    abstract fun bindsDeviceIdStore(impl: DataStoreDeviceIdStore): DeviceIdStore

    @Binds
    @Singleton
    abstract fun bindsAuthSessionStore(impl: EncryptedAuthSessionStore): AuthSessionStore

    @Binds
    @Singleton
    abstract fun bindsTokenCipher(impl: AndroidKeystoreTokenCipher): TokenCipher

    @Binds
    @Singleton
    abstract fun bindsSignUpPasswordStore(impl: InMemorySignUpPasswordStore): SignUpPasswordStore

    @Binds
    @Singleton
    abstract fun bindsAuthCodeRejection(impl: InMemoryAuthCodeRejection): AuthCodeRejection

    @Binds
    @Singleton
    abstract fun bindsPasswordSaver(impl: CredentialManagerPasswordSaver): PasswordSaver

    @Binds
    @Singleton
    abstract fun bindsGoogleSignIn(impl: CredentialManagerGoogleSignIn): GoogleSignIn

    companion object {
        /**
         * The plain Retrofit: same connection pool as the product API, but no access token and no
         * [com.dong.remna.core.data.network.TokenAuthenticator]. See [NetworkModule].
         *
         * `POST /auth/refresh` is what the authenticator calls. If that call went through the
         * authenticator too, a 401 on it would start another refresh.
         */
        @Provides
        @Singleton
        fun providesAuthApi(@PlainClient retrofit: Retrofit): AuthApi = retrofit.create(AuthApi::class.java)
    }
}
