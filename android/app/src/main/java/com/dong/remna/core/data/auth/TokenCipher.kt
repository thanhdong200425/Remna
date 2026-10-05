package com.dong.remna.core.data.auth

/**
 * Turns the refresh-token string into ciphertext and back.
 *
 * The Android Keystore holds the key. DataStore holds only what [encrypt] returns.
 */
interface TokenCipher {
    fun encrypt(plaintext: String): String

    /** Null when the ciphertext cannot be opened. The caller keeps the stored bytes. */
    fun decrypt(ciphertext: String): String?
}
