package com.dong.remna.core.data.auth

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.auth.AuthErrorCodes
import com.dong.remna.core.domain.auth.AuthNotice
import com.dong.remna.core.domain.auth.CodePurpose
import com.dong.remna.core.domain.auth.SessionRestoration
import com.dong.remna.core.domain.auth.StoredAuthSession
import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.core.testing.FakeAppLanguageRepository
import com.dong.remna.core.testing.FakeAuthApi
import com.dong.remna.core.testing.FakeAuthSessionStore
import com.dong.remna.core.testing.FakeConnectivityChecker
import com.dong.remna.core.testing.FakeDeviceIdStore
import com.dong.remna.core.testing.FakePasswordSaver
import com.dong.remna.core.testing.FakeSignUpPasswordStore
import com.dong.remna.core.testing.authHttp
import kotlinx.coroutines.CancellationException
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
import java.io.IOException

class DefaultAuthRepositoryTest {
    private val tracked = mutableListOf<AnalyticsEvent>()
    private val analytics = AnalyticsTracker { tracked.add(it) }

    private val api = FakeAuthApi()
    private val sessions = FakeAuthSessionStore()
    private val passwords = FakePasswordSaver()
    private val languages = FakeAppLanguageRepository()
    private val deviceId = "11111111-1111-4111-8111-111111111111"

    private fun TestScope.repository() = DefaultAuthRepository(
        api = api,
        analytics = analytics,
        deviceIds = FakeDeviceIdStore(deviceId),
        sessions = sessions,
        passwords = FakeSignUpPasswordStore(),
        passwordSaver = passwords,
        connectivity = FakeConnectivityChecker(),
        languages = languages,
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )

    private suspend fun TestScope.signedInRepository() = repository().also { it.logIn("an@example.com", "secret") }

    /** The server writes the email with the code in this language. */
    @Test
    fun `sign up and the code request send the app language`() = runTest {
        val repository = repository()

        repository.signUp("An@Example.com", "secret")
        languages.language = AppLanguage.Vietnamese
        repository.requestCode("an@example.com", CodePurpose.Login)
        repository.signUp("an@example.com", "secret")

        assertEquals(
            listOf(SignUpBody("an@example.com", "secret", "en"), SignUpBody("an@example.com", "secret", "vi")),
            api.signUpBodies,
        )
        assertEquals(listOf(CodeRequestBody("an@example.com", "login", "vi")), api.codeRequests)
    }

    /** The bodies as JSON, with the key the backend reads. */
    @Test
    fun `the language key is in the JSON of both bodies`() {
        val json = Json { explicitNulls = true }

        assertEquals(
            """{"email":"an@example.com","password":"secret","language":"vi"}""",
            json.encodeToString(SignUpBody.serializer(), SignUpBody("an@example.com", "secret", "vi")),
        )
        assertEquals(
            """{"email":"an@example.com","purpose":"login","language":"en"}""",
            json.encodeToString(CodeRequestBody.serializer(), CodeRequestBody("an@example.com", "login", "en")),
        )
    }

    @Test
    fun `auth analytics distinguishes signup from login and ignores refresh and password reset`() = runTest {
        val repository = repository()
        repository.verifySignUp("synthetic@example.com", "123456", "password")
        repository.logIn("synthetic@example.com", "password")
        repository.logInWithCode("synthetic@example.com", "123456")
        api.session = api.session.copy(isNewUser = true)
        repository.signInWithGoogle("synthetic-token")
        repository.refresh()
        repository.resetPassword("synthetic@example.com", "123456", "new-password")
        assertEquals(listOf("sign_up", "login", "login", "sign_up"), tracked.map { it.name })
        assertEquals(listOf("password", "password", "email_code", "google"), tracked.map { it.parameters["method"] })
    }

    private fun assertSignedOut(repository: DefaultAuthRepository) {
        assertNull(repository.user.value)
        assertNull(sessions.session)
        assertNull(repository.current())
    }

