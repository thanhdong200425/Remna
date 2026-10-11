package com.dong.remna.core.data.auth

/**
 * The access token for product routes. [com.dong.remna.core.data.network.BearerInterceptor] and
 * [com.dong.remna.core.data.network.TokenAuthenticator] read it.
 *
 * An interface, so the network layer does not depend on the whole auth repository.
 */
interface AccessTokenProvider {
    /** The access token in memory, or null. */
    fun current(): AccessToken?

    /**
     * Runs the single-flight refresh and returns the new access token.
     *
     * Null when no session is stored or the refresh failed.
     */
    suspend fun refresh(): AccessToken?
}

/**
 * An access token and the user it belongs to.
 *
 * [userId] is here so a request can remember who sent it. A request of one user must never be
 * sent again with the token of the next user.
 *
 * Not a data class: the generated `toString()` would print [value], and a token must not reach a
 * log.
 */
class AccessToken(val value: String, val userId: String) {
    override fun toString(): String = "AccessToken(userId=$userId)"
}
