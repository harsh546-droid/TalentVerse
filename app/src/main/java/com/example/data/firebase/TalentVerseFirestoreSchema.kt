package com.example.data.firebase

import androidx.annotation.Keep
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionStatus
import com.example.data.model.MembershipTier
import com.example.data.model.NotificationType
import com.example.data.model.RegistrationStatus
import com.example.data.model.SubmissionStatus
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Authoritative Firestore collection path constants matching `firebase-blueprint.json`
 * and `firestore.rules` 1:1.
 */
object TalentVerseFirestoreCollections {
    const val USERS = "users"
    const val USER_FCM_TOKENS_SUBCOLLECTION = "fcmTokens"
    const val COMPETITIONS = "competitions"
    const val REGISTRATIONS = "registrations"
    const val SUBMISSIONS = "submissions"
    const val WINNERS = "winners"
    const val LEADERBOARD = "leaderboard"
    const val NOTIFICATIONS = "notifications"
    const val ARTWORKS = "artworks"
    const val ARTWORK_LIKES_SUBCOLLECTION = "likes"
    const val MEMBERSHIPS = "memberships"
    const val MEMBERSHIP_HISTORY_SUBCOLLECTION = "history"
    const val ADMINS = "admins"
    const val CERTIFICATES = "certificates"
    const val ADMIN_AUDIT_LOGS = "adminAuditLogs"

    fun deterministicRegistrationId(competitionId: String, userId: String): String =
        "${competitionId}_$userId"

    fun deterministicSubmissionId(competitionId: String, userId: String): String =
        "${competitionId}_$userId"

    fun deterministicCertificateId(competitionId: String, userId: String): String =
        "cert_${competitionId}_$userId"
}

@Keep
@IgnoreExtraProperties
data class FirestoreCompetitionDocument(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val category: String = CompetitionCategory.DRAWING.name,
    val description: String = "",
    val topic: String = "",
    val totalSlots: Long = 100L,
    val availableSlots: Long = 100L,
    val registrationDeadline: String = "",
    val submissionDeadline: String = "",
    val registrationDeadlineAt: Timestamp? = null,
    val submissionDeadlineAt: Timestamp? = null,
    val rules: List<String> = emptyList(),
    val eligibility: List<String> = emptyList(),
    val recognitionHighlight: String = "",
    val recognitionHighlights: List<String> = emptyList(),
    val status: String = CompetitionStatus.REGISTRATION_OPEN.name,
    val bannerPreset: String = CompetitionCategory.DRAWING.name,
    val bannerImageUrl: String? = null,
    val featured: Boolean = false,
    val published: Boolean = false,
    val hostName: String = "",
    val tags: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCategory(): CompetitionCategory =
        CompetitionCategory.entries.firstOrNull { it.name == category } ?: CompetitionCategory.DRAWING

    fun resolvedStatus(): CompetitionStatus =
        CompetitionStatus.entries.firstOrNull { it.name == status } ?: CompetitionStatus.UPCOMING
}

@Keep
@IgnoreExtraProperties
data class FirestoreRegistrationDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val competitionId: String = "",
    val competitionName: String = "",
    val competitionCategory: String = CompetitionCategory.DRAWING.name,
    val competitionTopic: String = "",
    val participantName: String = "",
    val emailAddress: String = "",
    val phoneNumber: String = "",
    val submissionDeadline: String = "",
    val status: String = RegistrationStatus.CONFIRMED.name,
    val rulesAccepted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedStatus(): RegistrationStatus =
        RegistrationStatus.entries.firstOrNull { it.name == status } ?: RegistrationStatus.CONFIRMED
}

@Keep
@IgnoreExtraProperties
data class FirestoreSubmissionDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val competitionId: String = "",
    val registrationId: String = "",
    val competitionTitle: String = "",
    val competitionTopic: String = "",
    val category: String = CompetitionCategory.DRAWING.name,
    val entryTitle: String = "",
    val creatorNotes: String = "",
    val attachmentName: String = "",
    val mediaUrl: String = "",
    val storagePath: String? = null,
    val mimeType: String = "",
    val fileSizeBytes: Long = 0L,
    val durationMillis: Long? = null,
    val status: String = SubmissionStatus.PENDING_REVIEW.name,
    val rejectionReason: String? = null,
    val reviewFeedback: String? = null,
    val reviewedBy: String? = null,
    @ServerTimestamp val reviewedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedStatus(): SubmissionStatus =
        SubmissionStatus.entries.firstOrNull { it.name == status } ?: SubmissionStatus.PENDING_REVIEW
}

