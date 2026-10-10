package com.dong.remna.core.data.auth

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.auth.AuthErrorCodes
import com.dong.remna.core.domain.auth.StoredAuthSession
import com.dong.remna.core.testing.FakeAuthApi
import com.dong.remna.core.testing.FakeAuthSessionStore
import com.dong.remna.core.testing.FakeConnectivityChecker
import com.dong.remna.core.testing.FakeDeviceIdStore
import com.dong.remna.core.testing.FakePasswordSaver
import com.dong.remna.core.testing.FakeSignUpPasswordStore
import com.dong.remna.core.testing.authHttp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultAuthRepositoryTest {
    private val api = FakeAuthApi()
    private val sessions = FakeAuthSessionStore()
    private val passwords = FakePasswordSaver()
    private val deviceId = "11111111-1111-4111-8111-111111111111"

    private fun TestScope.repository() = DefaultAuthRepository(
        api = api,
        deviceIds = FakeDeviceIdStore(deviceId),
        sessions = sessions,
        passwords = FakeSignUpPasswordStore(),
        passwordSaver = passwords,
        connectivity = FakeConnectivityChecker(),
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )

    @Test
    fun `a session body keeps every field and the store never sees the access token`() = runTest {
        val json = Json { ignoreUnknownKeys = true }
        val parsed = json.decodeFromString<SessionDto>(
            """
            {
              "accessToken": "access-token",
              "accessTokenExpiresIn": 900,
              "refreshToken": "refresh-token",
              "refreshTokenExpiresIn": 5184000,
              "user": {
                "id": "user_1",
                "email": "an@example.com",
                "hasPassword": true,
                "hasGoogle": false
              }
            }
            """.trimIndent(),
        )
        api.session = parsed
        val repository = repository()

        val user = (repository.logIn(" An@Example.com ", "secret") as AppResult.Success).data

        assertEquals("user_1", user.id)
        assertEquals("an@example.com", user.email)
        assertTrue(user.hasPassword)
        assertEquals(false, user.hasGoogle)
        assertEquals("refresh-token", sessions.session?.refreshToken)
        assertEquals("an@example.com", sessions.session?.user?.email)
        assertEquals(
            listOf("Bearer access-token"),
            run {
                repository.me()
                api.authorizationHeaders
            },
        )
        assertEquals(deviceId, api.deviceIds.first())
        assertEquals("an@example.com" to "secret", passwords.saved.single())
    }

    @Test
    fun `two refreshes in flight make one network call`() = runTest {
        sessions.session = StoredAuthSession(refreshToken = "refresh-token", user = api.session.user.toDomain())
        api.refreshGate = CompletableDeferred()
        val repository = repository()
        val first = async { repository.me() }
        val second = async { repository.me() }
        launch { api.refreshGate?.complete(Unit) }
        advanceUntilIdle()

        val results = listOf(first, second).awaitAll()
        assertTrue(results.all { it is AppResult.Success })
        assertEquals(1, api.refreshCalls)
    }

    @Test
    fun `a cancelled caller does not let a second refresh start`() = runTest {
        sessions.session = StoredAuthSession(refreshToken = "refresh-token", user = api.session.user.toDomain())
        api.refreshGate = CompletableDeferred()
        val repository = repository()

        // The first caller starts the refresh. The refresh waits at the gate.
        val first = launch { repository.me() }
        runCurrent()
        assertEquals(1, api.refreshCalls)

        // The first caller leaves while its refresh is still running.
        first.cancelAndJoin()

        // A new caller must join the running refresh. A second one would reuse the same token.
        val second = async { repository.me() }
        runCurrent()
        assertEquals(1, api.refreshCalls)

        api.refreshGate?.complete(Unit)
        advanceUntilIdle()
        assertTrue(second.await() is AppResult.Success)
    }

    @Test
    fun `a waiting caller still gets the result when the first caller is cancelled`() = runTest {
        sessions.session = StoredAuthSession(refreshToken = "refresh-token", user = api.session.user.toDomain())
        api.refreshGate = CompletableDeferred()
        val repository = repository()

        val first = launch { repository.me() }
        runCurrent()
        val second = async { repository.me() }
        runCurrent()

        first.cancelAndJoin()
        api.refreshGate?.complete(Unit)
        advanceUntilIdle()

        // The second caller did not leave, so it must not be cancelled with the first one.
        assertFalse(second.isCancelled)
        assertTrue(second.await() is AppResult.Success)
        assertEquals(1, api.refreshCalls)
    }

    @Test
    fun `an unexpected exception during refresh is returned as a failure`() = runTest {
        sessions.session = StoredAuthSession(refreshToken = "refresh-token", user = api.session.user.toDomain())
        val failure = IllegalStateException("keystore is not available")
        sessions.writeFailure = failure
        val repository = repository()

        val result = repository.me()

        assertTrue(result is AppResult.Failure)
        assertEquals(DomainError.Unknown(failure), (result as AppResult.Failure).error)
    }

    @Test
    fun `an invalid refresh token is deleted and any other failure keeps it`() = runTest {
        val stored = StoredAuthSession(refreshToken = "refresh-token", user = api.session.user.toDomain())
        sessions.session = stored
        api.refreshFailure =
            authHttp(401, AuthErrorCodes.INVALID_REFRESH_TOKEN, "Your session has ended. Log in again.")
        val repository = repository()

        val invalid = repository.me()

        assertTrue(invalid is AppResult.Failure)
        assertEquals(
            AuthErrorCodes.INVALID_REFRESH_TOKEN,
            ((invalid as AppResult.Failure).error as DomainError.Api).code,
        )
        assertNull(sessions.session)
        assertNull(repository.user.value)

        sessions.session = stored
        api.refreshFailure =
            authHttp(503, AuthErrorCodes.AUTH_UNAVAILABLE, "Sign-in is not available right now. Try again later.")
        val kept = repository.me()

        assertTrue(kept is AppResult.Failure)
        assertEquals("refresh-token", sessions.session?.refreshToken)
    }

    @Test
    fun `unauthenticated retries once after a single refresh`() = runTest {
        sessions.session = StoredAuthSession(refreshToken = "refresh-token", user = api.session.user.toDomain())
        api.meFailuresLeft = 1
        api.meFailure = authHttp(401, AuthErrorCodes.UNAUTHENTICATED, "Log in to continue.")
        // A token is already in memory only after login. Seed one by logging in, then expire the next me().
        val repository = repository()
        repository.logIn("an@example.com", "secret")
        api.authorizationHeaders.clear()

        val result = repository.me()

        assertTrue(result is AppResult.Success)
        assertEquals(1, api.refreshCalls)
        assertEquals(2, api.meCalls)
    }

    @Test
    fun `the token provider has no token before a session and the token of the session after login`() = runTest {
        val repository = repository()
        assertNull(repository.current())

        repository.logIn("an@example.com", "secret")

        assertEquals(api.session.accessToken, repository.current()?.value)
        assertEquals(api.session.user.id, repository.current()?.userId)
    }

    @Test
    fun `the token provider joins a refresh that is already running`() = runTest {
        sessions.session = StoredAuthSession(refreshToken = "refresh-token", user = api.session.user.toDomain())
        api.refreshGate = CompletableDeferred()
        val repository = repository()

        val tokens = listOf(async { repository.refresh() }, async { repository.refresh() })
        runCurrent()
        api.refreshGate?.complete(Unit)

        assertEquals(listOf("access-1", "access-1"), tokens.awaitAll().map { it?.value })
        assertEquals("access-1", repository.current()?.value)
        assertEquals(1, api.refreshCalls)
    }

    @Test
    fun `the token provider has no token after sign-out`() = runTest {
        val repository = repository()
        repository.logIn("an@example.com", "secret")

        repository.logOut()

        assertNull(repository.current())
    }

    /** A token must not reach a log through string formatting. */
    @Test
    fun `an access token does not print its value`() {
        val token = AccessToken(value = "secret-token-value", userId = "user_1")

        assertFalse(token.toString().contains("secret-token-value"))
    }

    @Test
    fun `the token provider returns null when no session is stored`() = runTest {
        val repository = repository()

        assertNull(repository.refresh())
        assertEquals(0, api.refreshCalls)
    }
}
