package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.admin.AdminAccessDescriptor
import com.example.data.admin.AdminAccessProvider
import com.example.data.admin.DevelopmentAdminAccessProvider
import com.example.data.admin.SharedPreferencesCompetitionStore
import com.example.data.auth.AuthenticatedUser
import com.example.data.auth.FirestoreUserProfile
import com.example.data.auth.FirestoreUserProfileRepository
import com.example.data.auth.UserProfileCloudRepository
import com.example.data.feed.SharedPreferencesActivityFeedStore
import com.example.data.firebase.FirestoreCommunityAndMembershipMappers
import com.example.data.firebase.FirestoreTalentVerseMappers
import com.example.data.firebase.SubmissionUploadState
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.repository.FirestoreTalentVerseRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import com.example.data.model.AchievementCertificate
import com.example.data.model.ActivityFeedItem
import com.example.data.model.ActivityFeedItemType
import com.example.data.model.AdNetworkConfig
import com.example.data.model.AdPlacementId
import com.example.data.model.AdminActionResult
import com.example.data.model.AdminAuditLogRecord
import com.example.data.model.AdminCompetitionDraft
import com.example.data.model.AdminCompetitionSaveResult
import com.example.data.model.AdminDashboardMetrics
import com.example.data.model.AdminUserRecord
import com.example.data.model.AppNotification
import com.example.data.model.AudioSubmissionRequest
import com.example.data.model.AudioSubmissionResult
import com.example.data.model.BillingPurchaseResult
import com.example.data.model.CommunityArtworkItem
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionDetailUiState
import com.example.data.model.CompetitionRegistration
import com.example.data.model.CompetitionStatus
import com.example.data.model.CompetitionsLoadState
import com.example.data.model.CreatorAnalyticsSnapshot
import com.example.data.model.CreatorProfile
import com.example.data.model.DrawingSubmissionRequest
import com.example.data.model.DrawingSubmissionResult
import com.example.data.model.LeaderboardEntry
import com.example.data.model.LeaderboardRanker
import com.example.data.model.MembershipPlan
import com.example.data.model.MembershipStatusSummary
import com.example.data.model.MembershipTier
import com.example.data.model.NotificationPreferences
import com.example.data.model.PremiumMembershipStats
import com.example.data.model.ProfileThemePreset
import com.example.data.model.PublicArtistProfile
import com.example.data.model.PushNotificationStatus
import com.example.data.model.RegistrationRequest
import com.example.data.model.RegistrationSubmitResult
import com.example.data.model.SubmissionStatus
import com.example.data.model.ThemeMode
import com.example.data.model.UserSubmission
import com.example.data.model.WinnerEntry
import com.example.data.monetization.PlayBillingReadyMembershipManager
import com.example.data.monetization.SharedPreferencesAdConfigStore
import com.example.data.notifications.SharedPreferencesNotificationStore
import com.example.data.profile.SharedPreferencesProfileStore
import com.example.data.registration.SharedPreferencesRegistrationStore
import com.example.data.repository.SampleTalentVerseRepository
import com.example.data.repository.TalentVerseRepository
import com.example.data.submission.LocalFileSubmissionStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ExploreFilters(
    val query: String = "",
    val selectedCategory: CompetitionCategory? = null,
    val selectedStatus: CompetitionStatus? = null
)