    @Test
    fun `a failed startup read is retryable and keeps the stored session`() = runTest {
        val stored = StoredAuthSession("synthetic-refresh-token", api.session.user.toDomain())
        sessions.session = stored
        sessions.readFailure = IOException("Synthetic disk read failure")
        val repository = repository()

        repository.restoreSession()
        advanceUntilIdle()

        assertEquals(SessionRestoration.Failed, repository.restoration.value)
        assertEquals(stored, sessions.session)
        assertEquals(0, sessions.clearCalls)
        assertEquals(0, api.refreshCalls)
        assertNull(repository.user.value)
        assertNull(repository.current())

        sessions.readFailure = null
        repository.restoreSession()
        advanceUntilIdle()

        assertEquals(SessionRestoration.Ready, repository.restoration.value)
        assertEquals(stored.user, repository.user.value)
        assertEquals("access-1", repository.current()?.value)
        assertEquals(1, api.refreshCalls)
        assertEquals(0, sessions.clearCalls)
    }

    @Test
    fun `a startup refresh failure keeps the restored session instead of showing a read error`() = runTest {
        val stored = StoredAuthSession("synthetic-refresh-token", api.session.user.toDomain())
        sessions.session = stored
        api.refreshFailure = authHttp(503, "AUTH_UNAVAILABLE", "Synthetic service outage")
        val repository = repository()
        repository.restoreSession()
        advanceUntilIdle()

        assertEquals(SessionRestoration.Ready, repository.restoration.value)
        assertEquals(stored.user, repository.user.value)
        assertEquals(stored, sessions.session)
        assertEquals(0, sessions.clearCalls)
        assertNull(repository.current())
    }

    @Test
    fun `an invalid refresh token during startup still ends the session`() = runTest {
        sessions.session = StoredAuthSession("synthetic-refresh-token", api.session.user.toDomain())
        api.refreshFailure = authHttp(401, "INVALID_REFRESH_TOKEN", "Synthetic invalid token")
        val repository = repository()
        repository.restoreSession()
        advanceUntilIdle()

        assertEquals(SessionRestoration.Ready, repository.restoration.value)
        assertSignedOut(repository)
    }

    @Test
    fun `repeated startup read failures keep the session and allow further retries`() = runTest {
        val stored = StoredAuthSession("synthetic-refresh-token", api.session.user.toDomain())
        sessions.session = stored
        sessions.readFailure = androidx.datastore.core.CorruptionException("Synthetic corrupt preferences")
        val repository = repository()

        repeat(2) {
            repository.restoreSession()
            advanceUntilIdle()
            assertEquals(SessionRestoration.Failed, repository.restoration.value)
            assertEquals(stored, sessions.session)
        }

        assertEquals(2, sessions.readCalls)
        assertEquals(0, sessions.clearCalls)
    }

    @Test
    fun `multiple startup retries share one read and a successful restore is not repeated`() = runTest {
        sessions.readFailure = IOException("Synthetic disk read failure")
        val repository = repository()
        repository.restoreSession()
        advanceUntilIdle()

        sessions.readFailure = null
        sessions.readGate = CompletableDeferred()
        repeat(5) { repository.restoreSession() }
        runCurrent()
        assertEquals(SessionRestoration.Loading, repository.restoration.value)
        assertEquals(2, sessions.readCalls)

        sessions.readGate?.complete(Unit)
        advanceUntilIdle()
        assertEquals(SessionRestoration.Ready, repository.restoration.value)
        assertNull(repository.user.value)
        repository.restoreSession()
        advanceUntilIdle()
        assertEquals(2, sessions.readCalls)
    }

    @Test
    fun `cancelling the startup read is not reported as a storage failure`() = runTest {
        sessions.readFailure = CancellationException("Synthetic cancellation")
        val repository = repository()
        repository.restoreSession()
        advanceUntilIdle()
        assertEquals(SessionRestoration.Loading, repository.restoration.value)
        assertEquals(0, sessions.clearCalls)

        sessions.readFailure = null
        repository.restoreSession()
        advanceUntilIdle()
        assertEquals(SessionRestoration.Ready, repository.restoration.value)
    }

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

