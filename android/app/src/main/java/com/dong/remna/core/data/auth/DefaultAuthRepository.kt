package com.dong.remna.core.data.auth

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.RemnaDispatcher
import com.dong.remna.core.common.flatMap
import com.dong.remna.core.common.map
import com.dong.remna.core.data.network.ConnectivityChecker
import com.dong.remna.core.data.network.apiCall
import com.dong.remna.core.domain.auth.AuthErrorCodes
import com.dong.remna.core.domain.auth.AuthRepository
import com.dong.remna.core.domain.auth.AuthSessionStore
import com.dong.remna.core.domain.auth.AuthUser
import com.dong.remna.core.domain.auth.CodePurpose
import com.dong.remna.core.domain.auth.CodeSent
import com.dong.remna.core.domain.auth.DeviceIdStore
import com.dong.remna.core.domain.auth.EmailNext
import com.dong.remna.core.domain.auth.PasswordSaver
import com.dong.remna.core.domain.auth.SignUpPasswordStore
import com.dong.remna.core.domain.auth.StoredAuthSession
import com.dong.remna.core.domain.auth.normalizeEmail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sessions, refresh, and the auth routes.
 *
 * Two rules from the contract are easy to get wrong, and both live here:
 *
 * - Only one refresh runs at a time. Two parallel refreshes with the same token revoke the
 *   session, because the server treats the loser as reuse.
 * - `401 UNAUTHENTICATED` refreshes once and retries the call once. `401 INVALID_REFRESH_TOKEN`
 *   deletes the stored token. Any other refresh failure keeps it, so a dead network does not
 *   sign the user out.
 *
 * The access token is the [accessToken] field. It is not written by [AuthSessionStore].
 *
 * Product routes do not call this class. They get the token through [AccessTokenProvider], which
 * the OkHttp client reads.
 */
