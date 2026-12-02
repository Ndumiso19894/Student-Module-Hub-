package org.studentmodulehub.app

import android.app.Activity
import android.util.Base64
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import java.security.SecureRandom

object GoogleNativeSignIn {
    suspend fun getIdToken(activity: Activity): Pair<String, String> {
        val clientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        check(clientId.isNotBlank()) {
            "Google sign-in is not configured. Add the Web application client ID to the build settings."
        }

        val nonceBytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val rawNonce = Base64.encodeToString(
            nonceBytes,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        val hashedNonce = MessageDigest.getInstance("SHA-256")
            .digest(rawNonce.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }

        val credentialManager = CredentialManager.create(activity)
        val buttonOption = GetSignInWithGoogleOption.Builder(clientId)
            .setNonce(hashedNonce)
            .build()
        val buttonRequest = GetCredentialRequest.Builder()
            .addCredentialOption(buttonOption)
            .build()

        val result = try {
            credentialManager.getCredential(activity, buttonRequest)
        } catch (_: NoCredentialException) {
            // Fallback to the standard Google ID option when the dedicated button
            // provider flow has no matching credential available.
            val accountOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .setNonce(hashedNonce)
                .build()
            val accountRequest = GetCredentialRequest.Builder()
                .addCredentialOption(accountOption)
                .build()
            try {
                credentialManager.getCredential(activity, accountRequest)
            } catch (e: NoCredentialException) {
                throw IllegalStateException(
                    "Google could not find an available account credential. Check that the Google account is added to Android and that the Web client ID and Android package/SHA-1 settings match this signed app.",
                    e
                )
            }
        }

        val credential = result.credential
        check(
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            "Google returned an unsupported credential. Please try again."
        }

        val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
        return googleCredential.idToken to rawNonce
    }
}