    /**
     * The Sign in screens leave as soon as a user exists, and that cancels the ViewModel that
     * called. The session must still reach the store. Without it, the next refresh and the next
     * app start find no session.
     */
    @Test
    fun `the session is saved when the caller is cancelled during a slow write`() = runTest {
        val repository = repository()
        sessions.writeGate = CompletableDeferred()
        val caller = launch { repository.logIn("an@example.com", "secret") }
        runCurrent()

        caller.cancelAndJoin()
        sessions.writeGate?.complete(Unit)
        advanceUntilIdle()

        assertEquals("refresh-token", sessions.session?.refreshToken)
        assertEquals("an@example.com", repository.user.value?.email)
        assertEquals("access-token", repository.current()?.value)
        assertEquals(listOf("login"), tracked.map { it.name })
    }

    /** A screen that opens for the new user can need the stored session at once. */
    @Test
    fun `the user is published only after the session is in the store`() = runTest {
        val repository = repository()
        sessions.writeGate = CompletableDeferred()
        val signIn = async { repository.logIn("an@example.com", "secret") }
        runCurrent()

        assertNull(repository.user.value)
        assertNull(repository.current())

        sessions.writeGate?.complete(Unit)
        assertTrue(signIn.await() is AppResult.Success)
        assertEquals("an@example.com", repository.user.value?.email)
        assertEquals("refresh-token", sessions.session?.refreshToken)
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
        val repository = signedInRepository()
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
        val repository = signedInRepository()

        repository.logOut()

        assertNull(repository.current())
    }

    /** The answer of the server is not needed, so a slow network does not delay Sign out. */
    @Test
    fun `sign out deletes the local session before the server answers`() = runTest {
        val repository = signedInRepository()
        api.logOutGate = CompletableDeferred()
        val signOut = async { repository.logOut() }
        runCurrent()

        assertEquals(listOf("refresh-token"), api.loggedOutTokens)
        assertSignedOut(repository)

        api.logOutGate?.complete(Unit)
        assertTrue(signOut.await() is AppResult.Success)
    }

    /**
     * Sign out is on a tab, and the Sign in screen replaces the caller as soon as the local
     * session is gone. The work must not stop with the caller. Here the caller leaves while Sign
     * out waits for a refresh.
     */
    @Test
    fun `sign out finishes when the caller leaves the screen`() = runTest {
        val repository = signedInRepository()
        api.refreshGate = CompletableDeferred()
        val refresh = async { repository.refresh() }
        val caller = launch { repository.logOut() }
        runCurrent()
        assertTrue(api.loggedOutTokens.isEmpty())

        caller.cancelAndJoin()
        api.refreshGate?.complete(Unit)
        advanceUntilIdle()

        refresh.await()
        assertSignedOut(repository)
        assertEquals(listOf("refresh-1"), api.loggedOutTokens)
    }

    /**
     * A refresh starts before Sign out and answers after it. Sign out waits for it, so the
     * session is not saved again, and the server gets the newest refresh token.
     */
    @Test
    fun `a refresh that answers after sign out does not bring the session back`() = runTest {
        val repository = signedInRepository()
        api.refreshGate = CompletableDeferred()
        val refresh = async { repository.refresh() }
        runCurrent()
        assertEquals(1, api.refreshCalls)

        val signOut = async { repository.logOut() }
        runCurrent()
        api.refreshGate?.complete(Unit)
        advanceUntilIdle()

        assertTrue(signOut.await() is AppResult.Success)
        refresh.await()
        assertSignedOut(repository)
        assertEquals(listOf("refresh-1"), api.loggedOutTokens)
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

    // --- display name ---------------------------------------------------------------------------

    @Test
    fun `a new name is sent with the token, and it reaches the user and the stored session`() = runTest {
        val repository = signedInRepository()

        val result = repository.updateDisplayName("An")

        assertEquals("An", (result as AppResult.Success).data.displayName)
        assertEquals(listOf(UpdateProfileBody("An")), api.profileUpdates)
        assertEquals(listOf("Bearer access-token"), api.authorizationHeaders)
        assertEquals("An", repository.user.value?.displayName)
        // The stored session keeps its refresh token and gets the new user.
        assertEquals("An", sessions.session?.user?.displayName)
        assertEquals("refresh-token", sessions.session?.refreshToken)
    }

    @Test
    fun `a null name removes the name`() = runTest {
        api.session = api.session.copy(user = api.session.user.copy(displayName = "An"))
        val repository = signedInRepository()
        assertEquals("An", repository.user.value?.displayName)

        val result = repository.updateDisplayName(null)

        assertTrue(result is AppResult.Success)
        assertEquals(listOf(UpdateProfileBody(null)), api.profileUpdates)
        assertNull(repository.user.value?.displayName)
        assertNull(sessions.session?.user?.displayName)
    }

    /** The server reads "no key" as a wrong body. Only a `null` value removes the name. */
    @Test
    fun `the body of a removed name has the key with a null value`() {
        // Built exactly as NetworkModule builds it.
        val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = true
            coerceInputValues = true
        }

        assertEquals(
            """{"displayName":null}""",
            json.encodeToString(UpdateProfileBody.serializer(), UpdateProfileBody(null)),
        )
    }