@Singleton
class DefaultAuthRepository
@Inject
constructor(
    private val api: AuthApi,
    private val deviceIds: DeviceIdStore,
    private val sessions: AuthSessionStore,
    private val passwords: SignUpPasswordStore,
    private val passwordSaver: PasswordSaver,
    private val connectivity: ConnectivityChecker,
    @param:Dispatcher(RemnaDispatcher.IO) private val ioDispatcher: CoroutineDispatcher,
) : AuthRepository,
    AccessTokenProvider {

    private val appScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val refreshMutex = Mutex()
    private var refreshInFlight: Deferred<AppResult<AuthUser>>? = null
    private val restoreStarted = AtomicBoolean(false)

    @Volatile
    private var accessToken: AccessToken? = null

    private val _user = MutableStateFlow<AuthUser?>(null)
    override val user: StateFlow<AuthUser?> = _user.asStateFlow()

    private val _restored = MutableStateFlow(false)
    override val restored: StateFlow<Boolean> = _restored.asStateFlow()

    private val _accountDeleted = MutableStateFlow(false)
    override val accountDeleted: StateFlow<Boolean> = _accountDeleted.asStateFlow()

    override fun restoreSession() {
        if (!restoreStarted.compareAndSet(false, true)) return
        appScope.launch {
            val stored = sessions.read()
            if (stored != null) _user.value = stored.user
            _restored.value = true
            if (stored != null) refreshSingleFlight()
        }
    }

    override suspend fun checkEmail(email: String): AppResult<EmailNext> = authCall {
        val dto = api.checkEmail(deviceIds.getOrCreate(), EmailBody(normalizeEmail(email)))
        dto.toEmailNext() ?: error("Unexpected email/check next: ${dto.next}")
    }

    override suspend fun signUp(email: String, password: String): AppResult<CodeSent> = authCall {
        api.signUp(deviceIds.getOrCreate(), PasswordBody(normalizeEmail(email), password)).toDomain()
    }

    override suspend fun verifySignUp(email: String, code: String, password: String): AppResult<AuthUser> =
        acceptSession(
            authCall {
                api.verifySignUp(deviceIds.getOrCreate(), EmailCodeBody(normalizeEmail(email), code))
            },
            password,
        )

    override suspend fun logIn(email: String, password: String): AppResult<AuthUser> = acceptSession(
        authCall { api.logIn(deviceIds.getOrCreate(), PasswordBody(normalizeEmail(email), password)) },
        password,
    )

    override suspend fun requestCode(email: String, purpose: CodePurpose): AppResult<CodeSent> = authCall {
        api.requestCode(
            deviceIds.getOrCreate(),
            CodeRequestBody(normalizeEmail(email), purpose.toWire()),
        ).toDomain()
    }

    override suspend fun logInWithCode(email: String, code: String): AppResult<AuthUser> = acceptSession(
        authCall { api.logInWithCode(deviceIds.getOrCreate(), EmailCodeBody(normalizeEmail(email), code)) },
    )

    override suspend fun resetPassword(email: String, code: String, newPassword: String): AppResult<AuthUser> =
        acceptSession(
            authCall {
                api.resetPassword(
                    deviceIds.getOrCreate(),
                    PasswordResetBody(normalizeEmail(email), code, newPassword),
                )
            },
            newPassword,
        )

    override suspend fun signInWithGoogle(idToken: String): AppResult<AuthUser> = acceptSession(
        authCall { api.signInWithGoogle(deviceIds.getOrCreate(), GoogleBody(idToken)) },
    )

    override suspend fun logOut(): AppResult<Unit> = withContext(ioDispatcher) {
        val token = sessions.read()?.refreshToken
        if (token != null) {
            // Best effort. An unknown token is already 204, and a missing network must not keep
            // the local session: the user asked to be signed out on this phone.
            apiCall(connectivity) { api.logOut(deviceIds.getOrCreate(), RefreshBody(token)) }
        }
        clearLocal()
        AppResult.Success(Unit)
    }

    override suspend fun me(): AppResult<AuthUser> = authorized { bearer ->
        api.me(bearer).toDomain()
    }

    /**
     * The work runs on [appScope], so a caller that leaves cancels only its own wait.
     *
     * Why: the user has confirmed, and the delete cannot be undone. A request that stops in the
     * middle can leave an account that is deleted on the server with a session on this phone.
     */
    override suspend fun deleteAccount(): AppResult<Unit> = appScope.async { deleteAccountAsValue() }.await()

    /** An unexpected exception is returned as a value, for the same reason as in [refreshAsValue]. */
    private suspend fun deleteAccountAsValue(): AppResult<Unit> = try {
        val result = authorized { bearer -> api.deleteAccount(bearer) }
        if (result is AppResult.Success) {
            // A refresh that started before the delete can still answer with a session. It would
            // save the deleted user again, so the local delete waits for it.
            refreshMutex.withLock { refreshInFlight }?.join()
            // Set before clearLocal(): the Sign in screen opens when the user becomes null, and
            // it must already see this value.
            _accountDeleted.value = true
            clearLocal()
        }
        result
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        AppResult.Failure(DomainError.Unknown(e))
    }

    override fun current(): AccessToken? = accessToken

    /** Joins a refresh that is already running, so product routes never start a second one. */
    override suspend fun refresh(): AccessToken? = if (refreshSingleFlight() is AppResult.Success) accessToken else null

    /**
     * Calls that send a bearer token.
     *
     * No token yet, or `UNAUTHENTICATED`: refresh once, then try the call once. A second 401 is
     * returned as itself. Refresh failure is returned as itself, and only `INVALID_REFRESH_TOKEN`
     * has cleared the session by then.
     */
    private suspend fun <T> authorized(block: suspend (bearer: String) -> T): AppResult<T> {
        var alreadyRefreshed = false
        var token = accessToken?.value
        if (token == null) {
            val refreshed = refreshSingleFlight()
            if (refreshed is AppResult.Failure) return refreshed
            token = accessToken?.value
            alreadyRefreshed = true
        }
        val current = token ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("no access token")))
        val first = authCall { block("Bearer $current") }
        if (!first.isUnauthenticated() || alreadyRefreshed) return first
        val refreshed = refreshSingleFlight()
        if (refreshed is AppResult.Failure) return refreshed
        val next = accessToken?.value ?: return refreshed.map { error("missing access token after refresh") }
        return authCall { block("Bearer $next") }
    }

    /**
     * Every caller awaits the same [Deferred]. The work runs on [appScope], so a caller that leaves
     * cancels only its own wait. The refresh keeps running and later callers join it.
     */
    private suspend fun refreshSingleFlight(): AppResult<AuthUser> {
        val task = refreshMutex.withLock {
            refreshInFlight?.takeIf { it.isActive }
                ?: appScope.async { refreshAsValue() }.also { refreshInFlight = it }
        }
        return task.await()
    }

    /**
     * [performRefresh], with an unexpected exception returned as a value.
     *
     * The session store can throw, for example when the Keystore fails. Without this, every caller
     * waiting on the refresh would get that exception, and a repository must not throw across a
     * layer boundary.
     */
    private suspend fun refreshAsValue(): AppResult<AuthUser> = try {
        performRefresh()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        AppResult.Failure(DomainError.Unknown(e))
    }

    private suspend fun performRefresh(): AppResult<AuthUser> {
        val stored = sessions.read()
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("no refresh token")))
        val result = authCall { api.refresh(deviceIds.getOrCreate(), RefreshBody(stored.refreshToken)) }
        if (result is AppResult.Failure && result.error.isInvalidRefreshToken()) {
            clearLocal()
            return result
        }
        return acceptSession(result)
    }

    private suspend fun acceptSession(result: AppResult<SessionDto>, password: String? = null): AppResult<AuthUser> =
        result.map { dto ->
            val user = dto.user.toDomain()
            accessToken = AccessToken(value = dto.accessToken, userId = user.id)
            _accountDeleted.value = false
            _user.value = user
            sessions.write(StoredAuthSession(refreshToken = dto.refreshToken, user = user))
            passwords.clear()
            if (!password.isNullOrEmpty()) passwordSaver.save(user.email, password)
            user
        }

    private suspend fun clearLocal() {
        accessToken = null
        _user.value = null
        sessions.clear()
        passwords.clear()
    }

    private suspend fun <T> authCall(block: suspend () -> T): AppResult<T> = withContext(ioDispatcher) {
        apiCall(connectivity, block).flatMap { value ->
            AppResult.Success(value)
        }
    }
}

private fun AppResult<*>.isUnauthenticated(): Boolean {
    val error = (this as? AppResult.Failure)?.error as? DomainError.Api ?: return false
    return error.code == AuthErrorCodes.UNAUTHENTICATED
}

private fun DomainError.isInvalidRefreshToken(): Boolean =
    this is DomainError.Api && code == AuthErrorCodes.INVALID_REFRESH_TOKEN
