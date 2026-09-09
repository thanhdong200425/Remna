package com.dong.remna.core.data.network

import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Reads [ConnectivityManager]: offline only when Android can see that there is no validated
 * internet. A missing manager, missing capabilities, or a thrown lookup all count as online, so the
 * app never shows "no internet" by accident.
 */
class AndroidConnectivityChecker(private val connectivityManager: ConnectivityManager?) : ConnectivityChecker {
    override fun hasValidatedInternet(): Boolean {
        val manager = connectivityManager ?: return true
        return runCatching {
            val network = manager.activeNetwork ?: return@runCatching false
            val capabilities = manager.getNetworkCapabilities(network) ?: return@runCatching false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(true)
    }
}