    @Test
    fun `a name the server refuses keeps the old name`() = runTest {
        val repository = signedInRepository()
        api.updateProfileFailure = authHttp(400, AuthErrorCodes.INVALID_DISPLAY_NAME, "Check your name.")

        val result = repository.updateDisplayName("An")

        val error = (result as AppResult.Failure).error as DomainError.Api
        assertEquals(AuthErrorCodes.INVALID_DISPLAY_NAME, error.code)
        assertNull(repository.user.value?.displayName)
        assertNull(sessions.session?.user?.displayName)
    }

    @Test
    fun `a name with no session sends nothing`() = runTest {
        val repository = repository()

        val result = repository.updateDisplayName("An")

        assertTrue(result is AppResult.Failure)
        assertTrue(api.profileUpdates.isEmpty())
    }

    /** The name is in every session body, so a sign-in on a second phone shows it too. */
    @Test
    fun `the name of a session body reaches the user`() = runTest {
        val json = Json { ignoreUnknownKeys = true }
        api.session = api.session.copy(
            user = json.decodeFromString<AuthUserDto>(
                """{"id":"user_1","email":"an@example.com","hasPassword":true,"hasGoogle":false,"displayName":"An"}""",
            ),
        )

        val repository = signedInRepository()

        assertEquals("An", repository.user.value?.displayName)
    }

    @Test
    fun `delete account sends the token of the session and deletes the local session`() = runTest {
        val repository = signedInRepository()

        val result = repository.deleteAccount()

        assertTrue(result is AppResult.Success)
        assertEquals(listOf("Bearer access-token"), api.authorizationHeaders)
        assertSignedOut(repository)
        assertEquals(AuthNotice.AccountDeleted, repository.pendingNotice.value)
    }

    @Test
    fun `a delete with no answer keeps the session`() = runTest {
        val repository = signedInRepository()
        api.deleteFailure = IOException("connection reset")

        val result = repository.deleteAccount()

        assertEquals(DomainError.Unreachable, (result as AppResult.Failure).error)
        assertEquals("an@example.com", repository.user.value?.email)
        assertEquals("refresh-token", sessions.session?.refreshToken)
        assertNull(repository.pendingNotice.value)
    }

    @Test
    fun `delete account refreshes once when the access token is rejected`() = runTest {
        val repository = signedInRepository()
        api.deleteUnauthenticatedLeft = 1

        val result = repository.deleteAccount()

        assertTrue(result is AppResult.Success)
        assertEquals(1, api.refreshCalls)
        // The second try uses the token of the refresh, not the rejected one.
        assertEquals(listOf("Bearer access-token", "Bearer access-1"), api.authorizationHeaders)
        assertNull(repository.user.value)
    }

