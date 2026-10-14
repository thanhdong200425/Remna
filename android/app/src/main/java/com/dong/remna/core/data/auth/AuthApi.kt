package com.dong.remna.core.data.auth

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST

/**
 * Auth routes, `GET /me`, `PATCH /me` and `DELETE /me`. Not part of [com.dong.remna.core.data.network.RemnaApi]: that interface
 * uses the client that adds the access token, and that client reads the token from the auth
 * repository. The auth repository cannot depend on its own reader, so the three `/me` routes are
 * here and get the token as a parameter.
 *
 * Every auth method takes [deviceId] explicitly. There is no interceptor adding it, so a
 * product call cannot pick the header up by sharing the client.
 */
interface AuthApi {
    @POST("auth/email/check")
    suspend fun checkEmail(@Header("X-Remna-Device-Id") deviceId: String, @Body body: EmailBody): EmailCheckDto

    @POST("auth/signup")
    suspend fun signUp(@Header("X-Remna-Device-Id") deviceId: String, @Body body: PasswordBody): CodeSentDto

    @POST("auth/signup/verify")
    suspend fun verifySignUp(@Header("X-Remna-Device-Id") deviceId: String, @Body body: EmailCodeBody): SessionDto

    @POST("auth/login")
    suspend fun logIn(@Header("X-Remna-Device-Id") deviceId: String, @Body body: PasswordBody): SessionDto

    @POST("auth/code")
    suspend fun requestCode(@Header("X-Remna-Device-Id") deviceId: String, @Body body: CodeRequestBody): CodeSentDto

    @POST("auth/code/login")
    suspend fun logInWithCode(@Header("X-Remna-Device-Id") deviceId: String, @Body body: EmailCodeBody): SessionDto

    @POST("auth/password/reset")
    suspend fun resetPassword(@Header("X-Remna-Device-Id") deviceId: String, @Body body: PasswordResetBody): SessionDto

    @POST("auth/google")
    suspend fun signInWithGoogle(@Header("X-Remna-Device-Id") deviceId: String, @Body body: GoogleBody): SessionDto

    @POST("auth/refresh")
    suspend fun refresh(@Header("X-Remna-Device-Id") deviceId: String, @Body body: RefreshBody): SessionDto

    /** 204 with no body, including for an unknown token. */
    @POST("auth/logout")
    suspend fun logOut(@Header("X-Remna-Device-Id") deviceId: String, @Body body: RefreshBody): Response<Unit>

    @GET("me")
    suspend fun me(@Header("Authorization") authorization: String): AuthUserDto

    /** Sets or removes the display name. Answers the user as `GET /me` does. */
    @PATCH("me")
    suspend fun updateProfile(
        @Header("Authorization") authorization: String,
        @Body body: UpdateProfileBody,
    ): AuthUserDto

    /** 204 with no body. The server deletes the user, the sessions, the saved items and the screenshots. */
    @DELETE("me")
    suspend fun deleteAccount(@Header("Authorization") authorization: String)
}
