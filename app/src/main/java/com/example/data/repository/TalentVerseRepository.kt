package com.example.data.repository

import com.example.data.firebase.SubmissionUploadState
import com.example.data.model.AchievementCertificate
import com.example.data.model.AdNetworkConfig
import com.example.data.model.AdPlacementId
import com.example.data.model.AdminActionResult
import com.example.data.model.AdminAuditLogRecord
import com.example.data.model.AdminCompetitionDraft
import com.example.data.model.AdminCompetitionSaveResult
import com.example.data.model.AppNotification
import com.example.data.model.AudioSubmissionRequest
import com.example.data.model.AudioSubmissionResult
import com.example.data.model.BillingPurchaseResult
import com.example.data.model.CommunityArtworkItem
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionDetailUiState
import com.example.data.model.CompetitionRegistration
import com.example.data.model.CompetitionsLoadState
import com.example.data.model.CreatorProfile
import com.example.data.model.DrawingSubmissionRequest
import com.example.data.model.DrawingSubmissionResult
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MembershipPlan
import com.example.data.model.MembershipStatusSummary
import com.example.data.model.MembershipTier
import com.example.data.model.NotificationPreferences
import com.example.data.model.ProfileThemePreset
import com.example.data.model.PublicArtistProfile
import com.example.data.model.PushNotificationStatus
import com.example.data.model.RegistrationRequest
import com.example.data.model.RegistrationSubmitResult
import com.example.data.model.SubmissionStatus
import com.example.data.model.UserSubmission
import com.example.data.model.WinnerEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf

/**
 * Repository contract designed for clean substitution with Firebase Firestore & Storage,
 * Firebase Cloud Messaging (FCM), Google AdMob, and Google Play Billing in future releases.
 */
interface TalentVerseRepository {
    val competitions: Flow<List<Competition>>
    val competitionsLoadState: Flow<CompetitionsLoadState>
    val registrations: Flow<List<CompetitionRegistration>>
    val winners: Flow<List<WinnerEntry>>
    val leaderboardEntries: Flow<List<LeaderboardEntry>>
    val submissions: Flow<List<UserSubmission>>
    val notifications: Flow<List<AppNotification>>
    val notificationPreferences: Flow<NotificationPreferences>
    val publicArtists: Flow<List<PublicArtistProfile>>
    val communityArtworks: Flow<List<CommunityArtworkItem>>
    val likedArtworkIds: Flow<Set<String>>
    val profile: Flow<CreatorProfile>
    val bookmarkedCompetitionIds: Flow<Set<String>>
    val remindedCompetitionIds: Flow<Set<String>>
    val applaudedWinnerIds: Flow<Set<String>>
    val adNetworkConfig: Flow<AdNetworkConfig>

    // Phase 5: Firebase Storage upload lifecycle + Admin/Certificate streams (safe defaults for local/test repos)
    val submissionUploadState: StateFlow<SubmissionUploadState>
        get() = MutableStateFlow(SubmissionUploadState.Idle)
    val adminRegistrations: Flow<List<CompetitionRegistration>>
        get() = registrations
    val adminSubmissions: Flow<List<UserSubmission>>
        get() = submissions
    val certificates: Flow<List<AchievementCertificate>>
        get() = flowOf(emptyList())
    val adminCertificates: Flow<List<AchievementCertificate>>
        get() = flowOf(emptyList())
    val adminAuditLogs: Flow<List<AdminAuditLogRecord>>
        get() = flowOf(emptyList())
    val membershipStatus: Flow<MembershipStatusSummary>
        get() = flowOf(MembershipStatusSummary())

    fun cancelActiveUpload(): Boolean = false
    fun resetUploadState() {}

    fun observeCompetitionDetail(competitionId: String): Flow<CompetitionDetailUiState>
    suspend fun refreshCompetitions()

    suspend fun registerForCompetition(request: RegistrationRequest): RegistrationSubmitResult
    suspend fun submitDrawingArtwork(request: DrawingSubmissionRequest): DrawingSubmissionResult
    suspend fun submitAudioEntry(request: AudioSubmissionRequest): AudioSubmissionResult

    suspend fun toggleBookmark(competitionId: String)
    suspend fun toggleReminder(competitionId: String)
    suspend fun toggleWinnerApplause(winnerId: String)
    suspend fun likeArtwork(artworkId: String): Boolean
    suspend fun submitEntry(
        competition: Competition,
        entryTitle: String,
        creatorNotes: String,
        storyText: String,
        attachmentName: String?,
        attachmentUri: String?
    ): UserSubmission

    // Notification Center & FCM-Ready Preferences
    fun currentPushNotificationStatus(): PushNotificationStatus
    suspend fun markNotificationRead(notificationId: String)
    suspend fun markAllNotificationsRead()
    suspend fun deleteNotification(notificationId: String)
    suspend fun updateNotificationPreferences(preferences: NotificationPreferences)

    suspend fun updateProfile(
        displayName: String,
        bio: String,
        city: String,
        primaryDiscipline: CompetitionCategory,
        username: String? = null,
        creativeInterests: List<String>? = null,
        profileBannerTagline: String? = null
    )
    suspend fun updateProfileAvatar(sourceUri: String?)

    // Premium Membership (Google Play Billing Ready — never activates without verified purchase)
    fun currentMembershipPlan(): MembershipPlan
    suspend fun requestPremiumSubscription(): BillingPurchaseResult
    suspend fun selectProfileTheme(theme: ProfileThemePreset): Result<Unit> =
        if (!theme.isPremiumExclusive) {
            Result.success(Unit)
        } else {
            Result.failure(
                IllegalStateException("Exclusive profile themes require an active server-verified Premium membership (₹29/month).")
            )
        }

    // Advertisement Management (Google AdMob Ready)
    suspend fun setGlobalAdsEnabled(enabled: Boolean)
    suspend fun setAdPlacementEnabled(placementId: AdPlacementId, enabled: Boolean)

    // Admin Dashboard (Firestore-backed with verified server-side admin enforcement)
    suspend fun saveAdminCompetition(draft: AdminCompetitionDraft): AdminCompetitionSaveResult
    suspend fun setCompetitionPublished(competitionId: String, publish: Boolean): AdminCompetitionSaveResult
    suspend fun deleteDraftCompetition(competitionId: String): AdminActionResult
    suspend fun reviewSubmission(
        submissionId: String,
        newStatus: SubmissionStatus,
        rejectionReason: String? = null
    ): AdminActionResult
    suspend fun issueCertificate(
        userId: String,
        competitionId: String,
        submissionId: String? = null,
        recipientName: String? = null,
        title: String,
        badgeLabel: String = "Verified Achievement"
    ): AdminActionResult = AdminActionResult.Error("Certificate management requires cloud admin access.")
    suspend fun setCertificateRevoked(
        certificateId: String,
        revoked: Boolean
    ): AdminActionResult = AdminActionResult.Error("Certificate management requires cloud admin access.")
    suspend fun publishPlatformAnnouncement(title: String, message: String): AdminActionResult
    suspend fun sendCompetitionAnnouncement(
        competitionId: String,
        title: String,
        message: String
    ): AdminActionResult
    suspend fun publishWinnerAnnouncement(
        competitionId: String,
        winnerName: String,
        entryTitle: String,
        summary: String
    ): AdminActionResult
    suspend fun setArtistFeatured(artistId: String, featured: Boolean): AdminActionResult
    suspend fun setArtworkFeatured(artworkId: String, featured: Boolean): AdminActionResult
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
    ): AdminActionResult = AdminActionResult.Error("Leaderboard score updates require verified cloud admin access.")
}
