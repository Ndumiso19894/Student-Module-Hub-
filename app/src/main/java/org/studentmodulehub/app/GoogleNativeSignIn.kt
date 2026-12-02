package org.studentmodulehub.app

import android.app.Activity
import android.util.Base64
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import java.security.SecureRandom
import org.json.JSONObject

/**
 * Native Google sign-in via Android Credential Manager (Student Module Hub 2.0).
 *
 * 2.0 hardening compared with 0.6.0:
 *  - one Credential Manager request carrying BOTH the dedicated
 *    "Sign in with Google" option and the account-picker option with
 *    authorized-account filtering disabled, so the account sheet is offered
 *    even when the device has no prior association with this app;
 *  - the returned ID token's `aud` claim is verified locally against the
 *    configured Web client ID before it is ever sent to Supabase, so a
 *    misconfigured OAuth client is reported precisely instead of surfacing as
 *    an opaque "reauth failed";
 *  - every failure mode is translated into a student-readable reason via
 *    [GoogleSignInFailed], including cancellation, no Google account on the
 *    device, and the package/SHA-1 mismatch class of errors.
 *
 * Nonce protocol (unchanged from 0.6.0, which is correct): a random 32-byte
 * raw nonce is generated, its SHA-256 hex digest is given to Google, and the
 * raw nonce is returned for Supabase's `signInWith(IDToken)` verification.
 */
object GoogleNativeSignIn {

    /** A Google-specific failure with a message that is safe to show to students. */
    class GoogleSignInFailed(message: String, cause: Throwable? = null) : Exception(message, cause)

    /** true when the build has a Web client ID injected (never log the value itself). */
    val configured: Boolean get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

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
        val accountOption = GetGoogleIdOption.Builder()
            .setServerClientId(clientId)
            .setFilterByAuthorizedAccounts(false)
            .setNonce(hashedNonce)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(buttonOption)
            .addCredentialOption(accountOption)
            .build()

        val result = try {
            credentialManager.getCredential(activity, request)
        } catch (cancelled: GetCredentialException) {
            throw translateCredentialFailure(cancelled)
        }

        val credential = result.credential
        check(
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            "Google returned an unsupported credential. Please try again."
        }

        val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
        val idToken = googleCredential.idToken
        check(idToken.isNotBlank()) { "Google returned an empty sign-in token. Please try again." }

        val audience = idTokenAudience(idToken)
        check(audience == clientId) {
            "The Google OAuth client does not match this app. The Web client ID in the " +
                "Google Cloud project and the Supabase Google provider must both use the " +
                "client this app was built with (expected audience not found in the ID token)."
        }

        return idToken to rawNonce
    }

    /** Maps Credential Manager failures to actionable student-facing messages. */
    private fun translateCredentialFailure(e: GetCredentialException): Exception {
        val name = e::class.java.simpleName
        return when {
            name.contains("Cancellation", ignoreCase = true) ->
                GoogleSignInFailed("Google sign-in was cancelled.", e)
            e is NoCredentialException ->
                GoogleSignInFailed(
                    "No Google account is available in Android's credential manager. " +
                        "Add a Google account in Android settings (Settings › Accounts), " +
                        "or sign in with your email and password instead.", e)
            else ->
                GoogleSignInFailed(
                    "Google sign-in could not start ($name). This is usually caused by the " +
                        "app's Android OAuth client not matching the installed app's package " +
                        "name or signing certificate fingerprint. You can still sign in with " +
                        "email and password, or use the browser sign-in option.", e)
        }
    }

    /** Reads the `aud` claim of the JWT without verifying it locally (Supabase verifies the signature). */
    private fun idTokenAudience(idToken: String): String? = try {
        val payload = idToken.substringAfter('.').substringBefore('.')
        val bytes = Base64.decode(
            payload,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        JSONObject(String(bytes, Charsets.UTF_8)).optString("aud")
    } catch (_: Exception) {
        null
    }
}
