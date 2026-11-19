package com.dong.remna.core.testing

import com.dong.remna.core.data.auth.AuthApi
import com.dong.remna.core.data.auth.AuthUserDto
import com.dong.remna.core.data.auth.CodeRequestBody
import com.dong.remna.core.data.auth.CodeSentDto
import com.dong.remna.core.data.auth.EmailBody
import com.dong.remna.core.data.auth.EmailCheckDto
import com.dong.remna.core.data.auth.EmailCodeBody
import com.dong.remna.core.data.auth.GoogleBody
import com.dong.remna.core.data.auth.PasswordBody
import com.dong.remna.core.data.auth.PasswordResetBody
import com.dong.remna.core.data.auth.RefreshBody
import com.dong.remna.core.data.auth.SessionDto
import com.dong.remna.core.data.auth.SignUpBody
import com.dong.remna.core.data.auth.UpdateProfileBody
import com.dong.remna.core.domain.auth.AuthErrorCodes
import kotlinx.coroutines.CompletableDeferred
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response

/**
 * Auth routes, scripted. HTTP failures are real [HttpException]s so [com.dong.remna.core.data.network.apiCall]
 * maps them the same way production does.
 */
class FakeAuthApi : AuthApi {
    var session: SessionDto = AuthApiFixtures.session
    var next = "password"
    var resendAfterSeconds = 60

    var refreshGate: CompletableDeferred<Unit>? = null
    var refreshFailure: HttpException? = null
    var meFailure: HttpException? = null
    var meFailuresLeft = 0

    /** Holds `POST /auth/logout` open, so a test can do something while the request runs. */
    var logOutGate: CompletableDeferred<Unit>? = null

    /** Holds `DELETE /me` open, so a test can do something while the request runs. */
    var deleteGate: CompletableDeferred<Unit>? = null

    /** Thrown by every `DELETE /me`, after [deleteUnauthenticatedLeft] has run out. */
    var deleteFailure: Throwable? = null

    /** This many `DELETE /me` calls answer `401 UNAUTHENTICATED` first. */
    var deleteUnauthenticatedLeft = 0

    /** Thrown by every `PATCH /me`. */
    var updateProfileFailure: Throwable? = null

    /** The body of every `PATCH /me`. */
    val profileUpdates = mutableListOf<UpdateProfileBody>()

    var refreshCalls = 0
    var meCalls = 0
    var deleteCalls = 0
    val deviceIds = mutableListOf<String>()
    val authorizationHeaders = mutableListOf<String>()

    /** The refresh token of every `POST /auth/logout`. */
    val loggedOutTokens = mutableListOf<String>()

    /** The body of every `POST /auth/signup`. */
    val signUpBodies = mutableListOf<SignUpBody>()

    /** The body of every `POST /auth/code`. */
    val codeRequests = mutableListOf<CodeRequestBody>()

    override suspend fun checkEmail(deviceId: String, body: EmailBody): EmailCheckDto {
        deviceIds += deviceId
        return EmailCheckDto(next)
    }

    override suspend fun signUp(deviceId: String, body: SignUpBody): CodeSentDto {
        deviceIds += deviceId
        signUpBodies += body
        return CodeSentDto(resendAfterSeconds)
    }

    override suspend fun verifySignUp(deviceId: String, body: EmailCodeBody): SessionDto = session(deviceId)

    override suspend fun logIn(deviceId: String, body: PasswordBody): SessionDto = session(deviceId)

    override suspend fun requestCode(deviceId: String, body: CodeRequestBody): CodeSentDto {
        deviceIds += deviceId
        codeRequests += body
        return CodeSentDto(resendAfterSeconds)
    }

    override suspend fun logInWithCode(deviceId: String, body: EmailCodeBody): SessionDto = session(deviceId)

    override suspend fun resetPassword(deviceId: String, body: PasswordResetBody): SessionDto = session(deviceId)

    override suspend fun signInWithGoogle(deviceId: String, body: GoogleBody): SessionDto = session(deviceId)

    override suspend fun refresh(deviceId: String, body: RefreshBody): SessionDto {
        deviceIds += deviceId
        refreshCalls++
        refreshGate?.await()
        refreshFailure?.let { throw it }
        return session.copy(accessToken = "access-$refreshCalls", refreshToken = "refresh-$refreshCalls")
    }

    override suspend fun logOut(deviceId: String, body: RefreshBody): Response<Unit> {
        deviceIds += deviceId
        loggedOutTokens += body.refreshToken
        logOutGate?.await()
        return Response.success(Unit)
    }

    override suspend fun me(authorization: String): AuthUserDto {
        authorizationHeaders += authorization
        meCalls++
        if (meFailuresLeft > 0) {
            meFailuresLeft -= 1
            throw meFailure ?: unauthenticated()
        }
        return session.user
    }

    /** Like the server: the user of the session, with the name of the body. */
    override suspend fun updateProfile(authorization: String, body: UpdateProfileBody): AuthUserDto {
        authorizationHeaders += authorization
        profileUpdates += body
        updateProfileFailure?.let { throw it }
        return session.user.copy(displayName = body.displayName)
    }

    override suspend fun deleteAccount(authorization: String) {
        authorizationHeaders += authorization
        deleteCalls++
        deleteGate?.await()
        if (deleteUnauthenticatedLeft > 0) {
            deleteUnauthenticatedLeft -= 1
            throw unauthenticated()
        }
        deleteFailure?.let { throw it }
    }

    private fun session(deviceId: String): SessionDto {
        deviceIds += deviceId
        return session
    }
}

fun authHttp(status: Int, code: String, message: String, retryAfter: String? = null): HttpException {
    val body = """{"code":"$code","message":"$message"}"""
        .toResponseBody("application/json".toMediaType())
    val builder = okhttp3.Response.Builder()
        .request(okhttp3.Request.Builder().url("http://localhost/").build())
        .protocol(okhttp3.Protocol.HTTP_1_1)
        .code(status)
        .message("error")
        .body(body)
    if (retryAfter != null) builder.header("Retry-After", retryAfter)
    return HttpException(Response.error<Any>(body, builder.build()))
}

private fun unauthenticated() = authHttp(401, AuthErrorCodes.UNAUTHENTICATED, "Log in to continue.")

object AuthApiFixtures {
    val user = AuthUserDto(
        id = "user_1",
        email = "an@example.com",
        hasPassword = true,
        hasGoogle = false,
    )

    val session = SessionDto(
        accessToken = "access-token",
        accessTokenExpiresIn = 900,
        refreshToken = "refresh-token",
        refreshTokenExpiresIn = 5_184_000,
        user = user,
    )

    const val SESSION_JSON = """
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
    """
}
