package com.dong.remna.core.testing

import com.dong.remna.core.domain.auth.AuthCodeRejection
import com.dong.remna.core.domain.auth.SignUpPasswordStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class FakeSignUpPasswordStore : SignUpPasswordStore {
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

class FakeAuthCodeRejection : AuthCodeRejection {
    private val events = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val invalidated = mutableListOf<String>()

    override val invalidations: Flow<String> = events.asSharedFlow()

    override fun invalidate(email: String) {
        invalidated += email
        events.tryEmit(email)
    }
}
