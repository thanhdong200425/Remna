package com.dong.remna.core.data.network

/**
 * Whether the device currently has a usable internet path.
 *
 * [apiCall] asks it after an `IOException` so "airplane mode" and "the local backend is not
 * running" become different [com.dong.remna.core.common.DomainError]s — a distinction Remna needs
 * more than most apps, because in development the second case is the common one. A failed or
 * unknown lookup must report online, so the app never invents a false offline block.
 */
interface ConnectivityChecker {
    fun hasValidatedInternet(): Boolean
}