    /**
     * The first delete worked on the server, but its answer was lost. The server rejects the
     * second call, because the user and the sessions are gone. The user must end signed out.
     */
    @Test
    fun `a second delete after a lost answer signs the user out`() = runTest {
        val repository = signedInRepository()
        api.deleteFailure = IOException("connection reset")
        assertTrue(repository.deleteAccount() is AppResult.Failure)

        api.deleteFailure = null
        api.deleteUnauthenticatedLeft = 1
        api.refreshFailure =
            authHttp(401, AuthErrorCodes.INVALID_REFRESH_TOKEN, "Your session has ended. Log in again.")
        val second = repository.deleteAccount()

        assertTrue(second is AppResult.Failure)
        assertNull(repository.user.value)
        assertNull(sessions.session)
        // No 204 arrived, so the app does not say that the account was deleted.
        assertNull(repository.pendingNotice.value)
    }

    /**
     * A refresh starts before the delete and answers after it. Its session belongs to a deleted
     * user, so the answer is dropped.
     */
    @Test
    fun `a refresh that answers after the delete does not bring the session back`() = runTest {
        val repository = signedInRepository()
        api.refreshGate = CompletableDeferred()
        val refresh = async { repository.refresh() }
        runCurrent()
        assertEquals(1, api.refreshCalls)

        val delete = async { repository.deleteAccount() }
        runCurrent()
        assertEquals(1, api.deleteCalls)
        api.refreshGate?.complete(Unit)
        advanceUntilIdle()

        assertTrue(delete.await() is AppResult.Success)
        refresh.await()
        assertSignedOut(repository)
        assertEquals(AuthNotice.AccountDeleted, repository.pendingNotice.value)
    }

    @Test
    fun `the delete finishes when the caller leaves the screen`() = runTest {
        val repository = signedInRepository()
        api.deleteGate = CompletableDeferred()
        val caller = launch { repository.deleteAccount() }
        runCurrent()
        assertEquals(1, api.deleteCalls)

        caller.cancelAndJoin()
        api.deleteGate?.complete(Unit)
        advanceUntilIdle()

        assertNull(repository.user.value)
        assertNull(sessions.session)
        assertEquals(AuthNotice.AccountDeleted, repository.pendingNotice.value)
    }

    /**
     * User A confirms the delete with an old token. Before the 401 arrives, A signs out and user
     * B signs in. The refresh then returns B's token. A second try would delete B's account.
     */
    @Test
    fun `a rejected delete is not sent again with the token of another user`() = runTest {
        val repository = signedInRepository()
        api.deleteGate = CompletableDeferred()
        api.deleteUnauthenticatedLeft = 1
        val delete = async { repository.deleteAccount() }
        runCurrent()
        assertEquals(1, api.deleteCalls)

        repository.logOut()
        signInAsAnotherUser(repository)
        api.deleteGate?.complete(Unit)
        advanceUntilIdle()

        assertTrue(delete.await() is AppResult.Failure)
        assertEquals(1, api.deleteCalls)
        assertEquals(OTHER_USER_ID, repository.user.value?.id)
        assertEquals(OTHER_USER_ID, sessions.session?.user?.id)
        assertNull(repository.pendingNotice.value)
        assertFalse(repository.deletingAccount.value)
    }

    /** The same change of user, but the server answers 204 to A's request. B must stay signed in. */
    @Test
    fun `a delete that answers after another user signed in keeps their session`() = runTest {
        val repository = signedInRepository()
        api.deleteGate = CompletableDeferred()
        val delete = async { repository.deleteAccount() }
        runCurrent()

        repository.logOut()
        signInAsAnotherUser(repository)
        api.deleteGate?.complete(Unit)
        advanceUntilIdle()

        assertTrue(delete.await() is AppResult.Success)
        assertEquals(OTHER_USER_ID, repository.user.value?.id)
        assertEquals(OTHER_USER_ID, sessions.session?.user?.id)
        assertEquals(OTHER_USER_ID, repository.current()?.userId)
        assertNull(repository.pendingNotice.value)
    }

