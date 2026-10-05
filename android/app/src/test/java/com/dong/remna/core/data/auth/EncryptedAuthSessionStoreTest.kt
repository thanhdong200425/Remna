package com.dong.remna.core.data.auth

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dong.remna.core.domain.auth.AuthUser
import com.dong.remna.core.domain.auth.StoredAuthSession
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EncryptedAuthSessionStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val json = Json { ignoreUnknownKeys = true }
    private val user = AuthUser("user_1", "an@example.com", hasPassword = true, hasGoogle = false)

    @Test
    fun `the refresh token is stored as ciphertext and reads back`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { temporaryFolder.newFile("remna_preferences.preferences_pb") },
        )
        val store = EncryptedAuthSessionStore(dataStore, PrefixCipher, json)

        store.write(StoredAuthSession(refreshToken = "refresh-token", user = user))

        val raw = dataStore.data.first()[stringPreferencesKey("auth_session")]
        assertTrue(raw!!.startsWith("enc:"))
        assertTrue("access tokens are not stored" !in raw && "access-token" !in raw)
        assertEquals("refresh-token", store.read()?.refreshToken)
        assertEquals("an@example.com", store.read()?.user?.email)

        store.clear()
        assertNull(store.read())
    }

    @Test
    fun `the device id is created once`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { temporaryFolder.newFile("device.preferences_pb") },
        )
        val store = DataStoreDeviceIdStore(dataStore)

        val first = store.getOrCreate()
        assertEquals(first, store.getOrCreate())
    }
}

/** Not the Keystore. Proves the store writes ciphertext rather than the token. */
private object PrefixCipher : TokenCipher {
    override fun encrypt(plaintext: String): String = "enc:$plaintext"

    override fun decrypt(ciphertext: String): String? =
        ciphertext.removePrefix("enc:").takeIf { ciphertext.startsWith("enc:") }
}
