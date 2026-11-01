package com.dong.remna.core.testing

import com.dong.remna.core.domain.auth.AuthSessionStore
import com.dong.remna.core.domain.auth.DeviceIdStore
import com.dong.remna.core.domain.auth.PasswordSaver
import com.dong.remna.core.domain.auth.StoredAuthSession
import kotlinx.coroutines.CompletableDeferred

class FakeDeviceIdStore(private val id: String = "11111111-1111-4111-8111-111111111111") : DeviceIdStore {
    override suspend fun getOrCreate(): String = id
}

class FakeAuthSessionStore : AuthSessionStore {
    var session: StoredAuthSession? = null
    var readFailure: Throwable? = null
    var readGate: CompletableDeferred<Unit>? = null
    var readCalls = 0
    var clearCalls = 0

    /** When set, [write] throws it. This stands in for a Keystore or disk failure. */
    var writeFailure: Throwable? = null

    /**
     * Holds [write] open. The real store is slow on the first write after an install, because
     * the Keystore creates its key then.
     */
    var writeGate: CompletableDeferred<Unit>? = null

    override suspend fun read(): StoredAuthSession? {
        readCalls++
        readGate?.await()
        readFailure?.let { throw it }
        return session
    }

    override suspend fun write(session: StoredAuthSession) {
        writeGate?.await()
        writeFailure?.let { throw it }
        this.session = session
    }

    override suspend fun clear() {
        clearCalls++
        session = null
    }
}

class FakePasswordSaver : PasswordSaver {
    val saved = mutableListOf<Pair<String, String>>()

    override suspend fun save(email: String, password: String) {
        saved += email to password
    }
}