data class TalentVerseUiState(
    val competitions: List<Competition> = emptyList(),
    val competitionsLoadState: CompetitionsLoadState = CompetitionsLoadState.Loading,
    val registrations: List<CompetitionRegistration> = emptyList(),
    val winners: List<WinnerEntry> = emptyList(),
    val leaderboardEntries: List<LeaderboardEntry> = emptyList(),
    val submissions: List<UserSubmission> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val pushNotificationStatus: PushNotificationStatus = PushNotificationStatus(),
    val publicArtists: List<PublicArtistProfile> = emptyList(),
    val communityArtworks: List<CommunityArtworkItem> = emptyList(),
    val likedArtworkIds: Set<String> = emptySet(),
    val profile: CreatorProfile = CreatorProfile(
        displayName = "Aarav Sen",
        handle = "@aarav.creates",
        bio = "",
        primaryDiscipline = CompetitionCategory.DRAWING,
        city = "Bengaluru, IN",
        joinedLabel = "Member since Season 4"
    ),
    val bookmarkedIds: Set<String> = emptySet(),
    val remindedIds: Set<String> = emptySet(),
    val applaudedWinnerIds: Set<String> = emptySet(),
    val adNetworkConfig: AdNetworkConfig = AdNetworkConfig(),
    val membershipPlan: MembershipPlan = MembershipPlan(),
    val membershipStatus: MembershipStatusSummary = MembershipStatusSummary(),
    val exploreFilters: ExploreFilters = ExploreFilters(),
    val selectedWinnersCategory: CompetitionCategory? = null,
    val selectedProfileTab: Int = 0,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val adminAccess: AdminAccessDescriptor = DevelopmentAdminAccessProvider().currentAccess(),
    val authenticatedUser: AuthenticatedUser? = null,
    val cloudProfileSyncWarning: String? = null,
    val submissionUploadState: SubmissionUploadState = SubmissionUploadState.Idle,
    val adminRegistrations: List<CompetitionRegistration> = emptyList(),
    val adminSubmissions: List<UserSubmission> = emptyList(),
    val adminCertificates: List<AchievementCertificate> = emptyList(),
    val adminAuditLogs: List<AdminAuditLogRecord> = emptyList()
) {
    val creatorAnalytics: CreatorAnalyticsSnapshot
        get() = FirestoreCommunityAndMembershipMappers.computeCreatorAnalytics(
            userId = authenticatedUser?.uid,
            profile = profile,
            registrations = registrations,
            submissions = submissions,
            artworks = communityArtworks,
            leaderboard = filteredLeaderboard
        )
    val publishedCompetitions: List<Competition>
        get() = competitions.filter { it.isPublished }

    val featuredCompetitions: List<Competition>
        get() = publishedCompetitions.filter { it.isFeatured }

    val upcomingCompetitions: List<Competition>
        get() = publishedCompetitions.filter { it.status == CompetitionStatus.UPCOMING }

    val filteredExploreCompetitions: List<Competition>
        get() = publishedCompetitions.filter { comp ->
            val matchesCategory = exploreFilters.selectedCategory == null ||
                comp.category == exploreFilters.selectedCategory
            val matchesStatus = exploreFilters.selectedStatus == null ||
                comp.status == exploreFilters.selectedStatus
            val q = exploreFilters.query.trim()
            val matchesQuery = q.isEmpty() ||
                comp.title.contains(q, ignoreCase = true) ||
                comp.subtitle.contains(q, ignoreCase = true) ||
                comp.topic.contains(q, ignoreCase = true) ||
                comp.category.title.contains(q, ignoreCase = true) ||
                comp.tags.any { it.contains(q, ignoreCase = true) }
            matchesCategory && matchesStatus && matchesQuery
        }

    val filteredWinners: List<WinnerEntry>
        get() = winners.filter { entry ->
            selectedWinnersCategory == null || entry.category == selectedWinnersCategory
        }

    /**
     * Strictly performance-ranked leaderboard for the selected category (or global).
     * Re-ranked purely on genuine competition scores; Premium membership never alters rank.
     */
    val filteredLeaderboard: List<LeaderboardEntry>
        get() {
            val matching = leaderboardEntries.filter { entry ->
                selectedWinnersCategory == null || entry.category == selectedWinnersCategory
            }
            return LeaderboardRanker.rankByPerformance(matching)
        }

    val unreadNotifications: List<AppNotification>
        get() = notifications.filter { it.isUnread }

    val readNotifications: List<AppNotification>
        get() = notifications.filterNot { it.isUnread }

    val unreadNotificationsCount: Int
        get() = notifications.count { it.isUnread }

    val featuredArtists: List<PublicArtistProfile>
        get() = publicArtists.filter { it.isFeatured }.ifEmpty { publicArtists.take(3) }

    val trendingAndFeaturedArtworks: List<CommunityArtworkItem>
        get() = communityArtworks.sortedWith(
            compareByDescending<CommunityArtworkItem> { it.isFeatured }
                .thenByDescending { it.isTrending }
                .thenByDescending { it.likeCount }
        )

    val premiumArtistHighlights: List<PublicArtistProfile>
        get() = publicArtists.filter { it.membershipTier == MembershipTier.PREMIUM }

    /**
     * Live Home Activity Feed combining recently launched competitions, announced winners,
     * featured artists, trending artworks, recently uploaded submissions, and Premium highlights.
     */
    val activityFeed: List<ActivityFeedItem>
        get() = buildList {
            // 1. Recently launched competitions
            publishedCompetitions
                .sortedByDescending { it.createdAtEpochMillis }
                .take(2)
                .forEach { comp ->
                    add(
                        ActivityFeedItem(
                            id = "feed_comp_${comp.id}",
                            type = ActivityFeedItemType.RECENT_COMPETITION,
                            title = comp.title,
                            subtitle = "${comp.category.shortTitle} • ${comp.availableSlots} free slots open • Closes ${comp.registrationDeadline}",
                            badgeLabel = ActivityFeedItemType.RECENT_COMPETITION.badgeLabel,
                            timestampLabel = "Live • ${comp.scheduleDateLabel}",
                            createdAtEpochMillis = comp.createdAtEpochMillis,
                            category = comp.category,
                            targetCompetitionId = comp.id,
                            imageRes = comp.bannerRes
                        )
                    )
                }

            // 2. Recently announced winners
            winners.take(2).forEachIndexed { idx, winner ->
                add(
                    ActivityFeedItem(
                        id = "feed_win_${winner.id}",
                        type = ActivityFeedItemType.WINNER_ANNOUNCEMENT,
                        title = "${winner.winnerName} won #${winner.rank} Place",
                        subtitle = "\"${winner.entryTitle}\" in ${winner.competitionTitle}",
                        badgeLabel = ActivityFeedItemType.WINNER_ANNOUNCEMENT.badgeLabel,
                        timestampLabel = winner.seasonLabel,
                        createdAtEpochMillis = winner.createdAtEpochMillis.takeIf { it > 0L } ?: (4_000_000L - idx),
                        category = winner.category,
                        isPremiumHighlight = winner.membershipTier == MembershipTier.PREMIUM,
                        opensWinnersGallery = true,
                        imageRes = winner.imageRes
                    )
                )
            }

            // 3. Recently uploaded creative submissions
            submissions.take(2).forEach { sub ->
                add(
                    ActivityFeedItem(
                        id = "feed_sub_${sub.id}",
                        type = ActivityFeedItemType.RECENT_SUBMISSION,
                        title = "Uploaded: ${sub.entryTitle}",
                        subtitle = "${sub.category.shortTitle} entry for ${sub.competitionTitle} • ${sub.status.label}",
                        badgeLabel = ActivityFeedItemType.RECENT_SUBMISSION.badgeLabel,
                        timestampLabel = sub.submittedAtLabel,
                        createdAtEpochMillis = sub.submittedAtEpochMillis,
                        category = sub.category,
                        targetCompetitionId = sub.competitionId,
                        opensProfileSubmissions = true
                    )
                )
            }

            // 4. Featured artist spotlight
            featuredArtists.firstOrNull()?.let { artist ->
                add(
                    ActivityFeedItem(
                        id = "feed_artist_${artist.id}",
                        type = ActivityFeedItemType.FEATURED_ARTIST,
                        title = "Featured Artist: ${artist.displayName}",
                        subtitle = "${artist.username} • ${artist.primaryDiscipline.shortTitle} • ${artist.winsCount} wins (${artist.juryScore} pts)",
                        badgeLabel = ActivityFeedItemType.FEATURED_ARTIST.badgeLabel,
                        timestampLabel = "Featured today",
                        createdAtEpochMillis = 3_500_000L,
                        category = artist.primaryDiscipline,
                        isPremiumHighlight = artist.membershipTier == MembershipTier.PREMIUM,
                        targetArtistId = artist.id,
                        imageRes = artist.featuredWorkImageRes
                    )
                )
            }

            // 5. Trending artwork highlight
            trendingAndFeaturedArtworks.firstOrNull()?.let { art ->
                add(
                    ActivityFeedItem(
                        id = "feed_art_${art.id}",
                        type = ActivityFeedItemType.TRENDING_ARTWORK,
                        title = "Trending Artwork: ${art.title}",
                        subtitle = "By ${art.artistName} (${art.artistUsername}) • ${art.likeCount} likes",
                        badgeLabel = ActivityFeedItemType.TRENDING_ARTWORK.badgeLabel,
                        timestampLabel = art.timestampLabel,
                        createdAtEpochMillis = art.createdAtEpochMillis,
                        category = art.category,
                        isPremiumHighlight = art.artistTier == MembershipTier.PREMIUM,
                        targetArtistId = art.artistId,
                        targetArtworkId = art.id,
                        imageRes = art.imageRes
                    )
                )
            }

            // 6. Premium member highlight
            premiumArtistHighlights.firstOrNull()?.let { prem ->
                add(
                    ActivityFeedItem(
                        id = "feed_prem_${prem.id}",
                        type = ActivityFeedItemType.PREMIUM_HIGHLIGHT,
                        title = "Premium Highlight: ${prem.displayName}",
                        subtitle = "${prem.username} • Signature work \"${prem.featuredWorkTitle}\" • ${prem.city}",
                        badgeLabel = ActivityFeedItemType.PREMIUM_HIGHLIGHT.badgeLabel,
                        timestampLabel = "Community Spotlight",
                        createdAtEpochMillis = 3_000_000L,
                        category = prem.primaryDiscipline,
                        isPremiumHighlight = true,
                        targetArtistId = prem.id,
                        imageRes = prem.featuredWorkImageRes
                    )
                )
            }
        }

    val bookmarkedCompetitions: List<Competition>
        get() = publishedCompetitions.filter { it.id in bookmarkedIds }

    val registeredCompetitionIds: Set<String>
        get() = registrations.map { it.competitionId }.toSet()

    val artworkGallerySubmissions: List<UserSubmission>
        get() = submissions.filter { it.category == CompetitionCategory.DRAWING }

    val audioPortfolioSubmissions: List<UserSubmission>
        get() = submissions.filter { it.category != CompetitionCategory.DRAWING }

    val adminUsers: List<AdminUserRecord>
        get() {
            val currentUserRecord = AdminUserRecord(
                id = "user_device_primary",
                displayName = profile.displayName,
                username = profile.handle,
                city = profile.city,
                primaryDiscipline = profile.primaryDiscipline,
                membershipTier = profile.membershipTier,
                competitionsJoined = registrations.size,
                submissionsCount = submissions.size,
                certificatesCount = profile.certificates.size,
                isCurrentDeviceProfile = true
            )
            val communityRecords = winners
                .distinctBy { it.winnerHandle.lowercase() }
                .filterNot { it.winnerHandle.equals(profile.handle, ignoreCase = true) }
                .map { winner ->
                    AdminUserRecord(
                        id = "user_${winner.id}",
                        displayName = winner.winnerName,
                        username = winner.winnerHandle,
                        city = winner.city,
                        primaryDiscipline = winner.category,
                        membershipTier = winner.membershipTier,
                        competitionsJoined = 1,
                        submissionsCount = 1,
                        certificatesCount = 1,
                        isCurrentDeviceProfile = false
                    )
                }
            return listOf(currentUserRecord) + communityRecords
        }

    val effectiveAdminSubmissions: List<UserSubmission>
        get() = adminSubmissions.ifEmpty { submissions }

    val effectiveAdminRegistrations: List<CompetitionRegistration>
        get() = adminRegistrations.ifEmpty { registrations }

    val adminMetrics: AdminDashboardMetrics
        get() {
            val users = adminUsers
            val reviewedPool = effectiveAdminSubmissions
            val activeCount = publishedCompetitions.count {
                it.effectiveStatus == CompetitionStatus.REGISTRATION_OPEN ||
                    it.effectiveStatus == CompetitionStatus.SUBMISSION_OPEN
            }
            val draftCount = competitions.count { !it.isPublished }
            val pendingCount = reviewedPool.count { it.status.isPending }
            val approvedCount = reviewedPool.count { it.status == SubmissionStatus.APPROVED }
            val rejectedCount = reviewedPool.count { it.status == SubmissionStatus.REJECTED }
            val recent = competitions
                .sortedWith(compareByDescending<Competition> { it.createdAtEpochMillis })
                .take(5)
            val verifiedPremiumCount = users.count { it.membershipTier == MembershipTier.PREMIUM }
            val freeMemberCount = users.size - verifiedPremiumCount
            val activeAds = if (adNetworkConfig.adsGloballyEnabled) {
                adNetworkConfig.placements.count { it.enabled }
            } else {
                0
            }
            return AdminDashboardMetrics(
                totalRegisteredUsers = maxOf(users.size, effectiveAdminRegistrations.size),
                totalCompetitions = competitions.size,
                activeCompetitions = activeCount,
                draftCompetitions = draftCount,
                totalSubmissions = reviewedPool.size,
                pendingSubmissions = pendingCount,
                approvedSubmissions = approvedCount,
                rejectedSubmissions = rejectedCount,
                premiumStats = PremiumMembershipStats(
                    totalFreeMembers = freeMemberCount,
                    totalPremiumMembers = verifiedPremiumCount,
                    monthlyPriceDisplay = membershipPlan.priceDisplay,
                    billingStatusLabel = "Google Play Billing Ready (Not Connected)"
                ),
                activeAdPlacements = activeAds,
                totalAdPlacements = adNetworkConfig.placements.size,
                recentlyCreatedCompetitions = recent
            )
        }

    fun competitionById(id: String): Competition? = competitions.firstOrNull { it.id == id }

    fun artistById(id: String): PublicArtistProfile? = publicArtists.firstOrNull { it.id == id }

    fun registrationFor(competitionId: String): CompetitionRegistration? =
        registrations.firstOrNull { it.competitionId == competitionId }

    fun submissionFor(competitionId: String): UserSubmission? =
        submissions.firstOrNull { it.competitionId == competitionId }
}

