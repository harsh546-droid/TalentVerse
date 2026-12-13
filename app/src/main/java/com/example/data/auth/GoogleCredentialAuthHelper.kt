package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "Auth"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptSilentGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    auth: FirebaseAuth = Firebase.auth,
    onSignedIn: (AuthenticatedUser) -> Unit,
    onNoSilentSession: () -> Unit
) {
    val existingUser = auth.currentUser
    if (existingUser != null) {
        onSignedIn(AuthenticatedUser.fromFirebaseUser(existingUser))
        return
    }
    val activity = context.findActivity() ?: run {
        onNoSilentSession()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    } ?: run {
        onNoSilentSession()
        return
    }

    // One credential option per GetCredentialRequest keeps Android API 36 Credential Manager responsive.
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val response = credentialManager.getCredential(activity, request)
            val credential = response.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val firebaseResult = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(googleIdToken, null)
                ).await()
                val signedInUser = firebaseResult.user
                if (signedInUser != null) {
                    onSignedIn(AuthenticatedUser.fromFirebaseUser(signedInUser))
                } else {
                    onNoSilentSession()
                }
            } else {
                onNoSilentSession()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            onNoSilentSession()
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Silent Google Sign-In unavailable: ${e.message}")
            onNoSilentSession()
        }
    }
}

fun launchInteractiveGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    auth: FirebaseAuth = Firebase.auth,
    onSuccess: (AuthenticatedUser) -> Unit,
    onCancelled: () -> Unit,
    onError: (String) -> Unit
) {
    val activity = context.findActivity() ?: run {
        onError("Unable to open Google Sign-In because no active screen context was found.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    } ?: run {
        onError("Google Sign-In is not configured yet: OAuth Web Client ID (default_web_client_id) is missing.")
        return
    }

    // Exactly one GetSignInWithGoogleOption per GetCredentialRequest for interactive Google Sign-In.
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val response = credentialManager.getCredential(activity, request)
            val credential = response.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val firebaseResult = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(googleIdToken, null)
                ).await()
                val signedInUser = firebaseResult.user
                if (signedInUser != null) {
                    onSuccess(AuthenticatedUser.fromFirebaseUser(signedInUser))
                } else {
                    onError("Google Sign-In did not return an authenticated account. Please try again.")
                }
            } else {
                onError("Received an unexpected sign-in credential. Please try again with a Google account.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onCancelled()
        } catch (e: CancellationException) {
            // Re-throw so LeftCompositionCancellationException on AuthScreen unmount never logs as failure.
            throw e
        } catch (e: NoCredentialException) {
            Log.w(AUTH_TAG, "No Google accounts available for sign-in: ${e.message}", e)
            onError("No Google account was found on this device. Please add a Google account in device settings and try again.")
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            onError(
                e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Google Sign-In failed. Please check your internet connection and try again."
            )
        }
    }
}

fun signOutFromTalentVerse(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    auth: FirebaseAuth = Firebase.auth,
    onBeforeSignOut: () -> Unit = {},
    onBeforeSignOutSuspend: (suspend () -> Unit)? = null,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            onBeforeSignOut()
            try {
                onBeforeSignOutSuspend?.invoke()
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Pre-sign-out cleanup failed: ${e.message}")
            }
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear Credential Manager state: ${e.message}")
            } finally {
                auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