@Keep
@IgnoreExtraProperties
data class FirestoreWinnerDocument(
    @DocumentId val id: String = "",
    val competitionId: String = "",
    val competitionTitle: String? = null,
    val submissionId: String? = null,
    val userId: String = "",
    val creatorName: String = "",
    val creatorHandle: String = "",
    val city: String? = null,
    val title: String = "",
    val category: String = CompetitionCategory.DRAWING.name,
    val placement: String = "",
    val rank: Long? = null,
    val seasonLabel: String = "",
    val summary: String = "",
    val judgeCitation: String? = null,
    val juryScore: Double? = null,
    val membershipTier: String? = null,
    val bannerPreset: String = CompetitionCategory.DRAWING.name,
    val imageUrl: String? = null,
    val applauseCount: Long = 0L,
    val published: Boolean = true,
    val declaredBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCategory(): CompetitionCategory =
        CompetitionCategory.entries.firstOrNull { it.name == category } ?: CompetitionCategory.DRAWING

    fun resolvedMembershipTier(): MembershipTier =
        MembershipTier.entries.firstOrNull { it.name == membershipTier } ?: MembershipTier.FREE
}

@Keep
@IgnoreExtraProperties
data class FirestoreLeaderboardDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val creatorName: String = "",
    val creatorHandle: String = "",
    val city: String? = null,
    val category: String = CompetitionCategory.DRAWING.name,
    val score: Double = 0.0,
    val competitionsEntered: Long? = null,
    val competitionsWon: Long = 0L,
    val certificatesCount: Long? = null,
    val signatureWorkTitle: String? = null,
    val membershipTier: String? = null,
    val seasonLabel: String = "",
    val publicVisible: Boolean = true,
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCategory(): CompetitionCategory =
        CompetitionCategory.entries.firstOrNull { it.name == category } ?: CompetitionCategory.DRAWING

    fun resolvedMembershipTier(): MembershipTier =
        MembershipTier.entries.firstOrNull { it.name == membershipTier } ?: MembershipTier.FREE
}

@Keep
@IgnoreExtraProperties
data class FirestoreNotificationDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = NotificationType.ANNOUNCEMENT.name,
    val title: String = "",
    val message: String = "",
    val unread: Boolean = true,
    val targetCompetitionId: String? = null,
    val targetCategory: String? = null,
    val opensWinnersGallery: Boolean = false,
    val opensProfileTab: Long? = null,
    val opensPremiumScreen: Boolean = false,
    val opensExploreScreen: Boolean = false,
    val deliveryChannel: String = "FIRESTORE_IN_APP",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedType(): NotificationType =
        NotificationType.entries.firstOrNull { it.name == type } ?: NotificationType.ANNOUNCEMENT
}

@Keep
@IgnoreExtraProperties
data class FirestoreArtworkDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val submissionId: String? = null,
    val artistName: String = "",
    val artistHandle: String = "",
    val artistTier: String? = null,
    val title: String = "",
    val description: String? = null,
    val competitionTitle: String? = null,
    val category: String = CompetitionCategory.DRAWING.name,
    val bannerPreset: String = CompetitionCategory.DRAWING.name,
    val imageUrl: String? = null,
    val likeCount: Long = 0L,
    val featured: Boolean = false,
    val trending: Boolean = false,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCategory(): CompetitionCategory =
        CompetitionCategory.entries.firstOrNull { it.name == category } ?: CompetitionCategory.DRAWING

    fun resolvedArtistTier(): MembershipTier =
        MembershipTier.entries.firstOrNull { it.name == artistTier } ?: MembershipTier.FREE
}

@Keep
@IgnoreExtraProperties
data class FirestoreArtworkLikeDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val artworkId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreMembershipDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tier: String = MembershipTier.FREE.name,
    val status: String = "INACTIVE",
    val planId: String = "",
    val billingProvider: String = "GOOGLE_PLAY_BILLING",
    val startedAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
    val currentPeriodEnd: Timestamp? = null,
    val monthlyPriceInr: Long? = null,
    val autoRenew: Boolean? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedTier(): MembershipTier =
        MembershipTier.entries.firstOrNull { it.name == tier } ?: MembershipTier.FREE
}

@Keep
@IgnoreExtraProperties
data class FirestoreMembershipHistoryDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "STATUS_UPDATE",
    val planId: String = "talentverse_premium_monthly",
    val amountDisplay: String? = null,
    val status: String = "INACTIVE",
    val billingProvider: String = "GOOGLE_PLAY_BILLING",
    val periodStart: Timestamp? = null,
    val periodEnd: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreCertificateDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val competitionId: String = "",
    val submissionId: String? = null,
    val recipientName: String? = null,
    val title: String = "",
    val competitionTitle: String = "",
    val category: String = CompetitionCategory.DRAWING.name,
    val badgeLabel: String = "Verified Entry",
    val verificationCode: String = "",
    val certificateRef: String = "",
    val issuedBy: String = "",
    val revoked: Boolean = false,
    @ServerTimestamp val issuedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCategory(): CompetitionCategory =
        CompetitionCategory.entries.firstOrNull { it.name == category } ?: CompetitionCategory.DRAWING
}

@Keep
@IgnoreExtraProperties
data class FirestoreAdminAuditLogDocument(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val actionType: String = "",
    val targetCollection: String = "",
    val targetDocumentId: String = "",
    val targetUserId: String? = null,
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreFcmTokenDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val token: String = "",
    val platform: String = "ANDROID",
    val appVersion: String = "1.0",
    val sdkInt: Long = 33L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
