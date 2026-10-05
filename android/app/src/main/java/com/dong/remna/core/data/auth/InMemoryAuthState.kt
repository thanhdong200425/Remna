package com.dong.remna.core.data.auth

import com.dong.remna.core.domain.auth.AuthCodeRejection
import com.dong.remna.core.domain.auth.SignUpPasswordStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InMemorySignUpPasswordStore
@Inject
constructor() : SignUpPasswordStore {
    private var email: String? = null
    private var password: String? = null

    override fun remember(email: String, password: String) {
        this.email = email
        this.password = password
    }

    override fun passwordFor(email: String): String? = password?.takeIf { this.email == email }

    override fun clear() {
        email = null
        password = null
    }
}

/**
 * One-shot signal from the new-password screen back to the code screen underneath it.
 *
 * Extra buffer so the code screen still hears it if the collector is between frames. The code
 * screen is already alive — it was pushed first — so this is not a cold start.
 */
@Singleton
class InMemoryAuthCodeRejection
@Inject
constructor() : AuthCodeRejection {
    private val events = MutableSharedFlow<String>(extraBufferCapacity = 1)

    override val invalidations: Flow<String> = events.asSharedFlow()

    override fun invalidate(email: String) {
        events.tryEmit(email)
    }
}
