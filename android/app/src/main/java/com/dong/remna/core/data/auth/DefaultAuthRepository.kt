package com.dong.remna.core.data.auth

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.RemnaDispatcher
import com.dong.remna.core.common.flatMap
import com.dong.remna.core.common.map
import com.dong.remna.core.data.network.ConnectivityChecker
import com.dong.remna.core.data.network.apiCall
import com.dong.remna.core.data.network.bearer
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.analytics.track
import com.dong.remna.core.domain.auth.AuthErrorCodes
import com.dong.remna.core.domain.auth.AuthNotice
import com.dong.remna.core.domain.auth.AuthRepository
import com.dong.remna.core.domain.auth.AuthSessionStore
import com.dong.remna.core.domain.auth.AuthUser
import com.dong.remna.core.domain.auth.CodePurpose
import com.dong.remna.core.domain.auth.CodeSent
import com.dong.remna.core.domain.auth.DeviceIdStore
import com.dong.remna.core.domain.auth.EmailNext
import com.dong.remna.core.domain.auth.PasswordSaver
import com.dong.remna.core.domain.auth.SessionRestoration
import com.dong.remna.core.domain.auth.SignUpPasswordStore
import com.dong.remna.core.domain.auth.StoredAuthSession
import com.dong.remna.core.domain.auth.normalizeEmail
import com.dong.remna.core.domain.language.AppLanguageRepository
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
 * Sign up and the code request send the app language, so the server writes the email with the
 * code in that language.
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
    private val languages: AppLanguageRepository,
    private val analytics: AnalyticsTracker = AnalyticsTracker.None,
    @param:Dispatcher(RemnaDispatcher.IO) private val ioDispatcher: CoroutineDispatcher,
) : AuthRepository,
    AccessTokenProvider {

    private val appScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val refreshMutex = Mutex()
    private var refreshInFlight: Deferred<AppResult<AuthUser>>? = null

    /**
     * Held for every change of the session, so a check and the change after it are one step.
     * It is never held during a network call.
     */
    private val sessionMutex = Mutex()

    /**
     * Goes up each time a session starts or ends. A refresh does not change it, because the
     * session stays the same one. A request compares the value before and after to learn if its
     * session is still there. Read and written only under [sessionMutex].
     */
    private var sessionEpoch = 0
    private val restoreRunning = AtomicBoolean(false)

    @Volatile
    private var accessToken: AccessToken? = null

    private val _user = MutableStateFlow<AuthUser?>(null)
    override val user: StateFlow<AuthUser?> = _user.asStateFlow()

    private val _restoration = MutableStateFlow(SessionRestoration.Loading)
    override val restoration: StateFlow<SessionRestoration> = _restoration.asStateFlow()

    private val _pendingNotice = MutableStateFlow<AuthNotice?>(null)
    override val pendingNotice: StateFlow<AuthNotice?> = _pendingNotice.asStateFlow()

    private val _deletingAccount = MutableStateFlow(false)
    override val deletingAccount: StateFlow<Boolean> = _deletingAccount.asStateFlow()

    override fun restoreSession() {
        if (!restoreRunning.compareAndSet(false, true)) return
        if (_restoration.value == SessionRestoration.Ready) {
            restoreRunning.set(false)
            return
        }
        _restoration.value = SessionRestoration.Loading
        appScope.launch {
            var readFailed = false
            try {
                val stored = sessions.read()
                if (stored != null) _user.value = stored.user
                _restoration.value = SessionRestoration.Ready
                if (stored != null) refreshSingleFlight()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // A read failure does not prove there is no session. Keep the bytes and the
                // local draft; publishing SignedOut here would trigger their cleanup.
                readFailed = true
            } finally {
                // Make a retry possible before publishing the retry action to the UI.
                restoreRunning.set(false)
                if (readFailed) _restoration.value = SessionRestoration.Failed
            }
        }
    }

    override suspend fun checkEmail(email: String): AppResult<EmailNext> = authCall {
        val dto = api.checkEmail(deviceIds.getOrCreate(), EmailBody(normalizeEmail(email)))
        dto.toEmailNext() ?: error("Unexpected email/check next: ${dto.next}")
    }

    override suspend fun signUp(email: String, password: String): AppResult<CodeSent> = authCall {
        api.signUp(
            deviceIds.getOrCreate(),
            SignUpBody(normalizeEmail(email), password, languages.current().tag),
        ).toDomain()
    }

    override suspend fun verifySignUp(email: String, code: String, password: String): AppResult<AuthUser> =
        acceptSession(
            authCall {
                api.verifySignUp(deviceIds.getOrCreate(), EmailCodeBody(normalizeEmail(email), code))
            },
            password,
            accountCreated = true,
            method = AnalyticsEvent.AuthMethod.Password,
        )

    override suspend fun logIn(email: String, password: String): AppResult<AuthUser> = acceptSession(
        authCall { api.logIn(deviceIds.getOrCreate(), PasswordBody(normalizeEmail(email), password)) },
        password,
        method = AnalyticsEvent.AuthMethod.Password,
    )

    override suspend fun requestCode(email: String, purpose: CodePurpose): AppResult<CodeSent> = authCall {
        api.requestCode(
            deviceIds.getOrCreate(),
            CodeRequestBody(normalizeEmail(email), purpose.toWire(), languages.current().tag),
        ).toDomain()
    }

    override suspend fun logInWithCode(email: String, code: String): AppResult<AuthUser> = acceptSession(
        authCall { api.logInWithCode(deviceIds.getOrCreate(), EmailCodeBody(normalizeEmail(email), code)) },
        method = AnalyticsEvent.AuthMethod.EmailCode,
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

    override suspend fun signInWithGoogle(idToken: String): AppResult<AuthUser> {
        val result = authCall { api.signInWithGoogle(deviceIds.getOrCreate(), GoogleBody(idToken)) }
        val created = (result as? AppResult.Success)?.data?.isNewUser == true
        return acceptSession(result, accountCreated = created, method = AnalyticsEvent.AuthMethod.Google)
    }

    override fun consumePendingNotice(notice: AuthNotice) {
        _pendingNotice.compareAndSet(notice, null)
    }

    /**
     * The local session is deleted first, and the server is told after.
     *
     * Why: the user asked to be signed out on this phone, and a slow or missing network must not
     * delay that. It also means nothing is deleted after the wait for the server, when another
     * user can already be signed in.
     *
     * The work runs on [appScope]. The Sign in screen replaces the caller as soon as the local
     * session is gone, and the request must still be sent then.
     */
    override suspend fun logOut(): AppResult<Unit> = appScopeAsync {
        // The answer of a running refresh has a new refresh token. Waiting gives that token to
        // the request below, so the server ends the newest session.
        awaitRefreshInFlight()
        val token = sessionMutex.withLock {
            val refresh = sessions.read()?.refreshToken
            // Before endSession, so the Sign in screen already sees it when the user becomes null.
            // A rejected refresh calls endSession and does not come through here.
            if (_user.value != null) _pendingNotice.value = AuthNotice.SignedOut
            endSession()
            refresh
        }
        if (token != null) {
            // Best effort. An unknown token is already 204.
            apiCall(connectivity) { api.logOut(deviceIds.getOrCreate(), RefreshBody(token)) }
        }
        AppResult.Success(Unit)
    }.await()

    override suspend fun me(): AppResult<AuthUser> = authorized { bearer ->
        api.me(bearer).toDomain()
    }

    /**
     * The new user is saved only when the session is still the one the request was sent for, like
     * the answer of a refresh. The stored session keeps its refresh token and gets the new user.
     */
    override suspend fun updateDisplayName(name: String?): AppResult<AuthUser> {
        val (owner, epoch) = sessionMutex.withLock { _user.value?.id to sessionEpoch }
        if (owner == null) return failure("no session")
        val result = authorized(onlyFor = owner) { bearer ->
            api.updateProfile(bearer, UpdateProfileBody(name)).toDomain()
        }
        return sessionMutex.withLock {
            when {
                result is AppResult.Failure -> result

                epoch != sessionEpoch -> failure("the session changed")

                else -> result.map { user ->
                    sessions.read()?.let { stored -> sessions.write(stored.copy(user = user)) }
                    _user.value = user
                    user
                }
            }
        }
    }

    /**
     * The work runs on [appScope], so a caller that leaves cancels only its own wait.
     *
     * Why: the user has confirmed, and the delete cannot be undone. A request that stops in the
     * middle can leave an account that is deleted on the server with a session on this phone.
     */
    override suspend fun deleteAccount(): AppResult<Unit> {
        // Set here and not in the work below, so a second call right after this one sees it.
        if (!_deletingAccount.compareAndSet(expect = false, update = true)) {
            return failure("a delete is already running")
        }
        return appScopeAsync { deleteAccountNow() }.await()
    }

    /**
     * The request, its second try and the local delete are all for the user who confirmed.
     *
     * Why: the session can change while the request is on the way. User A signs out and user B
     * signs in. Without the checks, the second try deletes B's account with B's token, or A's
     * `204` signs B out.
     */
    private suspend fun deleteAccountNow(): AppResult<Unit> {
        val (owner, epoch) = sessionMutex.withLock { _user.value?.id to sessionEpoch }
        val result = if (owner == null) {
            failure("no session")
        } else {
            authorized(onlyFor = owner) { bearer -> api.deleteAccount(bearer) }
        }
        sessionMutex.withLock {
            val current = _user.value
            when {
                // The user can try again, so the flag goes off. Not when the session changed:
                // the flag then belongs to the next session, which has already reset it.
                result is AppResult.Failure -> if (epoch == sessionEpoch) _deletingAccount.value = false

                // Skipped only when another user is signed in now. Their session stays.
                current == null || current.id == owner -> {
                    // Set before endSession(): the Sign in screen opens when the user becomes
                    // null, and it must already see this value. This replaces a SignedOut notice
                    // when the user signed out while the delete was still on the way.
                    _pendingNotice.value = AuthNotice.AccountDeleted
                    // Stays on until the next sign-in. The Profile screen is still showing for a
                    // moment, and its actions must not come back.
                    _deletingAccount.value = true
                    endSession()
                }
            }
        }
        return result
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
     *
     * With [onlyFor], the call is sent only with a token of that user. `TokenAuthenticator` has
     * the same rule for product routes.
     */
    private suspend fun <T> authorized(onlyFor: String? = null, block: suspend (bearer: String) -> T): AppResult<T> {
        // Both tries go through here, so the rule about the user cannot be skipped for one of them.
        suspend fun send(token: AccessToken?): AppResult<T> = when {
            token == null -> failure("no access token")
            onlyFor != null && token.userId != onlyFor -> failure("the session changed")
            else -> authCall { block(bearer(token.value)) }
        }

        val refreshedFirst = accessToken == null
        if (refreshedFirst) {
            val refreshed = refreshSingleFlight()
            if (refreshed is AppResult.Failure) return refreshed
        }
        val first = send(accessToken)
        if (refreshedFirst || !first.isUnauthenticated()) return first
        val refreshed = refreshSingleFlight()
        if (refreshed is AppResult.Failure) return refreshed
        return send(accessToken)
    }

    /**
     * Every caller awaits the same [Deferred]. The work runs on [appScope], so a caller that leaves
     * cancels only its own wait. The refresh keeps running and later callers join it.
     */
    private suspend fun refreshSingleFlight(): AppResult<AuthUser> {
        val task = refreshMutex.withLock {
            refreshInFlight?.takeIf { it.isActive }
                ?: appScopeAsync { performRefresh() }.also { refreshInFlight = it }
        }
        return task.await()
    }

    /**
     * Returns when no refresh is running. A refresh that starts later is not waited for, and it
     * does not have to be: [performRefresh] drops an answer for a session that has ended.
     *
     * Do not call it under [sessionMutex]. The refresh needs that lock to finish.
     */
    private suspend fun awaitRefreshInFlight() {
        refreshMutex.withLock { refreshInFlight }?.join()
    }

    /**
     * Starts [block] on [appScope], with an unexpected exception returned as a value.
     *
     * The session store can throw, for example when the Keystore fails. Without this, every caller
     * waiting on the result would get that exception, and a repository must not throw across a
     * layer boundary.
     */
    private fun <T> appScopeAsync(block: suspend () -> AppResult<T>): Deferred<AppResult<T>> = appScope.async {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            AppResult.Failure(DomainError.Unknown(e))
        }
    }

    /**
     * The answer is used only when the session is still the one that the request was sent for.
     *
     * Why: the session can end, or the next user can sign in, while the request is on the way.
     * Without the check, a late answer saves a session again after Sign out or Delete account,
     * or a rejected token of the last user signs the next user out.
     */
    private suspend fun performRefresh(): AppResult<AuthUser> {
        val (stored, epoch) = sessionMutex.withLock { sessions.read() to sessionEpoch }
        if (stored == null) return failure("no refresh token")
        val result = authCall { api.refresh(deviceIds.getOrCreate(), RefreshBody(stored.refreshToken)) }
        return sessionMutex.withLock {
            when {
                epoch != sessionEpoch -> failure("the session changed")

                result is AppResult.Failure && result.error.isInvalidRefreshToken() -> {
                    endSession()
                    result
                }

                else -> result.map { saveSession(it) }
            }
        }
    }

    /**
     * The session of a sign-in is saved on [appScope], so a caller that leaves does not stop it.
     *
     * Why: the Sign in screens are removed as soon as a user exists, and that cancels the
     * ViewModel that called. A save in the caller's scope can be cut off before the session
     * reaches the store. The app then looks signed in, but the next refresh and the next app
     * start find no session.
     */
    private suspend fun acceptSession(
        result: AppResult<SessionDto>,
        password: String? = null,
        accountCreated: Boolean = false,
        method: AnalyticsEvent.AuthMethod? = null,
    ): AppResult<AuthUser> = result
        .flatMap { dto ->
            appScopeAsync {
                AppResult.Success(
                    sessionMutex.withLock {
                        val user = startSession(dto, accountCreated)
                        if (method != null) analytics.track(AnalyticsEvent.auth(method, accountCreated))
                        user
                    },
                )
            }.await()
        }
        .map { user ->
            // Not under the lock: Credential Manager can wait for the user here.
            if (!password.isNullOrEmpty()) passwordSaver.save(user.email, password)
            user
        }

    /**
     * A sign-in: a new session starts. Call only under [sessionMutex].
     *
     * [accountCreated] is true for email sign-up, and for Google when `isNewUser` was true.
     * Login, an email code, a password reset and an existing Google user pass false, so they
     * clear whatever notice was waiting. The notice is set before [saveSession] publishes the
     * user.
     */
    private suspend fun startSession(dto: SessionDto, accountCreated: Boolean): AuthUser {
        sessionEpoch++
        _pendingNotice.value = if (accountCreated) AuthNotice.AccountCreated else null
        _deletingAccount.value = false
        return saveSession(dto)
    }

    /**
     * Saves the tokens and the user of [dto]. A refresh calls it directly, because the session
     * stays the same one. Call only under [sessionMutex].
     */
    private suspend fun saveSession(dto: SessionDto): AuthUser {
        val user = dto.user.toDomain()
        // The store first, the user last. Screens open when the user is set, and the session
        // must be on disk by then.
        sessions.write(StoredAuthSession(refreshToken = dto.refreshToken, user = user))
        passwords.clear()
        accessToken = AccessToken(value = dto.accessToken, userId = user.id)
        _user.value = user
        return user
    }

    /**
     * Call only under [sessionMutex]. Does not clear [pendingNotice]: the caller sets that
     * first, and the Sign in screen has to see it when [user] becomes null.
     */
    private suspend fun endSession() {
        sessionEpoch++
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

/** A failure that comes from the state of this class, not from the server. */
private fun failure(reason: String): AppResult<Nothing> =
    AppResult.Failure(DomainError.Unknown(IllegalStateException(reason)))

private fun AppResult<*>.isUnauthenticated(): Boolean {
    val error = (this as? AppResult.Failure)?.error as? DomainError.Api ?: return false
    return error.code == AuthErrorCodes.UNAUTHENTICATED
}

private fun DomainError.isInvalidRefreshToken(): Boolean =
    this is DomainError.Api && code == AuthErrorCodes.INVALID_REFRESH_TOKEN