    /** Nobody is signed in when the 204 arrives, so the Sign in screen can say what happened. */
    @Test
    fun `a delete that answers after sign out still says that the account was deleted`() = runTest {
        val repository = signedInRepository()
        api.deleteGate = CompletableDeferred()
        val delete = async { repository.deleteAccount() }
        runCurrent()

        repository.logOut()
        api.deleteGate?.complete(Unit)
        advanceUntilIdle()

        assertTrue(delete.await() is AppResult.Success)
        assertNull(repository.user.value)
        assertEquals(AuthNotice.AccountDeleted, repository.pendingNotice.value)
    }

    /**
     * A refresh for user A is on the way. A's account is deleted and user B signs in. Then the
     * server rejects A's refresh token. That answer is about A's session, so B stays signed in.
     */
    @Test
    fun `a rejected refresh of an old session keeps the session of the next user`() = runTest {
        val repository = signedInRepository()
        api.refreshGate = CompletableDeferred()
        val refresh = async { repository.refresh() }
        runCurrent()
        assertEquals(1, api.refreshCalls)

        repository.deleteAccount()
        signInAsAnotherUser(repository)
        api.refreshFailure =
            authHttp(401, AuthErrorCodes.INVALID_REFRESH_TOKEN, "Your session has ended. Log in again.")
        api.refreshGate?.complete(Unit)
        advanceUntilIdle()

        assertNull(refresh.await())
        assertEquals(OTHER_USER_ID, repository.user.value?.id)
        assertEquals(OTHER_USER_ID, sessions.session?.user?.id)
        assertEquals(OTHER_USER_ID, repository.current()?.userId)
    }

    /** A Profile screen that opens during the request reads this flag to disable its actions. */
    @Test
    fun `the delete flag is on while the request runs and off after a failure`() = runTest {
        val repository = signedInRepository()
        api.deleteGate = CompletableDeferred()
        api.deleteFailure = IOException("connection reset")
        assertFalse(repository.deletingAccount.value)

        val delete = async { repository.deleteAccount() }
        runCurrent()
        assertTrue(repository.deletingAccount.value)

        api.deleteGate?.complete(Unit)
        assertTrue(delete.await() is AppResult.Failure)
        assertFalse(repository.deletingAccount.value)
    }

    /** The Profile screen is still showing for a moment after a success. Its actions stay off. */
    @Test
    fun `the delete flag stays on after a success until the next sign-in`() = runTest {
        val repository = signedInRepository()

        repository.deleteAccount()
        assertTrue(repository.deletingAccount.value)

        repository.logIn("an@example.com", "secret")
        assertFalse(repository.deletingAccount.value)
    }

    @Test
    fun `a second delete while one runs sends no request`() = runTest {
        val repository = signedInRepository()
        api.deleteGate = CompletableDeferred()
        val first = async { repository.deleteAccount() }
        runCurrent()

        val second = repository.deleteAccount()

        assertTrue(second is AppResult.Failure)
        assertEquals(1, api.deleteCalls)
        assertTrue(repository.deletingAccount.value)

        api.deleteGate?.complete(Unit)
        assertTrue(first.await() is AppResult.Success)
    }

    /** The refresh inside the delete saves a session. That is not a sign-in, so the flag stays on. */
    @Test
    fun `a refresh during the delete keeps the delete flag on`() = runTest {
        val repository = signedInRepository()
        api.deleteUnauthenticatedLeft = 1
        api.refreshGate = CompletableDeferred()
        val delete = async { repository.deleteAccount() }
        runCurrent()
        assertEquals(1, api.refreshCalls)

        // The second try waits here, after the refresh has saved its session.
        api.deleteGate = CompletableDeferred()
        api.refreshGate?.complete(Unit)
        runCurrent()
        assertEquals(2, api.deleteCalls)
        assertTrue(repository.deletingAccount.value)

        api.deleteGate?.complete(Unit)
        assertTrue(delete.await() is AppResult.Success)
    }

    @Test
    fun `a delete with no session sends nothing`() = runTest {
        val repository = repository()

        val result = repository.deleteAccount()

        assertTrue(result is AppResult.Failure)
        assertEquals(0, api.deleteCalls)
        assertEquals(0, api.refreshCalls)
        assertFalse(repository.deletingAccount.value)
    }

