package com.dong.remna.core.data.auth

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dong.remna.core.datastore.di.RemnaPreferencesStore
import com.dong.remna.core.domain.auth.AuthSessionStore
import com.dong.remna.core.domain.auth.StoredAuthSession
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Device id and the encrypted session share `remna_preferences` with the selected calendar id.
 *
 * That file is already excluded from backup. A refresh token restored onto another phone would
 * be a second device's session, and the key that opens it lives in this phone's Keystore, so the
 * ciphertext would be useless there anyway.
 */
@Singleton
class DataStoreDeviceIdStore
@Inject
constructor(
    @param:RemnaPreferencesStore private val dataStore: DataStore<Preferences>,
) : com.dong.remna.core.domain.auth.DeviceIdStore {

    override suspend fun getOrCreate(): String {
        dataStore.data.first()[DEVICE_ID]?.let { return it }
        val created = java.util.UUID.randomUUID().toString()
        var written = created
        dataStore.edit { preferences ->
            val current = preferences[DEVICE_ID]
            if (current == null) preferences[DEVICE_ID] = created else written = current
        }
        return written
    }

    private companion object {
        val DEVICE_ID = stringPreferencesKey("device_id")
    }
}

@Singleton
class EncryptedAuthSessionStore
@Inject
constructor(
    @param:RemnaPreferencesStore private val dataStore: DataStore<Preferences>,
    private val cipher: TokenCipher,
    private val json: Json,
) : AuthSessionStore {

    override suspend fun read(): StoredAuthSession? {
        val payload = dataStore.data.first()[SESSION] ?: return null
        val plaintext = cipher.decrypt(payload) ?: return null
        return runCatching { json.decodeFromString<StoredAuthSessionDto>(plaintext).toDomain() }.getOrNull()
    }

    override suspend fun write(session: StoredAuthSession) {
        val plaintext = json.encodeToString(session.toDto())
        val payload = cipher.encrypt(plaintext)
        dataStore.edit { preferences -> preferences[SESSION] = payload }
    }

    override suspend fun clear() {
        dataStore.edit { preferences -> preferences.remove(SESSION) }
    }

    private companion object {
        val SESSION = stringPreferencesKey("auth_session")
    }
}
