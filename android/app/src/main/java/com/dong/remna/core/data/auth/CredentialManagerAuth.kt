package com.dong.remna.core.data.auth

import android.content.Context
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.dong.remna.BuildConfig
import com.dong.remna.core.domain.auth.GoogleSignIn
import com.dong.remna.core.domain.auth.GoogleSignInResult
import com.dong.remna.core.domain.auth.PasswordSaver
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shows the system "save password" sheet. A failure here does not undo the session the server
 * already issued — the user is signed in either way.
 */
@Singleton
class CredentialManagerPasswordSaver
@Inject
constructor(@param:ApplicationContext private val context: Context) :
    PasswordSaver {
    override suspend fun save(email: String, password: String) {
        runCatching {
            CredentialManager.create(context).createCredential(
                context,
                CreatePasswordRequest(id = email, password = password),
            )
        }
    }
}

/**
 * Button flow first (`GetSignInWithGoogleOption`), then `GetGoogleIdOption` if Play services has
 * no credential for that button. The user closing the sheet is [GoogleSignInResult.Cancelled].
 */
@Singleton
class CredentialManagerGoogleSignIn
@Inject
constructor(@param:ApplicationContext private val context: Context) :
    GoogleSignIn {

    override suspend fun request(): GoogleSignInResult {
        val serverClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        if (serverClientId.isBlank()) return GoogleSignInResult.NotConfigured
        val manager = CredentialManager.create(context)
        val button = GetSignInWithGoogleOption.Builder(serverClientId).build()
        when (val first = requestToken(manager, button)) {
            is Attempt.Token -> return GoogleSignInResult.Token(first.idToken)
            Attempt.Cancelled -> return GoogleSignInResult.Cancelled
            Attempt.Failed -> return GoogleSignInResult.Failed
            Attempt.Unavailable -> Unit
        }
        val anyAccount = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(serverClientId)
            .setAutoSelectEnabled(false)
            .build()
        return when (val second = requestToken(manager, anyAccount)) {
            is Attempt.Token -> GoogleSignInResult.Token(second.idToken)
            Attempt.Cancelled -> GoogleSignInResult.Cancelled
            Attempt.Failed, Attempt.Unavailable -> GoogleSignInResult.Failed
        }
    }

    private suspend fun requestToken(
        manager: CredentialManager,
        option: androidx.credentials.CredentialOption,
    ): Attempt = try {
        val result = manager.getCredential(
            context,
            GetCredentialRequest.Builder().addCredentialOption(option).build(),
        )
        val credential = result.credential
        if (
            credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            Attempt.Token(GoogleIdTokenCredential.createFrom(credential.data).idToken)
        } else {
            Attempt.Unavailable
        }
    } catch (_: GetCredentialCancellationException) {
        Attempt.Cancelled
    } catch (_: NoCredentialException) {
        Attempt.Unavailable
    } catch (_: Exception) {
        Attempt.Failed
    }

    private sealed interface Attempt {
        data class Token(val idToken: String) : Attempt

        data object Cancelled : Attempt

        data object Unavailable : Attempt

        data object Failed : Attempt
    }
}