class TalentVerseViewModel(
    private val repository: TalentVerseRepository,
    private val adminAccessProvider: AdminAccessProvider = DevelopmentAdminAccessProvider(),
    private val authenticatedUser: AuthenticatedUser? = null,
    initialCloudProfile: FirestoreUserProfile? = null,
    initialSyncWarning: String? = null,
    private val cloudProfileRepository: UserProfileCloudRepository? = null
) : ViewModel() {

    private val firestoreRepository: FirestoreTalentVerseRepository? =
        repository as? FirestoreTalentVerseRepository

    private val _exploreFilters = MutableStateFlow(ExploreFilters())
    private val _selectedWinnersCategory = MutableStateFlow<CompetitionCategory?>(null)
    private val _selectedProfileTab = MutableStateFlow(0)
    private val _themeMode = MutableStateFlow(ThemeMode.DARK)
    private val _cloudSyncWarning = MutableStateFlow(initialSyncWarning)

    private val effectiveCloudSyncWarningFlow: Flow<String?> =
        firestoreRepository?.cloudSyncWarning ?: _cloudSyncWarning

    private val effectiveAdminAccessFlow: Flow<AdminAccessDescriptor> =
        firestoreRepository?.adminAccessDescriptor ?: flowOf(adminAccessProvider.currentAccess())

    // Only attach a ViewModel-level cloud profile listener when NOT already handled by FirestoreTalentVerseRepository
    private val cloudProfileFlow: StateFlow<FirestoreUserProfile?> =
        if (firestoreRepository == null &&
            authenticatedUser != null &&
            cloudProfileRepository != null &&
            authenticatedUser.uid.isNotBlank()
        ) {
            cloudProfileRepository.observeUserProfile(authenticatedUser.uid)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w("TalentVerseVM", "Error observing cloud profile", rootError)
                    _cloudSyncWarning.value = friendlyFirestoreMessage(
                        rootError,
                        "Unable to refresh cloud profile right now. Showing local studio profile."
                    )
                    emit(initialCloudProfile)
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = initialCloudProfile
                )
        } else {
            flowOf(if (firestoreRepository != null) null else initialCloudProfile).stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = if (firestoreRepository != null) null else initialCloudProfile
            )
        }

    private val repoCoreFlow = combine(
        repository.competitions,
        repository.competitionsLoadState,
        repository.winners,
        repository.submissions,
        repository.notifications
    ) { competitions, loadState, winners, submissions, notifications ->
        RepoCoreBundle(competitions, loadState, winners, submissions, notifications)
    }

    private val userFlagsFlow = combine(
        repository.profile,
        repository.bookmarkedCompetitionIds,
        repository.remindedCompetitionIds,
        repository.applaudedWinnerIds,
        repository.registrations
    ) { profile, bookmarked, reminded, applauded, registrations ->
        UserFlagsBundle(profile, bookmarked, reminded, applauded, registrations)
    }

    private val uiPreferencesFlow = combine(
        _exploreFilters,
        _selectedWinnersCategory,
        _selectedProfileTab,
        _themeMode,
        repository.adNetworkConfig
    ) { filters, winnersCategory, profileTab, themeMode, adConfig ->
        UiPreferencesBundle(filters, winnersCategory, profileTab, themeMode, adConfig)
    }

    private val communityFeedFlow = combine(
        repository.leaderboardEntries,
        repository.notificationPreferences,
        repository.publicArtists,
        repository.communityArtworks,
        repository.likedArtworkIds
    ) { leaderboard, notifPrefs, artists, artworks, likedIds ->
        CommunityFeedBundle(leaderboard, notifPrefs, artists, artworks, likedIds)
    }

    private val phase5AdminCloudFlow = combine(
        repository.submissionUploadState,
        repository.adminRegistrations,
        repository.adminSubmissions,
        repository.adminCertificates,
        repository.adminAuditLogs
    ) { uploadState, adminRegs, adminSubs, adminCerts, auditLogs ->
        Phase5CloudBundle(uploadState, adminRegs, adminSubs, adminCerts, auditLogs)
    }

    private val cloudAccountFlow = combine(
        cloudProfileFlow,
        effectiveCloudSyncWarningFlow,
        effectiveAdminAccessFlow,
        phase5AdminCloudFlow,
        repository.membershipStatus
    ) { cloudProfile, warning, adminAccess, phase5, membershipSummary ->
        CloudAccountBundle(cloudProfile, warning, adminAccess, phase5, membershipSummary)
    }

    val uiState: StateFlow<TalentVerseUiState> = combine(
        repoCoreFlow,
        userFlagsFlow,
        uiPreferencesFlow,
        communityFeedFlow,
        cloudAccountFlow
    ) { core, flags, prefs, community, cloud ->
        val mergedProfile = if (firestoreRepository != null) {
            flags.profile
        } else {
            FirestoreTalentVerseMappers.mergeProfileWithCloudAccount(
                local = flags.profile,
                authUser = authenticatedUser,
                cloud = cloud.cloudProfile
            )
        }
        TalentVerseUiState(
            competitions = core.competitions,
            competitionsLoadState = core.loadState,
            registrations = flags.registrations,
            winners = core.winners,
            leaderboardEntries = community.leaderboard,
            submissions = core.submissions,
            notifications = core.notifications,
            notificationPreferences = community.notificationPreferences,
            pushNotificationStatus = repository.currentPushNotificationStatus(),
            publicArtists = community.publicArtists,
            communityArtworks = community.communityArtworks,
            likedArtworkIds = community.likedArtworkIds,
            profile = mergedProfile,
            bookmarkedIds = flags.bookmarkedIds,
            remindedIds = flags.remindedIds,
            applaudedWinnerIds = flags.applaudedWinnerIds,
            adNetworkConfig = prefs.adNetworkConfig,
            membershipPlan = repository.currentMembershipPlan(),
            membershipStatus = cloud.membershipStatus,
            exploreFilters = prefs.exploreFilters,
            selectedWinnersCategory = prefs.selectedWinnersCategory,
            selectedProfileTab = prefs.selectedProfileTab,
            themeMode = prefs.themeMode,
            adminAccess = cloud.adminAccess,
            authenticatedUser = authenticatedUser,
            cloudProfileSyncWarning = cloud.syncWarning,
            submissionUploadState = cloud.phase5.uploadState,
            adminRegistrations = cloud.phase5.adminRegistrations,
            adminSubmissions = cloud.phase5.adminSubmissions,
            adminCertificates = cloud.phase5.adminCertificates,
            adminAuditLogs = cloud.phase5.adminAuditLogs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TalentVerseUiState(
            authenticatedUser = authenticatedUser,
            cloudProfileSyncWarning = initialSyncWarning
        )
    )

    override fun onCleared() {
        super.onCleared()
        firestoreRepository?.close()
    }

    fun observeCompetitionDetail(competitionId: String): Flow<CompetitionDetailUiState> {
        return repository.observeCompetitionDetail(competitionId)
    }

    fun retryLoadCompetitions() {
        viewModelScope.launch { repository.refreshCompetitions() }
    }

    suspend fun registerForCompetition(request: RegistrationRequest): RegistrationSubmitResult {
        return repository.registerForCompetition(request)
    }

    suspend fun submitDrawingArtwork(request: DrawingSubmissionRequest): DrawingSubmissionResult {
        return repository.submitDrawingArtwork(request)
    }

    suspend fun submitAudioEntry(request: AudioSubmissionRequest): AudioSubmissionResult {
        return repository.submitAudioEntry(request)
    }

    fun cancelActiveSubmissionUpload(): Boolean = repository.cancelActiveUpload()

    fun resetSubmissionUploadState() {
        repository.resetUploadState()
    }

    suspend fun saveAdminCompetition(draft: AdminCompetitionDraft): AdminCompetitionSaveResult {
        return repository.saveAdminCompetition(draft)
    }

    suspend fun setCompetitionPublished(
        competitionId: String,
        publish: Boolean
    ): AdminCompetitionSaveResult {
        return repository.setCompetitionPublished(competitionId, publish)
    }

    suspend fun deleteDraftCompetition(competitionId: String): AdminActionResult {
        return repository.deleteDraftCompetition(competitionId)
    }

    suspend fun reviewSubmission(
        submissionId: String,
        newStatus: SubmissionStatus,
        rejectionReason: String? = null
    ): AdminActionResult {
        return repository.reviewSubmission(submissionId, newStatus, rejectionReason)
    }

    suspend fun issueCertificate(
        userId: String,
        competitionId: String,
        submissionId: String? = null,
        recipientName: String? = null,
        title: String,
        badgeLabel: String = "Verified Achievement"
    ): AdminActionResult {
        return repository.issueCertificate(
            userId = userId,
            competitionId = competitionId,
            submissionId = submissionId,
            recipientName = recipientName,
            title = title,
            badgeLabel = badgeLabel
        )
    }

    suspend fun setCertificateRevoked(
        certificateId: String,
        revoked: Boolean
    ): AdminActionResult {
        return repository.setCertificateRevoked(certificateId, revoked)
    }

    suspend fun publishPlatformAnnouncement(title: String, message: String): AdminActionResult {
        return repository.publishPlatformAnnouncement(title, message)
    }

    suspend fun sendCompetitionAnnouncement(
        competitionId: String,
        title: String,
        message: String
    ): AdminActionResult {
        return repository.sendCompetitionAnnouncement(competitionId, title, message)
    }

    suspend fun publishWinnerAnnouncement(
        competitionId: String,
        winnerName: String,
        entryTitle: String,
        summary: String
    ): AdminActionResult {
        return repository.publishWinnerAnnouncement(competitionId, winnerName, entryTitle, summary)
    }

    suspend fun setArtistFeatured(artistId: String, featured: Boolean): AdminActionResult {
        return repository.setArtistFeatured(artistId, featured)
    }

    suspend fun setArtworkFeatured(artworkId: String, featured: Boolean): AdminActionResult {
        return repository.setArtworkFeatured(artworkId, featured)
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
        return repository.upsertLeaderboardEntry(
            userId = userId,
            creatorName = creatorName,
            creatorHandle = creatorHandle,
            category = category,
            score = score,
            competitionsWon = competitionsWon,
            competitionsEntered = competitionsEntered,
            certificatesCount = certificatesCount,
            city = city,
            signatureWorkTitle = signatureWorkTitle,
            membershipTier = membershipTier,
            seasonLabel = seasonLabel
        )
    }

    suspend fun requestPremiumSubscription(): BillingPurchaseResult {
        return repository.requestPremiumSubscription()
    }

    suspend fun selectProfileTheme(theme: ProfileThemePreset): Result<Unit> {
        return repository.selectProfileTheme(theme)
    }

    fun setGlobalAdsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setGlobalAdsEnabled(enabled) }
    }

    fun setAdPlacementEnabled(placementId: AdPlacementId, enabled: Boolean) {
        viewModelScope.launch { repository.setAdPlacementEnabled(placementId, enabled) }
    }

    fun updateExploreQuery(query: String) {
        _exploreFilters.value = _exploreFilters.value.copy(query = query)
    }

    fun selectExploreCategory(category: CompetitionCategory?) {
        _exploreFilters.value = _exploreFilters.value.copy(selectedCategory = category)
    }

    fun selectExploreStatus(status: CompetitionStatus?) {
        _exploreFilters.value = _exploreFilters.value.copy(selectedStatus = status)
    }

    fun clearExploreFilters() {
        _exploreFilters.value = ExploreFilters()
    }

    fun selectWinnersCategory(category: CompetitionCategory?) {
        _selectedWinnersCategory.value = category
    }

    fun selectProfileTab(tabIndex: Int) {
        _selectedProfileTab.value = tabIndex.coerceIn(0, 3)
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
    }

    fun toggleQuickDarkLight(currentlyDark: Boolean) {
        _themeMode.value = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
    }

    fun toggleBookmark(competitionId: String) {
        viewModelScope.launch { repository.toggleBookmark(competitionId) }
    }

    fun toggleReminder(competitionId: String) {
        viewModelScope.launch { repository.toggleReminder(competitionId) }
    }

    fun toggleWinnerApplause(winnerId: String) {
        viewModelScope.launch { repository.toggleWinnerApplause(winnerId) }
    }

    fun likeArtwork(artworkId: String) {
        viewModelScope.launch { repository.likeArtwork(artworkId) }
    }

    fun submitEntry(
        competition: Competition,
        entryTitle: String,
        creatorNotes: String,
        storyText: String,
        attachmentName: String?,
        attachmentUri: String?,
        onSubmitted: (UserSubmission) -> Unit
    ) {
        viewModelScope.launch {
            val submission = repository.submitEntry(
                competition = competition,
                entryTitle = entryTitle,
                creatorNotes = creatorNotes,
                storyText = storyText,
                attachmentName = attachmentName,
                attachmentUri = attachmentUri
            )
            onSubmitted(submission)
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch { repository.markNotificationRead(notificationId) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { repository.markAllNotificationsRead() }
    }

    fun deleteNotification(notificationId: String) {
        viewModelScope.launch { repository.deleteNotification(notificationId) }
    }

    fun updateNotificationPreferences(preferences: NotificationPreferences) {
        viewModelScope.launch { repository.updateNotificationPreferences(preferences) }
    }

    fun updateProfile(
        displayName: String,
        bio: String,
        city: String,
        primaryDiscipline: CompetitionCategory,
        username: String? = null,
        creativeInterests: List<String>? = null,
        profileBannerTagline: String? = null
    ) {
        viewModelScope.launch {
            repository.updateProfile(
                displayName = displayName,
                bio = bio,
                city = city,
                primaryDiscipline = primaryDiscipline,
                username = username,
                creativeInterests = creativeInterests,
                profileBannerTagline = profileBannerTagline
            )
            // Avoid duplicate cloud writes when FirestoreTalentVerseRepository handles sync directly
            if (firestoreRepository == null) {
                val uid = authenticatedUser?.uid
                val cloudRepo = cloudProfileRepository
                if (!uid.isNullOrBlank() && cloudRepo != null) {
                    val currentProfile = uiState.value.profile
                    val result = cloudRepo.updateProfileDetails(
                        userId = uid,
                        displayName = displayName,
                        handle = username ?: currentProfile.handle,
                        bio = bio,
                        city = city,
                        primaryDiscipline = primaryDiscipline,
                        profileBannerTagline = profileBannerTagline ?: currentProfile.profileBannerTagline,
                        creativeInterests = creativeInterests ?: currentProfile.creativeInterests
                    )
                    result.fold(
                        onSuccess = { _cloudSyncWarning.value = null },
                        onFailure = { err ->
                            _cloudSyncWarning.value = friendlyFirestoreMessage(
                                err,
                                "Saved locally. Cloud profile sync will retry when online."
                            )
                        }
                    )
                }
            }
        }
    }

    fun updateProfileAvatar(sourceUri: String?) {
        viewModelScope.launch {
            repository.updateProfileAvatar(sourceUri)
        }
    }

    private data class Phase5CloudBundle(
        val uploadState: SubmissionUploadState,
        val adminRegistrations: List<CompetitionRegistration>,
        val adminSubmissions: List<UserSubmission>,
        val adminCertificates: List<AchievementCertificate>,
        val adminAuditLogs: List<AdminAuditLogRecord>
    )

    private data class CloudAccountBundle(
        val cloudProfile: FirestoreUserProfile?,
        val syncWarning: String?,
        val adminAccess: AdminAccessDescriptor,
        val phase5: Phase5CloudBundle,
        val membershipStatus: MembershipStatusSummary
    )

    private data class RepoCoreBundle(
        val competitions: List<Competition>,
        val loadState: CompetitionsLoadState,
        val winners: List<WinnerEntry>,
        val submissions: List<UserSubmission>,
        val notifications: List<AppNotification>
    )

    private data class UserFlagsBundle(
        val profile: CreatorProfile,
        val bookmarkedIds: Set<String>,
        val remindedIds: Set<String>,
        val applaudedWinnerIds: Set<String>,
        val registrations: List<CompetitionRegistration>
    )

    private data class UiPreferencesBundle(
        val exploreFilters: ExploreFilters,
        val selectedWinnersCategory: CompetitionCategory?,
        val selectedProfileTab: Int,
        val themeMode: ThemeMode,
        val adNetworkConfig: AdNetworkConfig
    )

    private data class CommunityFeedBundle(
        val leaderboard: List<LeaderboardEntry>,
        val notificationPreferences: NotificationPreferences,
        val publicArtists: List<PublicArtistProfile>,
        val communityArtworks: List<CommunityArtworkItem>,
        val likedArtworkIds: Set<String>
    )

    companion object {
        private const val DEFAULT_LOCAL_SCOPE = "__local_default__"
        private val repositoriesByScope = mutableMapOf<String, TalentVerseRepository>()

        private fun getOrCreateAppRepository(
            context: Context,
            userId: String? = null
        ): TalentVerseRepository {
            val scopeKey = userId?.takeIf { it.isNotBlank() } ?: DEFAULT_LOCAL_SCOPE
            return synchronized(repositoriesByScope) {
                repositoriesByScope[scopeKey] ?: run {
                    val appCtx = context.applicationContext
                    SampleTalentVerseRepository(
                        registrationStore = SharedPreferencesRegistrationStore(appCtx, userId),
                        submissionStore = LocalFileSubmissionStore(appCtx, userId),
                        competitionStore = SharedPreferencesCompetitionStore(appCtx),
                        profileStore = SharedPreferencesProfileStore(appCtx, userId),
                        adConfigStore = SharedPreferencesAdConfigStore(appCtx),
                        notificationStore = SharedPreferencesNotificationStore(appCtx, userId),
                        activityFeedStore = SharedPreferencesActivityFeedStore(appCtx, userId),
                        billingProvider = PlayBillingReadyMembershipManager()
                    ).also { repositoriesByScope[scopeKey] = it }
                }
            }
        }

        fun provideFactory(
            context: Context
        ): ViewModelProvider.Factory = provideFactory(getOrCreateAppRepository(context))

        fun provideFactory(
            context: Context,
            authenticatedUser: AuthenticatedUser,
            initialCloudProfile: FirestoreUserProfile? = null,
            initialSyncWarning: String? = null
        ): ViewModelProvider.Factory {
            val appCtx = context.applicationContext
            val localDelegate = getOrCreateAppRepository(appCtx, authenticatedUser.uid)
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val firestoreRepo = FirestoreTalentVerseRepository.create(
                        context = appCtx,
                        authenticatedUser = authenticatedUser,
                        localDelegate = localDelegate,
                        competitionCacheStore = SharedPreferencesCompetitionStore(appCtx),
                        registrationCacheStore = SharedPreferencesRegistrationStore(appCtx, authenticatedUser.uid),
                        initialCloudProfile = initialCloudProfile,
                        initialSyncWarning = initialSyncWarning
                    )
                    return TalentVerseViewModel(
                        repository = firestoreRepo,
                        authenticatedUser = authenticatedUser,
                        initialCloudProfile = initialCloudProfile,
                        initialSyncWarning = initialSyncWarning,
                        cloudProfileRepository = null
                    ) as T
                }
            }
        }

        fun provideFactory(
            repository: TalentVerseRepository = SampleTalentVerseRepository(),
            authenticatedUser: AuthenticatedUser? = null,
            initialCloudProfile: FirestoreUserProfile? = null,
            initialSyncWarning: String? = null,
            cloudProfileRepository: UserProfileCloudRepository? = null
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return TalentVerseViewModel(
                    repository = repository,
                    authenticatedUser = authenticatedUser,
                    initialCloudProfile = initialCloudProfile,
                    initialSyncWarning = initialSyncWarning,
                    cloudProfileRepository = cloudProfileRepository
                ) as T
            }
        }

        val Factory: ViewModelProvider.Factory = provideFactory()
    }
}
