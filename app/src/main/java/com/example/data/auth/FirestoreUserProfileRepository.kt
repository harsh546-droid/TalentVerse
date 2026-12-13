package com.example.data.auth

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.CompetitionCategory
import com.example.data.model.NotificationPreferences
import com.example.data.model.ProfileThemePreset
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

interface UserProfileCloudRepository {
    suspend fun syncUserProfileOnSignIn(user: AuthenticatedUser): Result<FirestoreUserProfile>
    fun observeUserProfile(userId: String): Flow<FirestoreUserProfile?>
    suspend fun updateProfileDetails(
        userId: String,
        displayName: String,
        handle: String,
        bio: String,
        city: String,
        primaryDiscipline: CompetitionCategory,
        profileBannerTagline: String,
        creativeInterests: List<String>
    ): Result<Unit>

    suspend fun updateNotificationPreferences(
        userId: String,
        preferences: NotificationPreferences
    ): Result<Unit> = Result.success(Unit)

    suspend fun updateProfilePhotoUrl(
        userId: String,
        photoUrl: String?
    ): Result<Unit> = Result.success(Unit)

    suspend fun updateSelectedProfileTheme(
        userId: String,
        theme: ProfileThemePreset
    ): Result<Unit> = Result.success(Unit)
}

class FirestoreUserProfileRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : UserProfileCloudRepository {

    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUid != null && uid != expectedUid) {
            throw IllegalStateException("Signed-in user changed; refusing cross-user Firestore access.")
        }
        return uid
    }

    override suspend fun syncUserProfileOnSignIn(user: AuthenticatedUser): Result<FirestoreUserProfile> {
        val path = "$USERS_COLLECTION/${user.uid}"
        return try {
            val uid = requireUserId(user.uid)
            val docRef = db.collection(USERS_COLLECTION).document(uid)
            val existingSnapshot = docRef.get().await()

            val sanitizedDisplayName = user.displayName.trim().ifBlank { "TalentVerse Creator" }.take(80)
            val sanitizedEmail = user.email?.trim()?.takeIf { it.isNotBlank() }?.take(254)
            val sanitizedPhotoUrl = user.photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1024)

            if (!existingSnapshot.exists()) {
                val defaultHandle = buildDefaultHandle(sanitizedDisplayName, uid)
                val defaultNotifPrefs = FirestoreNotificationPreferences().toFirestoreMap()
                val createPayload = buildMap<String, Any?> {
                    put("userId", uid)
                    put("displayName", sanitizedDisplayName)
                    put("handle", defaultHandle)
                    put("email", sanitizedEmail)
                    put("photoUrl", sanitizedPhotoUrl)
                    put("bio", DEFAULT_BIO)
                    put("city", DEFAULT_CITY)
                    put("primaryDiscipline", CompetitionCategory.DRAWING.name)
                    put("profileBannerTagline", DEFAULT_TAGLINE)
                    put("creativeInterests", DEFAULT_INTERESTS)
                    put("notificationPreferences", defaultNotifPrefs)
                    put("authProvider", "google.com")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                    put("lastLoginAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }

                docRef.set(createPayload).await()
            } else {
                // Preserve user-edited displayName & photoUrl across logout/login cycles;
                // only seed them if currently blank in Firestore.
                val existingName = existingSnapshot.getString("displayName")?.trim()
                val existingPhoto = existingSnapshot.getString("photoUrl")?.trim()
                val updatePayload = buildMap<String, Any?> {
                    if (existingName.isNullOrBlank()) {
                        put("displayName", sanitizedDisplayName)
                    }
                    put("email", sanitizedEmail)
                    if (existingPhoto.isNullOrBlank()) {
                        put("photoUrl", sanitizedPhotoUrl)
                    }
                    put("updatedAt", FieldValue.serverTimestamp())
                    put("lastLoginAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }

                docRef.update(updatePayload).await()
            }

            val updatedSnapshot = docRef.get().await()
            val syncedProfile = updatedSnapshot.toObject(
                FirestoreUserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: FirestoreUserProfile(
                id = uid,
                userId = uid,
                displayName = sanitizedDisplayName,
                handle = buildDefaultHandle(sanitizedDisplayName, uid),
                email = sanitizedEmail,
                photoUrl = sanitizedPhotoUrl,
                bio = DEFAULT_BIO,
                city = DEFAULT_CITY,
                primaryDiscipline = CompetitionCategory.DRAWING.name,
                profileBannerTagline = DEFAULT_TAGLINE,
                creativeInterests = DEFAULT_INTERESTS,
                notificationPreferences = FirestoreNotificationPreferences(),
                authProvider = "google.com"
            )
            Result.success(syncedProfile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override fun observeUserProfile(userId: String): Flow<FirestoreUserProfile?> = flow {
        if (userId.isBlank()) return@flow
        val uid = requireUserId(userId)
        val path = "$USERS_COLLECTION/$uid"
        emitAll(
            db.collection(USERS_COLLECTION)
                .document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            FirestoreUserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun updateProfileDetails(
        userId: String,
        displayName: String,
        handle: String,
        bio: String,
        city: String,
        primaryDiscipline: CompetitionCategory,
        profileBannerTagline: String,
        creativeInterests: List<String>
    ): Result<Unit> {
        val path = "$USERS_COLLECTION/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeName = displayName.trim().ifBlank { "TalentVerse Creator" }.take(80)
            val safeHandle = normalizeHandle(handle, safeName, uid)
            val safeBio = bio.trim().take(500)
            val safeCity = city.trim().take(120)
            val safeTagline = profileBannerTagline.trim().take(160)
            val safeInterests = creativeInterests
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(15)

            val payload = mapOf(
                "displayName" to safeName,
                "handle" to safeHandle,
                "bio" to safeBio,
                "city" to safeCity,
                "primaryDiscipline" to primaryDiscipline.name,
                "profileBannerTagline" to safeTagline,
                "creativeInterests" to safeInterests,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection(USERS_COLLECTION).document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateNotificationPreferences(
        userId: String,
        preferences: NotificationPreferences
    ): Result<Unit> {
        val path = "$USERS_COLLECTION/$userId"
        return try {
            val uid = requireUserId(userId)
            val payload = mapOf(
                "notificationPreferences" to FirestoreNotificationPreferences.fromDomain(preferences).toFirestoreMap(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection(USERS_COLLECTION).document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateProfilePhotoUrl(
        userId: String,
        photoUrl: String?
    ): Result<Unit> {
        val path = "$USERS_COLLECTION/$userId"
        return try {
            val uid = requireUserId(userId)
            val sanitized = photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1024)
            val payload = if (sanitized != null) {
                mapOf(
                    "photoUrl" to sanitized,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "photoUrl" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            db.collection(USERS_COLLECTION).document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateSelectedProfileTheme(
        userId: String,
        theme: ProfileThemePreset
    ): Result<Unit> {
        val path = "$USERS_COLLECTION/$userId"
        return try {
            val uid = requireUserId(userId)
            val payload = mapOf(
                "selectedProfileTheme" to theme.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection(USERS_COLLECTION).document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun buildDefaultHandle(displayName: String, uid: String): String {
        val slug = displayName
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9._]"), "")
            .take(24)
            .ifBlank { "creator_${uid.take(6).lowercase(Locale.US)}" }
        return "@$slug".take(40)
    }

    private fun normalizeHandle(rawHandle: String, displayName: String, uid: String): String {
        val cleaned = rawHandle.trim().removePrefix("@").replace(Regex("\\s+"), "")
        return if (cleaned.isBlank()) {
            buildDefaultHandle(displayName, uid)
        } else {
            "@${cleaned.take(39)}"
        }
    }

    companion object {
        private const val USERS_COLLECTION = "users"
        private const val DEFAULT_BIO = "Discovering my creative voice across competitions on TalentVerse."
        private const val DEFAULT_CITY = "Global Creative Community"
        private const val DEFAULT_TAGLINE = "Creating across canvas and sound"
        private val DEFAULT_INTERESTS = listOf(
            "Digital Illustration",
            "Acoustic Vocals",
            "Spoken Stories"
        )
    }
}
