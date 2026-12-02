package org.studentmodulehub.app

import android.app.Activity
import android.util.Base64
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import java.security.SecureRandom

object GoogleNativeSignIn {
    suspend fun getIdToken(activity: Activity): Pair<String, String> {
        val clientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        check(clientId.isNotBlank()) {
            "Google sign-in is not configured. Add the Web application client ID to the app build settings."
        }

        val nonceBytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val rawNonce = Base64.encodeToString(
            nonceBytes,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        val hashedNonce = MessageDigest.getInstance("SHA-256")
            .digest(rawNonce.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(it) }

        // This is an explicit button action, so use Google's dedicated button flow.
        // GetGoogleIdOption is intended for the Credential Manager bottom-sheet flow.
        val googleOption = GetSignInWithGoogleOption.Builder(clientId)
            .setNonce(hashedNonce)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()

        val credentialManager = CredentialManager.create(activity)
        val result = try {
            credentialManager.getCredential(activity, request)
        } catch (e: NoCredentialException) {
            throw IllegalStateException(
                "No Google account is available on this device. Add a Google account in Android Settings, update Google Play services, then try again.",
                e
            )
        }
        val credential = result.credential

        check(
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) { "Google did not return a supported sign-in credential. Update Google Play services and try again." }

        val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
        return googleCredential.idToken to rawNonce
    }
}