    @Test
    fun `the next sign-in clears the deleted account flag`() = runTest {
        val repository = signedInRepository()
        repository.deleteAccount()
        assertEquals(AuthNotice.AccountDeleted, repository.pendingNotice.value)

        repository.logIn("an@example.com", "secret")

        assertNull(repository.pendingNotice.value)
    }

    @Test
    fun `email sign-up leaves a notice that the account was created`() = runTest {
        val repository = repository()
        sessions.writeGate = CompletableDeferred()
        val signUp = async { repository.verifySignUp("an@example.com", "123456", "secret") }
        runCurrent()

        // Set before the user is published, so Home already sees it when the gate switches.
        assertEquals(AuthNotice.AccountCreated, repository.pendingNotice.value)
        assertNull(repository.user.value)

        sessions.writeGate?.complete(Unit)
        assertTrue(signUp.await() is AppResult.Success)
        assertEquals("an@example.com", repository.user.value?.email)
        assertEquals(AuthNotice.AccountCreated, repository.pendingNotice.value)

        repository.consumePendingNotice(AuthNotice.AccountCreated)
        assertNull(repository.pendingNotice.value)
    }

    @Test
    fun `login, an email code and a password reset leave no created-account notice`() = runTest {
        val repository = repository()
        api.session = api.session.copy(isNewUser = true)

        repository.logIn("an@example.com", "secret")
        assertNull(repository.pendingNotice.value)

        repository.logInWithCode("an@example.com", "123456")
        assertNull(repository.pendingNotice.value)

        repository.resetPassword("an@example.com", "123456", "a new password")
        assertNull(repository.pendingNotice.value)
    }

    @Test
    fun `a google sign-in reports a new user and not an existing one`() = runTest {
        val repository = repository()
        api.session = api.session.copy(isNewUser = true)
        repository.signInWithGoogle("id-token")
        assertEquals(AuthNotice.AccountCreated, repository.pendingNotice.value)

        api.session = api.session.copy(isNewUser = false)
        repository.signInWithGoogle("id-token")
        assertNull(repository.pendingNotice.value)
    }

    @Test
    fun `sign out leaves a notice that is shown once`() = runTest {
        val repository = signedInRepository()
        repository.logOut()
        assertEquals(AuthNotice.SignedOut, repository.pendingNotice.value)

        // The screen that showed a different toast must not clear this one.
        repository.consumePendingNotice(AuthNotice.AccountDeleted)
        assertEquals(AuthNotice.SignedOut, repository.pendingNotice.value)

        repository.consumePendingNotice(AuthNotice.SignedOut)
        assertNull(repository.pendingNotice.value)

        repository.logOut()
        assertNull(repository.pendingNotice.value)
    }

    @Test
    fun `delete leaves a notice that is shown once`() = runTest {
        val repository = signedInRepository()
        repository.deleteAccount()
        assertEquals(AuthNotice.AccountDeleted, repository.pendingNotice.value)

        repository.consumePendingNotice(AuthNotice.AccountDeleted)
        assertNull(repository.pendingNotice.value)
    }

    @Test
    fun `a rejected refresh token leaves no notice`() = runTest {
        val repository = signedInRepository()
        api.meFailuresLeft = 1
        api.meFailure = authHttp(401, AuthErrorCodes.UNAUTHENTICATED, "Log in to continue.")
        api.refreshFailure =
            authHttp(401, AuthErrorCodes.INVALID_REFRESH_TOKEN, "Your session has ended. Log in again.")

        val result = repository.me()

        assertTrue(result is AppResult.Failure)
        assertNull(repository.user.value)
        assertNull(sessions.session)
        assertNull(repository.pendingNotice.value)
    }

    private suspend fun signInAsAnotherUser(repository: DefaultAuthRepository) {
        api.session = api.session.copy(
            accessToken = "access-token-b",
            refreshToken = "refresh-token-b",
            user = api.session.user.copy(id = OTHER_USER_ID, email = "binh@example.com"),
        )
        repository.logIn("binh@example.com", "secret")
    }
}

private const val OTHER_USER_ID = "user_2"
