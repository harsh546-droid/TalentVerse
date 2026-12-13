package com.example.data.model

import androidx.annotation.DrawableRes
import com.example.R

enum class CompetitionCategory(
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    @DrawableRes val defaultBannerRes: Int
) {
    DRAWING(
        title = "Drawing & Painting",
        shortTitle = "Drawing",
        subtitle = "Canvas, digital illustration, ink & fine art",
        defaultBannerRes = R.drawable.img_drawing_hero_1797047404676
    ),
    SINGING(
        title = "Singing",
        shortTitle = "Singing",
        subtitle = "Solo vocals, acoustic, classical & contemporary",
        defaultBannerRes = R.drawable.img_singing_hero_1797047406177
    ),
    STORYTELLING(
        title = "Storytelling",
        shortTitle = "Storytelling",
        subtitle = "Short fiction, spoken tales & flash narratives",
        defaultBannerRes = R.drawable.img_storytelling_hero_1797047407121
    ),
    VOICEOVER(
        title = "Voiceover",
        shortTitle = "Voiceover",
        subtitle = "Character acting, narration & commercial voice",
        defaultBannerRes = R.drawable.img_voiceover_hero_1797047407055
    )
}

enum class CompetitionStatus(val label: String) {
    UPCOMING("Upcoming"),
    REGISTRATION_OPEN("Registration Open"),
    SLOTS_FULL("Slots Full"),
    REGISTRATION_CLOSED("Registration Closed"),
    SUBMISSION_OPEN("Submission Open"),
    SUBMISSION_CLOSED("Submission Closed"),
    UNDER_EVALUATION("Under Evaluation"),
    RESULTS_ANNOUNCED("Results Announced"),
    COMPLETED("Completed")
}

