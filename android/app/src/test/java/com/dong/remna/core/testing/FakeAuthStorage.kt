package com.dong.remna.core.testing

import com.dong.remna.core.domain.auth.AuthSessionStore
import com.dong.remna.core.domain.auth.DeviceIdStore
import com.dong.remna.core.domain.auth.PasswordSaver
import com.dong.remna.core.domain.auth.StoredAuthSession

class FakeDeviceIdStore(private val id: String = "11111111-1111-4111-8111-111111111111") : DeviceIdStore {
    override suspend fun getOrCreate(): String = id
}

class FakeAuthSessionStore : AuthSessionStore {
    var session: StoredAuthSession? = null

    /** When set, [write] throws it. This stands in for a Keystore or disk failure. */
    var writeFailure: Throwable? = null

    override suspend fun read(): StoredAuthSession? = session

    override suspend fun write(session: StoredAuthSession) {
        writeFailure?.let { throw it }
        this.session = session
    }

    override suspend fun clear() {
        session = null
    }
}

class FakePasswordSaver : PasswordSaver {
    val saved = mutableListOf<Pair<String, String>>()

    override suspend fun save(email: String, password: String) {
        saved += email to password
    }
}
