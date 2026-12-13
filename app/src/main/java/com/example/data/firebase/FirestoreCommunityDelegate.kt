package com.example.data.firebase

import android.util.Log
import com.example.data.model.AdminActionResult
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.MembershipTier
import com.example.data.model.NotificationType
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

/**
 * Phase 6 cloud delegate for:
 * - Winners Gallery & Hall of Fame declarations (`/winners`)
 * - Performance-only Leaderboard administration (`/leaderboard`)
 * - Recipient-owned Notifications (`/notifications`)
 * - Community Artworks & atomic single-like enforcement (`/artworks` + `/artworks/{id}/likes/{uid}`)
 *
 * Every write conforms 1:1 to `firestore.rules` without relaxing any authorization guard.
 */
class FirestoreCommunityDelegate(
    private val db: FirebaseFirestore,
    private val currentSignedInUidProvider: () -> String?,
    private val expectedAuthenticatedUid: String,
    private val isVerifiedAdminProvider: () -> Boolean,
    private val recordAuditLog: suspend (
        adminUid: String,
        actionType: String,
        targetCollection: String,
        targetDocumentId: String,
        summary: String,
        targetUserId: String?
    ) -> Unit,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {

    // =========================================================================
    // 1. Atomic Single-Like Enforcement (`/artworks/{id}` + `/likes/{uid}`)
    // =========================================================================

    suspend fun fetchLikedArtworkIds(artworkIds: List<String>): Set<String> {
        val uid = currentSignedInUidProvider()?.takeIf { it == expectedAuthenticatedUid }
            ?: return emptySet()
        val bounded = artworkIds.distinct().take(60)
        if (bounded.isEmpty()) return emptySet()

        return coroutineScope {
            bounded.map { artworkId ->
                async {
                    val exists = runCatching {
                        db.collection(TalentVerseFirestoreCollections.ARTWORKS)
                            .document(artworkId)
                            .collection(TalentVerseFirestoreCollections.ARTWORK_LIKES_SUBCOLLECTION)
                            .document(uid)
                            .get()
                            .await()
                            .exists()
                    }.getOrDefault(false)
                    if (exists) artworkId else null
                }
            }.awaitAll().filterNotNull().toSet()
        }
    }

    /**
     * Atomically increments `likeCount` by +1 and writes `/artworks/{artworkId}/likes/{uid}`
     * in a single Firestore WriteBatch. Returns `false` if already liked or denied.
     */
    suspend fun likeArtwork(artworkId: String): Boolean {
        val uid = currentSignedInUidProvider()?.takeIf { it == expectedAuthenticatedUid }
            ?: return false
        if (artworkId.isBlank()) return false

        val artworkRef = db.collection(TalentVerseFirestoreCollections.ARTWORKS).document(artworkId)
        val likeRef = artworkRef
            .collection(TalentVerseFirestoreCollections.ARTWORK_LIKES_SUBCOLLECTION)
            .document(uid)
        val path = "${TalentVerseFirestoreCollections.ARTWORKS}/$artworkId"

        return try {
            val likeSnap = likeRef.get().await()
            if (likeSnap.exists()) {
                return false
            }
            val artworkSnap = artworkRef.get().await()
            if (!artworkSnap.exists() || artworkSnap.getBoolean("published") != true) {
                return false
            }
            val currentCount = (artworkSnap.getLong("likeCount") ?: 0L).coerceAtLeast(0L)
            val likePayload = FirestoreCommunityAndMembershipMappers.toArtworkLikeReceiptPayload(
                userId = uid,
                artworkId = artworkId
            )

            val batch = db.batch()
            batch.set(likeRef, likePayload)
            batch.update(
                artworkRef,
                mapOf(
                    "likeCount" to (currentCount + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            false
        }
    }

    // =========================================================================
    // 2. Recipient-Owned Notification Mutations (`/notifications/{id}`)
    // =========================================================================

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = currentSignedInUidProvider()?.takeIf { it == expectedAuthenticatedUid }
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        if (notificationId.isBlank()) return Result.success(Unit)
        val path = "${TalentVerseFirestoreCollections.NOTIFICATIONS}/$notificationId"
        return try {
            val docRef = db.collection(TalentVerseFirestoreCollections.NOTIFICATIONS).document(notificationId)
            val snap = docRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            if (snap.getString("userId") != uid && !isVerifiedAdminProvider()) {
                return Result.failure(IllegalAccessException("Cannot modify another user's notification."))
            }
            docRef.update(
                mapOf(
                    "unread" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(unreadNotificationIds: List<String>): Result<Unit> {
        val uid = currentSignedInUidProvider()?.takeIf { it == expectedAuthenticatedUid }
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        if (unreadNotificationIds.isEmpty()) return Result.success(Unit)
        val path = TalentVerseFirestoreCollections.NOTIFICATIONS
        return try {
            // Firestore batches support up to 500 writes
            unreadNotificationIds.distinct().chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { notifId ->
                    val ref = db.collection(TalentVerseFirestoreCollections.NOTIFICATIONS).document(notifId)
                    batch.update(
                        ref,
                        mapOf(
                            "unread" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Log.d(TAG, "Marked ${unreadNotificationIds.size} notifications read for $uid")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        val uid = currentSignedInUidProvider()?.takeIf { it == expectedAuthenticatedUid }
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        if (notificationId.isBlank()) return Result.success(Unit)
        val path = "${TalentVerseFirestoreCollections.NOTIFICATIONS}/$notificationId"
        return try {
            val docRef = db.collection(TalentVerseFirestoreCollections.NOTIFICATIONS).document(notificationId)
            val snap = docRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            if (snap.getString("userId") != uid && !isVerifiedAdminProvider()) {
                return Result.failure(IllegalAccessException("Cannot delete another user's notification."))
            }
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun dispatchAdminNotification(
        recipientUserId: String,
        type: NotificationType,
        title: String,
        message: String,
        targetCompetitionId: String? = null,
        targetCategory: CompetitionCategory? = null,
        opensWinnersGallery: Boolean = false,
        opensProfileTab: Int? = null,
        opensPremiumScreen: Boolean = false,
        opensExploreScreen: Boolean = false
    ): Result<String> {
        if (!isVerifiedAdminProvider()) {
            return Result.failure(IllegalAccessException("Only verified admins can dispatch notifications."))
        }
        val cleanRecipient = recipientUserId.trim()
        if (cleanRecipient.isBlank()) {
            return Result.failure(IllegalArgumentException("Recipient userId is required."))
        }
        val notifId = "notif_${clockMillis()}_${UUID.randomUUID().toString().replace("-", "").take(6).lowercase(Locale.US)}"
        val payload = FirestoreCommunityAndMembershipMappers.toNotificationCreatePayload(
            recipientUserId = cleanRecipient,
            type = type,
            title = title,
            message = message,
            targetCompetitionId = targetCompetitionId,
            targetCategory = targetCategory,
            opensWinnersGallery = opensWinnersGallery,
            opensProfileTab = opensProfileTab,
            opensPremiumScreen = opensPremiumScreen,
            opensExploreScreen = opensExploreScreen
        )
        val path = "${TalentVerseFirestoreCollections.NOTIFICATIONS}/$notifId"
        return try {
            db.collection(TalentVerseFirestoreCollections.NOTIFICATIONS)
                .document(notifId)
                .set(payload)
                .await()
            Result.success(notifId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // =========================================================================
    // 3. Verified Admin Winners, Leaderboard, Featured Artwork & Broadcasts
    // =========================================================================

    suspend fun publishWinnerAnnouncement(
        competition: Competition,
        winnerName: String,
        entryTitle: String,
        summary: String,
        winnerUserId: String? = null,
        winnerHandle: String? = null,
        placement: String = "1st Place",
        rank: Int = 1,
        juryScore: Double? = null,
        membershipTier: MembershipTier = MembershipTier.FREE,
        imageUrl: String? = null,
        notifyUserIds: Set<String> = emptySet()
    ): AdminActionResult {
        val adminUid = currentSignedInUidProvider()
            ?: return AdminActionResult.Error("Sign in as a verified admin to declare winners.")
        if (!isVerifiedAdminProvider()) {
            return AdminActionResult.Error("Permission denied: Only verified admins can declare winners.")
        }
        val cleanWinner = winnerName.trim()
        val cleanEntry = entryTitle.trim()
        val cleanSummary = summary.trim()
        if (cleanWinner.isBlank() || cleanEntry.length < 2 || cleanSummary.isBlank()) {
            return AdminActionResult.Error("Winner name, entry title (2+ chars), and summary are required.")
        }

        val resolvedWinnerUid = winnerUserId?.trim()?.takeIf { it.isNotBlank() } ?: adminUid
        val slug = cleanWinner.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "").ifBlank { "winner" }
        val resolvedHandle = winnerHandle?.trim()?.takeIf { it.length >= 2 } ?: "@$slug"
        val winnerDocId = "win_${competition.id}_${UUID.randomUUID().toString().replace("-", "").take(6).lowercase(Locale.US)}"

        val payload = FirestoreCommunityAndMembershipMappers.toWinnerCreatePayload(
            competition = competition,
            winnerUserId = resolvedWinnerUid,
            creatorName = cleanWinner,
            creatorHandle = resolvedHandle,
            entryTitle = cleanEntry,
            summary = cleanSummary,
            declaredByAdminUid = adminUid,
            placement = placement,
            rank = rank,
            judgeCitation = cleanSummary,
            juryScore = juryScore,
            membershipTier = membershipTier,
            imageUrl = imageUrl,
            published = true
        )

        val path = "${TalentVerseFirestoreCollections.WINNERS}/$winnerDocId"
        return try {
            db.collection(TalentVerseFirestoreCollections.WINNERS)
                .document(winnerDocId)
                .set(payload)
                .await()

            recordAuditLog(
                adminUid,
                "WINNER_DECLARED",
                TalentVerseFirestoreCollections.WINNERS,
                winnerDocId,
                "Declared $cleanWinner ($placement) for \"${competition.title}\" — \"$cleanEntry\"",
                resolvedWinnerUid
            )

            val recipients = (notifyUserIds + resolvedWinnerUid + adminUid).filter { it.isNotBlank() }.distinct()
            recipients.forEach { recipientUid ->
                runCatching {
                    dispatchAdminNotification(
                        recipientUserId = recipientUid,
                        type = NotificationType.WINNER,
                        title = "Winner Announced: ${competition.title}",
                        message = "$cleanWinner won $placement with \"$cleanEntry\". Tap to view the Hall of Fame.",
                        targetCompetitionId = competition.id,
                        targetCategory = competition.category,
                        opensWinnersGallery = true
                    )
                }
            }

            AdminActionResult.Success("Published $cleanWinner to the Firestore Winners Gallery.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            AdminActionResult.Error(friendlyFirestoreMessage(e, "Failed to declare winner in Firestore."))
        }
    }

    suspend fun upsertLeaderboardEntry(
        userId: String,
        creatorName: String,
        creatorHandle: String,
        category: CompetitionCategory,
        score: Double,
        competitionsWon: Int,
        competitionsEntered: Int = maxOf(competitionsWon, 1),
        certificatesCount: Int = competitionsWon,
        city: String? = null,
        signatureWorkTitle: String? = null,
        membershipTier: MembershipTier = MembershipTier.FREE,
        seasonLabel: String = "Season 5"
    ): AdminActionResult {
        val adminUid = currentSignedInUidProvider()
            ?: return AdminActionResult.Error("Sign in as a verified admin to update leaderboard scores.")
        if (!isVerifiedAdminProvider()) {
            return AdminActionResult.Error("Permission denied: Only verified admins can update leaderboard scores.")
        }
        val cleanUid = userId.trim()
        val cleanName = creatorName.trim()
        if (cleanUid.isBlank() || cleanName.isBlank()) {
            return AdminActionResult.Error("Creator UID and name are required for leaderboard updates.")
        }
        if (score < 0.0 || score > 1_000_000.0) {
            return AdminActionResult.Error("Performance score must be between 0 and 1,000,000.")
        }

        val entryId = "lb_${cleanUid}_${category.name.lowercase(Locale.US)}"
        val docRef = db.collection(TalentVerseFirestoreCollections.LEADERBOARD).document(entryId)
        val path = "${TalentVerseFirestoreCollections.LEADERBOARD}/$entryId"

        return try {
            val existingSnap = docRef.get().await()
            val payload = FirestoreCommunityAndMembershipMappers.toLeaderboardCreatePayload(
                userId = cleanUid,
                creatorName = cleanName,
                creatorHandle = creatorHandle,
                category = category,
                score = score,
                competitionsWon = competitionsWon,
                updatedByAdminUid = adminUid,
                competitionsEntered = competitionsEntered,
                certificatesCount = certificatesCount,
                city = city,
                signatureWorkTitle = signatureWorkTitle,
                membershipTier = membershipTier,
                seasonLabel = seasonLabel,
                publicVisible = true
            ).toMutableMap()

            if (existingSnap.exists()) {
                existingSnap.getTimestamp("createdAt")?.let { origCreatedAt ->
                    payload["createdAt"] = origCreatedAt
                }
            }
            docRef.set(payload).await()

            recordAuditLog(
                adminUid,
                "LEADERBOARD_UPDATED",
                TalentVerseFirestoreCollections.LEADERBOARD,
                entryId,
                "Updated leaderboard score for $cleanName (${category.shortTitle}): $score pts, $competitionsWon win(s)",
                cleanUid
            )
            AdminActionResult.Success("Leaderboard score saved for $cleanName ($score pts).")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            AdminActionResult.Error(friendlyFirestoreMessage(e, "Failed to update leaderboard score."))
        }
    }

    suspend fun publishPlatformAnnouncement(
        title: String,
        message: String,
        recipientUserIds: Set<String>
    ): AdminActionResult {
        val adminUid = currentSignedInUidProvider()
            ?: return AdminActionResult.Error("Sign in as a verified admin to publish announcements.")
        if (!isVerifiedAdminProvider()) {
            return AdminActionResult.Error("Permission denied: Only verified admins can publish announcements.")
        }
        val cleanTitle = title.trim()
        val cleanMsg = message.trim()
        if (cleanTitle.isBlank() || cleanMsg.isBlank()) {
            return AdminActionResult.Error("Announcement title and message are required.")
        }

        val recipients = (recipientUserIds + adminUid).filter { it.isNotBlank() }.distinct()
        var deliveredCount = 0
        recipients.forEach { targetUid ->
            val res = dispatchAdminNotification(
                recipientUserId = targetUid,
                type = NotificationType.PLATFORM_ANNOUNCEMENT,
                title = cleanTitle,
                message = cleanMsg,
                opensExploreScreen = true
            )
            if (res.isSuccess) deliveredCount++
        }

        if (deliveredCount == 0) {
            return AdminActionResult.Error("Failed to deliver platform announcement to Firestore.")
        }

        recordAuditLog(
            adminUid,
            "NOTIFICATION_DISPATCHED",
            TalentVerseFirestoreCollections.NOTIFICATIONS,
            "broadcast_${clockMillis()}",
            "Published platform announcement \"$cleanTitle\" to $deliveredCount recipient(s)",
            null
        )
        return AdminActionResult.Success("Announcement published to $deliveredCount recipient(s) in Firestore.")
    }

    suspend fun sendCompetitionAnnouncement(
        competition: Competition,
        title: String,
        message: String,
        recipientUserIds: Set<String>
    ): AdminActionResult {
        val adminUid = currentSignedInUidProvider()
            ?: return AdminActionResult.Error("Sign in as a verified admin to send competition updates.")
        if (!isVerifiedAdminProvider()) {
            return AdminActionResult.Error("Permission denied: Only verified admins can send competition updates.")
        }
        val cleanTitle = title.trim()
        val cleanMsg = message.trim()
        if (cleanTitle.isBlank() || cleanMsg.isBlank()) {
            return AdminActionResult.Error("Notification title and message are required.")
        }

        val recipients = (recipientUserIds + adminUid).filter { it.isNotBlank() }.distinct()
        var deliveredCount = 0
        recipients.forEach { targetUid ->
            val res = dispatchAdminNotification(
                recipientUserId = targetUid,
                type = NotificationType.NEW_COMPETITION,
                title = cleanTitle,
                message = cleanMsg,
                targetCompetitionId = competition.id,
                targetCategory = competition.category
            )
            if (res.isSuccess) deliveredCount++
        }

        if (deliveredCount == 0) {
            return AdminActionResult.Error("Failed to deliver competition announcement to Firestore.")
        }

        recordAuditLog(
            adminUid,
            "NOTIFICATION_DISPATCHED",
            TalentVerseFirestoreCollections.NOTIFICATIONS,
            competition.id,
            "Sent competition update \"$cleanTitle\" for \"${competition.title}\" to $deliveredCount recipient(s)",
            null
        )
        return AdminActionResult.Success("Competition update delivered to $deliveredCount recipient(s).")
    }

    suspend fun setArtworkFeatured(
        artworkId: String,
        featured: Boolean
    ): AdminActionResult {
        val adminUid = currentSignedInUidProvider()
            ?: return AdminActionResult.Error("Sign in as a verified admin to curate featured artworks.")
        if (!isVerifiedAdminProvider()) {
            return AdminActionResult.Error("Permission denied: Only verified admins can feature artworks.")
        }
        val path = "${TalentVerseFirestoreCollections.ARTWORKS}/$artworkId"
        return try {
            val ref = db.collection(TalentVerseFirestoreCollections.ARTWORKS).document(artworkId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                return AdminActionResult.Error("Artwork could not be found in Firestore.")
            }
            val title = snap.getString("title") ?: artworkId
            ref.update(
                mapOf(
                    "featured" to featured,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            recordAuditLog(
                adminUid,
                "ARTWORK_FEATURED",
                TalentVerseFirestoreCollections.ARTWORKS,
                artworkId,
                if (featured) "Featured artwork \"$title\"" else "Removed featured spotlight from \"$title\"",
                snap.getString("userId")
            )
            AdminActionResult.Success(
                if (featured) "\"$title\" is now featured in the community feed." else "Removed \"$title\" from featured spotlight."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            AdminActionResult.Error(friendlyFirestoreMessage(e, "Failed to update featured artwork status."))
        }
    }

    companion object {
        private const val TAG = "FirestoreCommDelegate"
    }
}