enum class JoinActionState(
    val buttonLabel: String,
    val helperMessage: String,
    val isJoinEnabled: Boolean
) {
    CAN_JOIN(
        buttonLabel = "Join Free Competition",
        helperMessage = "FREE ENTRY • Reserve your creative spot at no cost",
        isJoinEnabled = true
    ),
    SUBMISSION_OPEN(
        buttonLabel = "Join Free Competition",
        helperMessage = "FREE ENTRY • Submissions are open to all creators",
        isJoinEnabled = true
    ),
    SLOTS_FULL(
        buttonLabel = "Slots Full",
        helperMessage = "All available slots for this competition have been filled.",
        isJoinEnabled = false
    ),
    REGISTRATION_CLOSED(
        buttonLabel = "Registration Closed",
        helperMessage = "The registration window for this competition has ended.",
        isJoinEnabled = false
    ),
    SUBMISSION_CLOSED(
        buttonLabel = "Submission Closed",
        helperMessage = "The submission deadline has passed and entries are locked.",
        isJoinEnabled = false
    ),
    UNDER_EVALUATION(
        buttonLabel = "Under Evaluation",
        helperMessage = "The jury panel is currently evaluating submitted entries.",
        isJoinEnabled = false
    ),
    RESULTS_ANNOUNCED(
        buttonLabel = "View Results",
        helperMessage = "Winners have been announced in the TalentVerse Winners Gallery.",
        isJoinEnabled = false
    ),
    COMPLETED(
        buttonLabel = "Completed",
        helperMessage = "This competition has concluded. Registration is disabled.",
        isJoinEnabled = false
    ),
    UPCOMING(
        buttonLabel = "Remind Me",
        helperMessage = "Free registration opens soon. Set a reminder for opening day.",
        isJoinEnabled = false
    )
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

data class JudgingCriterion(
    val title: String,
    val weightPercent: Int,
    val detail: String
)

data class CompetitionSpec(
    val label: String,
    val value: String
)

/**
 * Reusable Free Competition domain model structured for clean future Firebase Firestore
 * and Admin Dashboard integration (`competitions/{id}` documents).
 * All TalentVerse competitions are strictly free to join with community recognition & certificates.
 */
data class Competition(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: CompetitionCategory,
    val description: String,
    val topic: String,
    val totalSlots: Int,
    val availableSlots: Int,
    val registrationDeadline: String,
    val submissionDeadline: String,
    val registrationDeadlineEpochMillis: Long? = null,
    val submissionDeadlineEpochMillis: Long? = null,
    val rules: List<String>,
    val eligibility: List<String>,
    val recognitionHighlight: String = "Official Digital Certificate & Winners Gallery Spotlight",
    val recognitionHighlights: List<String> = listOf(
        "Verified Digital Achievement Certificate for top creators & finalists",
        "Permanent feature in the TalentVerse Winners Gallery",
        "Community spotlight badge on your Creator Profile"
    ),
    val status: CompetitionStatus,
    @DrawableRes val bannerImage: Int,
    val bannerImageUrl: String? = null,
    val isFeatured: Boolean = false,
    val isPublished: Boolean = true,
    val createdAtEpochMillis: Long = 0L,
    val hostName: String,
    val deadlineLabel: String,
    val scheduleDateLabel: String,
    val specs: List<CompetitionSpec>,
    val judgingCriteria: List<JudgingCriterion>,
    val tags: List<String>,
    val creativePrompt: String? = null,
    val sampleScript: String? = null,
    val mediumOptions: List<String> = emptyList(),
    val vocalKeyOrGenre: String? = null
) {
    val bannerRes: Int
        get() = bannerImage

    val registeredCount: Int
        get() = (totalSlots - availableSlots).coerceAtLeast(0)

    val participantsCount: Int
        get() = registeredCount

    val remainingSlots: Int
        get() = availableSlots.coerceAtLeast(0)

    val entryLabel: String
        get() = "FREE ENTRY"

    val isSlotsFull: Boolean
        get() = status == CompetitionStatus.SLOTS_FULL ||
            (totalSlots > 0 && availableSlots <= 0 &&
                (status == CompetitionStatus.REGISTRATION_OPEN || status == CompetitionStatus.SUBMISSION_OPEN))

    val effectiveStatus: CompetitionStatus
        get() = if (
            availableSlots <= 0 &&
            (status == CompetitionStatus.REGISTRATION_OPEN || status == CompetitionStatus.SUBMISSION_OPEN)
        ) {
            CompetitionStatus.SLOTS_FULL
        } else {
            status
        }

    fun isRegistrationDeadlinePassed(nowMillis: Long): Boolean {
        if (status == CompetitionStatus.REGISTRATION_CLOSED ||
            status == CompetitionStatus.SUBMISSION_CLOSED ||
            status == CompetitionStatus.UNDER_EVALUATION ||
            status == CompetitionStatus.RESULTS_ANNOUNCED ||
            status == CompetitionStatus.COMPLETED
        ) {
            return true
        }
        val deadlineMillis = registrationDeadlineEpochMillis ?: return false
        return nowMillis > deadlineMillis
    }

    fun isSubmissionDeadlinePassed(nowMillis: Long): Boolean {
        if (status == CompetitionStatus.SUBMISSION_CLOSED ||
            status == CompetitionStatus.UNDER_EVALUATION ||
            status == CompetitionStatus.RESULTS_ANNOUNCED ||
            status == CompetitionStatus.COMPLETED
        ) {
            return true
        }
        val deadlineMillis = submissionDeadlineEpochMillis ?: return false
        return nowMillis > deadlineMillis
    }

    fun canAcceptSubmissions(nowMillis: Long): Boolean {
        if (status == CompetitionStatus.UPCOMING) return false
        return !isSubmissionDeadlinePassed(nowMillis)
    }

    fun resolveJoinActionState(): JoinActionState = when (effectiveStatus) {
        CompetitionStatus.UPCOMING -> JoinActionState.UPCOMING
        CompetitionStatus.REGISTRATION_OPEN -> {
            if (availableSlots <= 0) JoinActionState.SLOTS_FULL else JoinActionState.CAN_JOIN
        }
        CompetitionStatus.SUBMISSION_OPEN -> {
            if (availableSlots <= 0) JoinActionState.SLOTS_FULL else JoinActionState.SUBMISSION_OPEN
        }
        CompetitionStatus.SLOTS_FULL -> JoinActionState.SLOTS_FULL
        CompetitionStatus.REGISTRATION_CLOSED -> JoinActionState.REGISTRATION_CLOSED
        CompetitionStatus.SUBMISSION_CLOSED -> JoinActionState.SUBMISSION_CLOSED
        CompetitionStatus.UNDER_EVALUATION -> JoinActionState.UNDER_EVALUATION
        CompetitionStatus.RESULTS_ANNOUNCED -> JoinActionState.RESULTS_ANNOUNCED
        CompetitionStatus.COMPLETED -> JoinActionState.COMPLETED
    }
}

enum class RegistrationStatus(val label: String) {
    CONFIRMED("Confirmed"),
    UNDER_EVALUATION("Under Evaluation"),
    COMPLETED("Completed")
}

/**
 * Reusable Free Registration domain model structured for local persistence today
 * and clean Firebase Firestore (`registrations/{registrationId}`) integration later.
 */
data class CompetitionRegistration(
    val registrationId: String,
    val competitionId: String,
    val competitionName: String,
    val competitionCategory: CompetitionCategory,
    val competitionTopic: String,
    val participantName: String,
    val emailAddress: String,
    val phoneNumber: String,
    val registrationDateLabel: String,
    val registeredAtEpochMillis: Long,
    val submissionDeadline: String,
    val status: RegistrationStatus = RegistrationStatus.CONFIRMED,
    val rulesAccepted: Boolean = true
)

data class RegistrationRequest(
    val competitionId: String,
    val participantName: String,
    val emailAddress: String,
    val phoneNumber: String,
    val rulesAccepted: Boolean
)

data class RegistrationValidationErrors(
    val participantNameError: String? = null,
    val emailError: String? = null,
    val phoneError: String? = null,
    val rulesError: String? = null,
    val generalError: String? = null
) {
    val hasErrors: Boolean
        get() = participantNameError != null ||
            emailError != null ||
            phoneError != null ||
            rulesError != null ||
            generalError != null
}

sealed interface RegistrationSubmitResult {
    data class Success(val registration: CompetitionRegistration) : RegistrationSubmitResult
    data class ValidationFailed(val errors: RegistrationValidationErrors) : RegistrationSubmitResult
    data class DuplicateRegistration(val existing: CompetitionRegistration) : RegistrationSubmitResult
    data class RegistrationUnavailable(val reason: String) : RegistrationSubmitResult
}

sealed interface CompetitionDetailUiState {
    data object Loading : CompetitionDetailUiState
    data class Success(val competition: Competition) : CompetitionDetailUiState
    data class Empty(val message: String) : CompetitionDetailUiState
    data class Error(val message: String) : CompetitionDetailUiState
}

sealed interface CompetitionsLoadState {
    data object Loading : CompetitionsLoadState
    data object Ready : CompetitionsLoadState
    data object Empty : CompetitionsLoadState
    data class Error(val message: String) : CompetitionsLoadState
}

data class WinnerEntry(
    val id: String,
    val rank: Int,
    val competitionTitle: String,
    val category: CompetitionCategory,
    val winnerName: String,
    val winnerHandle: String,
    val city: String,
    val entryTitle: String,
    val entrySummary: String,
    val judgeCitation: String,
    @DrawableRes val imageRes: Int,
    val applauseCount: Int,
    val seasonLabel: String,
    val membershipTier: MembershipTier = MembershipTier.FREE,
    val juryScore: Double = 94.0,
    val userId: String? = null,
    val competitionId: String? = null,
    val imageUrl: String? = null,
    val createdAtEpochMillis: Long = 0L
)

/**
 * Community Leaderboard entry ranked strictly by genuine competition performance.
 *
 * FAIRNESS INVARIANT: [membershipTier] is strictly visual recognition and must NEVER
 * influence [competitionScore] or [rank].
 */
data class LeaderboardEntry(
    val id: String,
    val rank: Int = 0,
    val creatorName: String,
    val username: String,
    val city: String,
    val category: CompetitionCategory,
    val membershipTier: MembershipTier = MembershipTier.FREE,
    val competitionScore: Double,
    val competitionsEntered: Int,
    val winsCount: Int,
    val certificatesCount: Int,
    val signatureWorkTitle: String,
    val userId: String? = null,
    val seasonLabel: String = "Season 5"
)

/**
 * Pure, deterministic leaderboard ranking engine.
 *
 * Guarantees that leaderboard order depends EXCLUSIVELY on genuine competition performance
 * ([LeaderboardEntry.competitionScore], tie-broken by [LeaderboardEntry.winsCount],
 * [LeaderboardEntry.competitionsEntered], and [LeaderboardEntry.username]).
 * Premium membership NEVER grants extra points or higher placement.
 */
object LeaderboardRanker {
    fun rankByPerformance(entries: List<LeaderboardEntry>): List<LeaderboardEntry> {
        return entries
            .sortedWith(
                compareByDescending<LeaderboardEntry> { it.competitionScore }
                    .thenByDescending { it.winsCount }
                    .thenByDescending { it.competitionsEntered }
                    .thenBy { it.username.lowercase() }
            )
            .mapIndexed { index, entry ->
                entry.copy(rank = index + 1)
            }
    }
}

enum class SubmissionStatus(val label: String) {
    PENDING_REVIEW("Pending Review"),
    SHORTLIST_REVIEW("Shortlist Review"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    EVALUATED("Evaluated");

    val isPending: Boolean
        get() = this == PENDING_REVIEW || this == SHORTLIST_REVIEW
}

/**
 * Reusable Submission domain model persisted locally today (app-private files + local metadata)
 * and structured for clean future Firebase Storage + Firebase Firestore integration.
 */
data class UserSubmission(
    val id: String,
    val submissionId: String = id,
    val competitionId: String,
    val competitionTitle: String,
    val competitionTopic: String = "",
    val category: CompetitionCategory,
    val entryTitle: String,
    val creatorNotes: String,
    val storyText: String = "",
    val attachmentName: String? = null,
    val attachmentUri: String? = null,
    val localFilePath: String? = null,
    val mimeType: String? = null,
    val fileSizeBytes: Long = 0L,
    val durationMillis: Long? = null,
    val submittedAtLabel: String,
    val submittedAtEpochMillis: Long = 0L,
    val status: SubmissionStatus = SubmissionStatus.PENDING_REVIEW,
    val statusLabel: String = status.label,
    val rejectionReason: String? = null,
    val reviewedAtLabel: String? = null,
    val userId: String? = null,
    val storagePath: String? = null,
    val reviewFeedback: String? = null
) {
    val displayImageModel: String?
        get() = localFilePath?.takeIf { it.isNotBlank() } ?: attachmentUri?.takeIf { it.isNotBlank() }

    val playableAudioSource: String?
        get() = localFilePath?.takeIf { it.isNotBlank() } ?: attachmentUri?.takeIf { it.isNotBlank() }
}

data class SelectedArtworkFile(
    val sourceUri: String,
    val fileName: String,
    val mimeType: String?,
    val fileSizeBytes: Long
)

data class DrawingSubmissionRequest(
    val competitionId: String,
    val artworkTitle: String,
    val artworkDescription: String,
    val artworkFile: SelectedArtworkFile
)

data class DrawingSubmissionValidationErrors(
    val titleError: String? = null,
    val descriptionError: String? = null,
    val artworkError: String? = null,
    val generalError: String? = null
) {
    val hasErrors: Boolean
        get() = titleError != null ||
            descriptionError != null ||
            artworkError != null ||
            generalError != null
}

data class SelectedAudioFile(
    val sourceUri: String,
    val fileName: String,
    val mimeType: String?,
    val fileSizeBytes: Long,
    val durationMillis: Long? = null
)

data class AudioSubmissionRequest(
    val competitionId: String,
    val title: String,
    val description: String,
    val audioFile: SelectedAudioFile
)

data class AudioSubmissionValidationErrors(
    val titleError: String? = null,
    val descriptionError: String? = null,
    val audioError: String? = null,
    val generalError: String? = null
) {
    val hasErrors: Boolean
        get() = titleError != null ||
            descriptionError != null ||
            audioError != null ||
            generalError != null
}

sealed interface SubmissionAccessStatus {
    data class Allowed(val registration: CompetitionRegistration) : SubmissionAccessStatus
    data class NotRegistered(val reason: String) : SubmissionAccessStatus
    data class NotYetOpen(val reason: String) : SubmissionAccessStatus
    data class DeadlinePassed(val reason: String) : SubmissionAccessStatus
    data class AlreadySubmitted(val existingSubmission: UserSubmission) : SubmissionAccessStatus
}

sealed interface DrawingSubmissionResult {
    data class Success(val submission: UserSubmission) : DrawingSubmissionResult
    data class ValidationFailed(val errors: DrawingSubmissionValidationErrors) : DrawingSubmissionResult
    data class AccessDenied(val accessStatus: SubmissionAccessStatus) : DrawingSubmissionResult
    data class StorageError(val message: String) : DrawingSubmissionResult
}

sealed interface AudioSubmissionResult {
    data class Success(val submission: UserSubmission) : AudioSubmissionResult
    data class ValidationFailed(val errors: AudioSubmissionValidationErrors) : AudioSubmissionResult
    data class AccessDenied(val accessStatus: SubmissionAccessStatus) : AudioSubmissionResult
    data class StorageError(val message: String) : AudioSubmissionResult
}

enum class NotificationType(val displayLabel: String) {
    NEW_COMPETITION("New Competition"),
    REGISTRATION("Registration"),
    SUBMISSION("Submission"),
    SUBMISSION_REVIEW("Review Update"),
    DEADLINE("Deadline Reminder"),
    WINNER("Winner Announced"),
    CERTIFICATE("Certificate Ready"),
    PREMIUM_MEMBERSHIP("Premium Update"),
    PLATFORM_ANNOUNCEMENT("Platform Update"),
    ANNOUNCEMENT("Announcement")
}

data class AppNotification(
    val id: String,
    val type: NotificationType,
    val title: String,
    val message: String,
    val timestampLabel: String,
    val isUnread: Boolean,
    val targetCompetitionId: String? = null,
    val targetCategory: CompetitionCategory? = null,
    val opensWinnersGallery: Boolean = false,
    val opensProfileTab: Int? = null,
    val opensPremiumScreen: Boolean = false,
    val opensExploreScreen: Boolean = false,
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
    val dateTimeLabel: String = timestampLabel,
    val deliveryChannelLabel: String = "Local In-App Event"
)

// ============================================================================
// User Profile, Achievements, Premium Membership & Advertisement Models
// ============================================================================

enum class MembershipTier(val label: String) {
    FREE("Free Member"),
    PREMIUM("Premium Member")
}

enum class ProfileThemePreset(
    val displayName: String,
    val description: String,
    val isPremiumExclusive: Boolean,
    val accentHex: Long
) {
    CLASSIC_STUDIO(
        displayName = "Classic Studio",
        description = "Standard TalentVerse creator backdrop included for all members",
        isPremiumExclusive = false,
        accentHex = 0xFFE6B450
    ),
    MIDNIGHT_AURORA(
        displayName = "Midnight Aurora",
        description = "Exclusive deep violet & cyan shimmer studio theme",
        isPremiumExclusive = true,
        accentHex = 0xFF7C3AED
    ),
    ROYAL_AMBER(
        displayName = "Royal Amber",
        description = "Exclusive warm gallery gold spotlight framing",
        isPremiumExclusive = true,
        accentHex = 0xFFF59E0B
    ),
    EMERALD_ATELIER(
        displayName = "Emerald Atelier",
        description = "Exclusive botanical jade fine-art canvas framing",
        isPremiumExclusive = true,
        accentHex = 0xFF10B981
    ),
    CRIMSON_STAGE(
        displayName = "Crimson Stage",
        description = "Exclusive velvet concert-hall spotlight framing",
        isPremiumExclusive = true,
        accentHex = 0xFFE11D48
    )
}

data class AchievementCertificate(
    val id: String,
    val title: String,
    val competitionTitle: String,
    val category: CompetitionCategory,
    val issuedDateLabel: String,
    val badgeLabel: String,
    val verificationCode: String,
    val userId: String? = null,
    val competitionId: String? = null,
    val submissionId: String? = null,
    val certificateRef: String? = null,
    val recipientName: String? = null,
    val isRevoked: Boolean = false
)

data class AdminAuditLogRecord(
    val id: String,
    val adminUid: String,
    val actionType: String,
    val targetCollection: String,
    val targetDocumentId: String,
    val targetUserId: String? = null,
    val summary: String,
    val timestampLabel: String,
    val createdAtEpochMillis: Long = 0L
)

data class CreatorProfile(
    val displayName: String,
    val handle: String,
    val bio: String,
    val primaryDiscipline: CompetitionCategory,
    val city: String,
    val joinedLabel: String,
    val avatarUri: String? = null,
    val creativeInterests: List<String> = listOf("Digital Illustration", "Acoustic Vocals", "Spoken Stories"),
    val profileBannerTagline: String = "Creating across canvas and sound",
    val membershipTier: MembershipTier = MembershipTier.FREE,
    val selectedProfileTheme: ProfileThemePreset = ProfileThemePreset.CLASSIC_STUDIO,
    val certificates: List<AchievementCertificate> = emptyList()
)

data class MembershipPlan(
    val productId: String = "talentverse_premium_monthly",
    val planName: String = "TalentVerse Premium",
    val priceDisplay: String = "₹29/month",
    val monthlyPriceInr: Int = 29,
    val freeFeatures: List<String> = listOf(
        "Create and customize your creator profile",
        "Join all free competitions across every category",
        "Upload artwork (JPG/PNG) and audio (MP3/WAV) entries",
        "Browse the Winners Gallery and community spotlights",
        "Earn verified digital certificates and achievement badges",
        "Access basic profile portfolio and participation history"
    ),
    val premiumFeatures: List<String> = listOf(
        "Premium Creator profile badge beside your username",
        "Premium Visibility in Hall of Fame & Leaderboard (distinctive cards, golden borders & subtle lighting — visual only)",
        "Exclusive profile themes (Midnight Aurora, Royal Amber, Emerald Atelier, Crimson Stage)",
        "Advanced profile analytics (portfolio views, category breakdown & engagement trends)",
        "Additional profile customization options & spotlight bio tagline"
    ),
    val fairPlayGuarantee: String = "Fair Competition Guarantee: Premium membership is strictly cosmetic and analytical. It never provides judging advantages, extra points, or leaderboard ranking boosts in any TalentVerse competition.",
    val adsNotice: String = "Note: TalentVerse remains a free, ad-supported creative community. Advertisements may still appear for both Free and Premium members."
)

enum class MembershipLifecycleStatus(val label: String) {
    INACTIVE("Free Plan"),
    ACTIVE("Active Premium"),
    EXPIRED("Expired"),
    CANCELLED("Cancelled")
}

data class MembershipHistoryEntry(
    val id: String,
    val eventType: String,
    val planId: String,
    val amountDisplay: String,
    val status: MembershipLifecycleStatus,
    val billingProviderLabel: String,
    val eventDateLabel: String,
    val periodRangeLabel: String?,
    val createdAtEpochMillis: Long
)

/**
 * Read-only server-verified Premium Membership entitlement snapshot from `/memberships/{uid}`
 * and `/memberships/{uid}/history/{historyId}`.
 *
 * Never modifiable by client SDKs — entitlements are written strictly by backend billing verification.
 */
data class MembershipStatusSummary(
    val effectiveTier: MembershipTier = MembershipTier.FREE,
    val lifecycleStatus: MembershipLifecycleStatus = MembershipLifecycleStatus.INACTIVE,
    val planId: String = "talentverse_premium_monthly",
    val priceDisplay: String = "₹29/month",
    val billingProviderLabel: String = "Google Play Billing (Server-Verified)",
    val startedAtLabel: String? = null,
    val expiresAtLabel: String? = null,
    val startedAtEpochMillis: Long? = null,
    val expiresAtEpochMillis: Long? = null,
    val autoRenew: Boolean = false,
    val isServerVerified: Boolean = false,
    val verificationNotice: String = "No active server-verified Premium subscription found on this account. Purchases are verified exclusively through Google Play Billing backend.",
    val history: List<MembershipHistoryEntry> = emptyList()
) {
    val isActivePremium: Boolean
        get() = effectiveTier == MembershipTier.PREMIUM && lifecycleStatus == MembershipLifecycleStatus.ACTIVE
}

data class CategoryPerformanceBreakdown(
    val category: CompetitionCategory,
    val entriesCount: Int,
    val approvedCount: Int
)

/**
 * Real creator analytics derived solely from Firestore registrations, submissions,
 * certificates, published community artworks, and leaderboard records.
 * Unlocked in the UI exclusively when [MembershipStatusSummary.isActivePremium] is true.
 */
data class CreatorAnalyticsSnapshot(
    val totalRegistrations: Int = 0,
    val totalSubmissions: Int = 0,
    val approvedSubmissions: Int = 0,
    val pendingSubmissions: Int = 0,
    val rejectedSubmissions: Int = 0,
    val approvalRatePercent: Int = 0,
    val totalCertificates: Int = 0,
    val totalCommunityLikes: Int = 0,
    val publishedArtworksCount: Int = 0,
    val bestLeaderboardRank: Int? = null,
    val bestLeaderboardScore: Double? = null,
    val topDiscipline: CompetitionCategory? = null,
    val categoryBreakdown: List<CategoryPerformanceBreakdown> = emptyList()
)

sealed interface BillingPurchaseResult {
    data class BillingNotConnected(
        val productId: String,
        val priceDisplay: String,
        val message: String
    ) : BillingPurchaseResult

    data class VerifiedPurchase(
        val purchaseToken: String,
        val productId: String
    ) : BillingPurchaseResult
}

data class PremiumMembershipStats(
    val totalFreeMembers: Int,
    val totalPremiumMembers: Int,
    val monthlyPriceDisplay: String = "₹29/month",
    val billingStatusLabel: String = "Google Play Billing Ready (Not Connected)"
)

enum class AdFormat(val label: String) {
    BANNER("Banner Ad"),
    NATIVE("Native Ad")
}

enum class AdPlacementId(val displayTitle: String, val screenName: String, val format: AdFormat) {
    HOME_FEED_BANNER("Home Discovery Banner", "Home Dashboard", AdFormat.BANNER),
    EXPLORE_NATIVE_FEED("Explore Inline Native Card", "Explore Competitions", AdFormat.NATIVE),
    COMPETITION_DETAIL_BANNER("Competition Detail Banner", "Competition Details", AdFormat.BANNER),
    WINNERS_NATIVE_FEED("Winners Gallery Native Card", "Winners Gallery", AdFormat.NATIVE)
}

data class AdPlacementConfig(
    val placementId: AdPlacementId,
    val enabled: Boolean = true,
    val showToFreeUsers: Boolean = true,
    val showToPremiumUsers: Boolean = true,
    val adMobUnitIdPlaceholder: String
)

data class AdNetworkConfig(
    val adsGloballyEnabled: Boolean = true,
    val adMobAppIdPlaceholder: String = "ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY",
    val sdkConnected: Boolean = false,
    val placements: List<AdPlacementConfig> = defaultPlacements()
) {
    fun isPlacementActive(placementId: AdPlacementId, tier: MembershipTier): Boolean {
        if (!adsGloballyEnabled) return false
        val config = placements.firstOrNull { it.placementId == placementId } ?: return false
        if (!config.enabled) return false
        return when (tier) {
            MembershipTier.FREE -> config.showToFreeUsers
            MembershipTier.PREMIUM -> config.showToPremiumUsers
        }
    }

    fun placementConfig(placementId: AdPlacementId): AdPlacementConfig? =
        placements.firstOrNull { it.placementId == placementId }

    companion object {
        fun defaultPlacements(): List<AdPlacementConfig> = listOf(
            AdPlacementConfig(
                placementId = AdPlacementId.HOME_FEED_BANNER,
                enabled = true,
                showToFreeUsers = true,
                showToPremiumUsers = true,
                adMobUnitIdPlaceholder = "ca-app-pub-placeholder/home_banner"
            ),
            AdPlacementConfig(
                placementId = AdPlacementId.EXPLORE_NATIVE_FEED,
                enabled = true,
                showToFreeUsers = true,
                showToPremiumUsers = true,
                adMobUnitIdPlaceholder = "ca-app-pub-placeholder/explore_native"
            ),
            AdPlacementConfig(
                placementId = AdPlacementId.COMPETITION_DETAIL_BANNER,
                enabled = true,
                showToFreeUsers = true,
                showToPremiumUsers = true,
                adMobUnitIdPlaceholder = "ca-app-pub-placeholder/detail_banner"
            ),
            AdPlacementConfig(
                placementId = AdPlacementId.WINNERS_NATIVE_FEED,
                enabled = true,
                showToFreeUsers = true,
                showToPremiumUsers = true,
                adMobUnitIdPlaceholder = "ca-app-pub-placeholder/winners_native"
            )
        )
    }
}

data class AdminUserRecord(
    val id: String,
    val displayName: String,
    val username: String,
    val city: String,
    val primaryDiscipline: CompetitionCategory,
    val membershipTier: MembershipTier,
    val competitionsJoined: Int,
    val submissionsCount: Int,
    val certificatesCount: Int,
    val isCurrentDeviceProfile: Boolean = false
)

/**
 * Editable draft payload for creating or updating free competitions from the Admin Dashboard.
 */
data class AdminCompetitionDraft(
    val id: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val category: CompetitionCategory = CompetitionCategory.DRAWING,
    val description: String = "",
    val topic: String = "",
    val maxSlotsInput: String = "100",
    val registrationDeadline: String = "",
    val submissionDeadline: String = "",
    val registrationDeadlineEpochMillis: Long? = null,
    val submissionDeadlineEpochMillis: Long? = null,
    val rules: List<String> = listOf(""),
    val eligibility: List<String> = listOf("Open to independent creators aged 14+ worldwide — 100% free entry."),
    val recognitionHighlight: String = "Official Digital Certificate & Winners Gallery Spotlight",
    val status: CompetitionStatus = CompetitionStatus.REGISTRATION_OPEN,
    @DrawableRes val bannerImage: Int = CompetitionCategory.DRAWING.defaultBannerRes,
    val bannerImageUrl: String? = null,
    val isFeatured: Boolean = false,
    val isPublished: Boolean = false,
    val hostName: String = "TalentVerse Curatorial Board"
)

data class AdminCompetitionValidationErrors(
    val titleError: String? = null,
    val descriptionError: String? = null,
    val topicError: String? = null,
    val maxSlotsError: String? = null,
    val registrationDeadlineError: String? = null,
    val submissionDeadlineError: String? = null,
    val rulesError: String? = null,
    val generalError: String? = null
) {
    val hasErrors: Boolean
        get() = titleError != null ||
            descriptionError != null ||
            topicError != null ||
            maxSlotsError != null ||
            registrationDeadlineError != null ||
            submissionDeadlineError != null ||
            rulesError != null ||
            generalError != null
}

sealed interface AdminCompetitionSaveResult {
    data class Success(val competition: Competition) : AdminCompetitionSaveResult
    data class ValidationFailed(val errors: AdminCompetitionValidationErrors) : AdminCompetitionSaveResult
    data class Error(val message: String) : AdminCompetitionSaveResult
}

sealed interface AdminActionResult {
    data class Success(val message: String) : AdminActionResult
    data class Error(val message: String) : AdminActionResult
}

data class AdminDashboardMetrics(
    val totalRegisteredUsers: Int,
    val totalCompetitions: Int,
    val activeCompetitions: Int,
    val draftCompetitions: Int,
    val totalSubmissions: Int,
    val pendingSubmissions: Int,
    val approvedSubmissions: Int,
    val rejectedSubmissions: Int,
    val premiumStats: PremiumMembershipStats,
    val activeAdPlacements: Int,
    val totalAdPlacements: Int,
    val recentlyCreatedCompetitions: List<Competition>
)
