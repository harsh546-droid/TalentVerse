package com.example.data.notifications

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.data.firebase.TalentVerseFirestoreCollections
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Manages secure Firebase Cloud Messaging (FCM) device token registration,
 * refresh synchronization, and invalid/sign-out token cleanup in Cloud Firestore.
 *
 * Storage path: `/users/{uid}/fcmTokens/{tokenHash}` (strictly owner-isolated by `firestore.rules`).
 * Uses the named Firestore database from `R.string.firestore_database_id` (never `(default)`).
 */
object FcmTokenManager {

    private const val TAG = "TalentVerseFcm"
    private const val PREFS_NAME = "talentverse_fcm_token_cache"
    private const val KEY_LAST_TOKEN_HASH = "last_token_hash"
    private const val KEY_LAST_TOKEN_UID = "last_token_uid"

    /**
     * Fetches the current FCM registration token and persists it under the signed-in user's
     * private `/users/{uid}/fcmTokens/{tokenHash}` subcollection.
     */
    suspend fun syncCurrentTokenForUser(
        context: Context,
        userId: String
    ): Result<String> {
        if (userId.isBlank()) {
            return Result.failure(IllegalArgumentException("Authenticated UID is required for FCM sync."))
        }
        return try {
            val token = FirebaseMessaging.getInstance().token.await()
            if (!isValidFcmToken(token)) {
                return Result.failure(IllegalStateException("FCM returned an empty or invalid device token."))
            }
            persistTokenDocument(context = context, userId = userId, token = token)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Unable to retrieve or sync FCM token for user", e)
            Result.failure(e)
        }
    }

    /**
     * Persists a newly refreshed FCM token from `onNewToken` when a user is signed in.
     * Cleans up any superseded token hash previously cached for the same device + UID.
     */
    suspend fun persistTokenDocument(
        context: Context,
        userId: String,
        token: String
    ): Result<String> {
        if (userId.isBlank() || !isValidFcmToken(token)) {
            return Result.failure(IllegalArgumentException("Valid UID and FCM token are required."))
        }
        return try {
            val firestore = getNamedFirestore(context)
            val tokenHash = hashTokenToDocumentId(token)
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val previousHash = prefs.getString(KEY_LAST_TOKEN_HASH, null)
            val previousUid = prefs.getString(KEY_LAST_TOKEN_UID, null)

            val docRef = firestore
                .collection(TalentVerseFirestoreCollections.USERS)
                .document(userId)
                .collection(TalentVerseFirestoreCollections.USER_FCM_TOKENS_SUBCOLLECTION)
                .document(tokenHash)

            val payload = buildFcmTokenPayload(
                userId = userId,
                token = token,
                appVersion = BuildConfig.VERSION_NAME,
                sdkInt = Build.VERSION.SDK_INT
            )
            docRef.set(payload, SetOptions.merge()).await()

            // Prune rotated token on the same device if the hash changed for this user
            if (!previousHash.isNullOrBlank() && previousHash != tokenHash && previousUid == userId) {
                runCatching {
                    firestore
                        .collection(TalentVerseFirestoreCollections.USERS)
                        .document(userId)
                        .collection(TalentVerseFirestoreCollections.USER_FCM_TOKENS_SUBCOLLECTION)
                        .document(previousHash)
                        .delete()
                        .await()
                }
            }

            prefs.edit()
                .putString(KEY_LAST_TOKEN_HASH, tokenHash)
                .putString(KEY_LAST_TOKEN_UID, userId)
                .apply()

            Result.success(tokenHash)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Failed to persist FCM device token in Firestore", e)
            Result.failure(e)
        }
    }

    /**
     * Removes the current device's FCM token from Firestore before Sign-Out so
     * notifications for the outgoing account are never delivered to the next user.
     */
    suspend fun unregisterCurrentDeviceToken(
        context: Context,
        userId: String
    ): Result<Unit> {
        if (userId.isBlank()) return Result.success(Unit)
        return try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val cachedHash = prefs.getString(KEY_LAST_TOKEN_HASH, null)
            val tokenHash = cachedHash?.takeIf { it.isNotBlank() }
                ?: runCatching { FirebaseMessaging.getInstance().token.await() }
                    .getOrNull()
                    ?.takeIf { isValidFcmToken(it) }
                    ?.let { hashTokenToDocumentId(it) }

            if (!tokenHash.isNullOrBlank()) {
                val firestore = getNamedFirestore(context)
                firestore
                    .collection(TalentVerseFirestoreCollections.USERS)
                    .document(userId)
                    .collection(TalentVerseFirestoreCollections.USER_FCM_TOKENS_SUBCOLLECTION)
                    .document(tokenHash)
                    .delete()
                    .await()
            }

            prefs.edit().clear().apply()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Failed to unregister FCM token on sign-out", e)
            Result.failure(e)
        }
    }

    fun isValidFcmToken(token: String?): Boolean {
        val trimmed = token?.trim().orEmpty()
        return trimmed.length in 20..4096 && !trimmed.contains(Regex("\\s"))
    }

    /**
     * Produces a deterministic, rules-safe Firestore document ID (`^[a-zA-Z0-9_-]{1,128}$`)
     * from an FCM token using SHA-256 hex digest without leaking the raw token in document paths.
     */
    fun hashTokenToDocumentId(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.trim().toByteArray(Charsets.UTF_8))
        return "fcm_" + digest.joinToString("") { "%02x".format(it) }.take(40)
    }

    fun buildFcmTokenPayload(
        userId: String,
        token: String,
        appVersion: String,
        sdkInt: Int
    ): Map<String, Any> = mapOf(
        "userId" to userId.trim(),
        "token" to token.trim(),
        "platform" to "ANDROID",
        "appVersion" to appVersion.trim().ifBlank { "1.0" }.take(32),
        "sdkInt" to sdkInt.coerceIn(21, 99),
        "active" to true,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun getNamedFirestore(context: Context): FirebaseFirestore {
        val dbId = context.applicationContext.getString(R.string.firestore_database_id)
        return FirebaseFirestore.getInstance(dbId)
    }
}
