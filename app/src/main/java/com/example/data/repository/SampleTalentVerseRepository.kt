package com.example.data.repository

import com.example.R
import com.example.data.admin.AdminCompetitionValidator
import com.example.data.admin.CompetitionLocalStore
import com.example.data.admin.InMemoryCompetitionStore
import com.example.data.feed.ActivityFeedLocalStore
import com.example.data.feed.ActivityFeedPersistedState
import com.example.data.feed.InMemoryActivityFeedStore
import com.example.data.model.AchievementCertificate
import com.example.data.model.AdNetworkConfig
import com.example.data.model.AdPlacementId
import com.example.data.model.AdminActionResult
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
import com.example.data.model.CompetitionSpec
import com.example.data.model.CompetitionStatus
import com.example.data.model.CompetitionsLoadState
import com.example.data.model.CreatorProfile
import com.example.data.model.DrawingSubmissionRequest
import com.example.data.model.DrawingSubmissionResult
import com.example.data.model.JudgingCriterion
import com.example.data.model.LeaderboardEntry
import com.example.data.model.LeaderboardRanker
import com.example.data.model.MembershipPlan
import com.example.data.model.MembershipTier
import com.example.data.model.NotificationPreferences
import com.example.data.model.NotificationType
import com.example.data.model.ProfileThemePreset
import com.example.data.model.PublicArtistProfile
import com.example.data.model.PushNotificationStatus
import com.example.data.model.RegistrationRequest
import com.example.data.model.RegistrationStatus
import com.example.data.model.RegistrationSubmitResult
import com.example.data.model.SubmissionAccessStatus
import com.example.data.model.SubmissionStatus
import com.example.data.model.UserSubmission
import com.example.data.model.WinnerEntry
import com.example.data.monetization.AdConfigStore
import com.example.data.monetization.InMemoryAdConfigStore
import com.example.data.monetization.MembershipBillingProvider
import com.example.data.monetization.PlayBillingReadyMembershipManager
import com.example.data.notifications.FcmReadyLocalPushGateway
import com.example.data.notifications.InMemoryNotificationStore
import com.example.data.notifications.NotificationLocalStore
import com.example.data.notifications.PushNotificationGateway
import com.example.data.profile.InMemoryProfileStore
import com.example.data.profile.ProfileLocalStore
import com.example.data.registration.InMemoryRegistrationStore
import com.example.data.registration.RegistrationLocalStore
import com.example.data.registration.RegistrationValidator
import com.example.data.submission.AudioSubmissionValidator
import com.example.data.submission.DrawingSubmissionValidator
import com.example.data.submission.InMemorySubmissionStore
import com.example.data.submission.SubmissionLocalStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Sample repository with local persistence for free competitions, creator profiles,
 * registrations, submissions, and AdMob-ready / Play Billing-ready architecture.
 */
class SampleTalentVerseRepository(
    initialCompetitions: List<Competition> = seedCompetitions(),
    initialLoadState: CompetitionsLoadState = if (initialCompetitions.isEmpty()) {
        CompetitionsLoadState.Empty
    } else {
        CompetitionsLoadState.Ready
    },
    private val registrationStore: RegistrationLocalStore = InMemoryRegistrationStore(),
    private val submissionStore: SubmissionLocalStore = InMemorySubmissionStore(),
    private val competitionStore: CompetitionLocalStore = InMemoryCompetitionStore(),
    private val profileStore: ProfileLocalStore = InMemoryProfileStore(),
    private val adConfigStore: AdConfigStore = InMemoryAdConfigStore(),
    private val notificationStore: NotificationLocalStore = InMemoryNotificationStore(),
    private val activityFeedStore: ActivityFeedLocalStore = InMemoryActivityFeedStore(),
    private val pushGateway: PushNotificationGateway = FcmReadyLocalPushGateway(),
    private val billingProvider: MembershipBillingProvider = PlayBillingReadyMembershipManager(),
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : TalentVerseRepository {

    private val initialRegistrations: List<CompetitionRegistration> =
        registrationStore.loadRegistrations() ?: seedRegistrations(clockMillis()).also { seeded ->
            registrationStore.saveRegistrations(seeded)
        }

    private val initialSubmissions: List<UserSubmission> =
        submissionStore.loadSubmissions() ?: seedSubmissions(clockMillis()).also { seeded ->
            submissionStore.saveSubmissions(seeded)
        }

    private val loadedCompetitions: List<Competition> =
        competitionStore.loadCompetitions() ?: run {
            val seededIds = seedRegistrations(0L).map { it.registrationId }.toSet()
            val persistedUserCompIds = initialRegistrations
                .filter { it.registrationId !in seededIds }
                .map { it.competitionId }
                .toSet()
            val baseList = if (persistedUserCompIds.isEmpty()) {
                initialCompetitions
            } else {
                initialCompetitions.map { comp ->
                    if (comp.id in persistedUserCompIds) {
                        val nextAvailable = (comp.availableSlots - 1).coerceAtLeast(0)
                        val nextStatus = if (
                            nextAvailable == 0 &&
                            (comp.status == CompetitionStatus.REGISTRATION_OPEN ||
                                comp.status == CompetitionStatus.SUBMISSION_OPEN)
                        ) {
                            CompetitionStatus.SLOTS_FULL
                        } else {
                            comp.status
                        }
                        comp.copy(availableSlots = nextAvailable, status = nextStatus)
                    } else {
                        comp
                    }
                }
            }
            if (baseList.isNotEmpty()) {
                competitionStore.saveCompetitions(baseList)
            }
            baseList
        }

    private val _competitions = MutableStateFlow(loadedCompetitions)
    override val competitions: Flow<List<Competition>> = _competitions.asStateFlow()

    private val _competitionsLoadState = MutableStateFlow(initialLoadState)
    override val competitionsLoadState: Flow<CompetitionsLoadState> = _competitionsLoadState.asStateFlow()

    private val _registrations = MutableStateFlow(initialRegistrations)
    override val registrations: Flow<List<CompetitionRegistration>> = _registrations.asStateFlow()

    private val _winners = MutableStateFlow(seedWinners())
    override val winners: Flow<List<WinnerEntry>> = _winners.asStateFlow()

    private val _leaderboardEntries = MutableStateFlow(seedLeaderboard())
    override val leaderboardEntries: Flow<List<LeaderboardEntry>> = _leaderboardEntries.asStateFlow()

    private val _submissions = MutableStateFlow(initialSubmissions)
    override val submissions: Flow<List<UserSubmission>> = _submissions.asStateFlow()

    private val initialNotifications: List<AppNotification> =
        notificationStore.loadNotifications() ?: seedNotifications(clockMillis()).also { seeded ->
            notificationStore.saveNotifications(seeded)
        }

    private val _notifications = MutableStateFlow(initialNotifications)
    override val notifications: Flow<List<AppNotification>> = _notifications.asStateFlow()

    private val initialNotificationPrefs: NotificationPreferences =
        notificationStore.loadPreferences().also { pushGateway.syncTopicSubscriptions(it) }

    private val _notificationPreferences = MutableStateFlow(initialNotificationPrefs)
    override val notificationPreferences: Flow<NotificationPreferences> =
        _notificationPreferences.asStateFlow()

    private val initialFeedState: ActivityFeedPersistedState = activityFeedStore.loadState()

    private val _likedArtworkIds = MutableStateFlow(initialFeedState.likedArtworkIds)
    override val likedArtworkIds: Flow<Set<String>> = _likedArtworkIds.asStateFlow()

    private val _publicArtists = MutableStateFlow(
        seedPublicArtists().map { artist ->
            val featuredOverride = initialFeedState.featuredArtistIds
            if (featuredOverride != null) {
                artist.copy(isFeatured = artist.id in featuredOverride)
            } else {
                artist
            }
        }
    )
    override val publicArtists: Flow<List<PublicArtistProfile>> = _publicArtists.asStateFlow()

    private val _communityArtworks = MutableStateFlow(
        seedCommunityArtworks(clockMillis()).map { art ->
            val featuredOverride = initialFeedState.featuredArtworkIds
            val likedBoost = if (art.id in initialFeedState.likedArtworkIds) 1 else 0
            art.copy(
                likeCount = art.likeCount + likedBoost,
                isFeatured = featuredOverride?.contains(art.id) ?: art.isFeatured
            )
        }
    )
    override val communityArtworks: Flow<List<CommunityArtworkItem>> = _communityArtworks.asStateFlow()

    private val initialProfile: CreatorProfile = run {
        val verifiedTier = billingProvider.verifiedTierForCurrentUser()
        val loaded = profileStore.loadProfile() ?: seedProfile().also { profileStore.saveProfile(it) }
        val safeTheme = if (verifiedTier == MembershipTier.FREE && loaded.selectedProfileTheme.isPremiumExclusive) {
            ProfileThemePreset.CLASSIC_STUDIO
        } else {
            loaded.selectedProfileTheme
        }
        loaded.copy(
            membershipTier = verifiedTier,
            selectedProfileTheme = safeTheme,
            certificates = loaded.certificates.ifEmpty { seedCertificates() }
        )
    }

    private val _profile = MutableStateFlow(initialProfile)
    override val profile: Flow<CreatorProfile> = _profile.asStateFlow()

    private val _bookmarkedCompetitionIds = MutableStateFlow(setOf("comp_draw_gold", "comp_sing_velvet"))
    override val bookmarkedCompetitionIds: Flow<Set<String>> = _bookmarkedCompetitionIds.asStateFlow()

    private val _remindedCompetitionIds = MutableStateFlow(setOf("comp_story_lantern"))
    override val remindedCompetitionIds: Flow<Set<String>> = _remindedCompetitionIds.asStateFlow()

    private val _applaudedWinnerIds = MutableStateFlow(setOf("win_1"))
    override val applaudedWinnerIds: Flow<Set<String>> = _applaudedWinnerIds.asStateFlow()

    private val initialAdConfig: AdNetworkConfig =
        adConfigStore.loadConfig() ?: AdNetworkConfig().also { adConfigStore.saveConfig(it) }

    private val _adNetworkConfig = MutableStateFlow(initialAdConfig)
    override val adNetworkConfig: Flow<AdNetworkConfig> = _adNetworkConfig.asStateFlow()

    override fun observeCompetitionDetail(competitionId: String): Flow<CompetitionDetailUiState> {
        return combine(_competitions, _competitionsLoadState) { list, loadState ->
            when (loadState) {
                is CompetitionsLoadState.Loading -> CompetitionDetailUiState.Loading
                is CompetitionsLoadState.Error -> CompetitionDetailUiState.Error(loadState.message)
                is CompetitionsLoadState.Empty -> CompetitionDetailUiState.Empty(
                    "No competitions are currently available."
                )
                is CompetitionsLoadState.Ready -> {
                    if (competitionId.isBlank()) {
                        CompetitionDetailUiState.Error("Invalid competition reference.")
                    } else {
                        val found = list.firstOrNull { it.id == competitionId }
                        if (found != null) {
                            CompetitionDetailUiState.Success(found)
                        } else {
                            CompetitionDetailUiState.Empty(
                                "This competition could not be found or is no longer listed."
                            )
                        }
                    }
                }
            }
        }
    }

    override suspend fun refreshCompetitions() {
        _competitionsLoadState.value = CompetitionsLoadState.Loading
        val current = _competitions.value.ifEmpty { seedCompetitions() }
        _competitions.value = current
        _competitionsLoadState.value = if (current.isEmpty()) {
            CompetitionsLoadState.Empty
        } else {
            CompetitionsLoadState.Ready
        }
    }

    override suspend fun registerForCompetition(
        request: RegistrationRequest
    ): RegistrationSubmitResult {
        val now = clockMillis()
        val competition = _competitions.value.firstOrNull { it.id == request.competitionId }
            ?: return RegistrationSubmitResult.RegistrationUnavailable(
                "This competition could not be found."
            )

        // 1. Check competition eligibility: duplicates, status, deadline, and available slots
        val eligibilityIssue = RegistrationValidator.checkCompetitionEligibility(
            competition = competition,
            existingRegistrations = _registrations.value,
            nowMillis = now
        )
        if (eligibilityIssue != null) {
            return eligibilityIssue
        }

        // 2. Validate form inputs and rules acceptance
        val formErrors = RegistrationValidator.validateForm(request)
        if (formErrors.hasErrors) {
            return RegistrationSubmitResult.ValidationFailed(formErrors)
        }

        // 3. Confirm free registration, persist locally, and deduct 1 slot
        val dateLabel = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(now))
        val uniqueSuffix = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        val newRegistration = CompetitionRegistration(
            registrationId = "TV-2026-$uniqueSuffix",
            competitionId = competition.id,
            competitionName = competition.title,
            competitionCategory = competition.category,
            competitionTopic = competition.topic,
            participantName = request.participantName.trim(),
            emailAddress = request.emailAddress.trim(),
            phoneNumber = request.phoneNumber.trim(),
            registrationDateLabel = dateLabel,
            registeredAtEpochMillis = now,
            submissionDeadline = competition.submissionDeadline,
            status = RegistrationStatus.CONFIRMED,
            rulesAccepted = request.rulesAccepted
        )

        val updatedRegistrations = listOf(newRegistration) + _registrations.value
        _registrations.value = updatedRegistrations
        registrationStore.saveRegistrations(updatedRegistrations)

        _competitions.update { list ->
            list.map { comp ->
                if (comp.id == competition.id) {
                    val nextAvailable = (comp.availableSlots - 1).coerceAtLeast(0)
                    val nextStatus = if (
                        nextAvailable == 0 &&
                        (comp.status == CompetitionStatus.REGISTRATION_OPEN ||
                            comp.status == CompetitionStatus.SUBMISSION_OPEN)
                    ) {
                        CompetitionStatus.SLOTS_FULL
                    } else {
                        comp.status
                    }
                    comp.copy(availableSlots = nextAvailable, status = nextStatus)
                } else {
                    comp
                }
            }
        }
        competitionStore.saveCompetitions(_competitions.value)

        emitEventNotification(
            type = NotificationType.REGISTRATION,
            title = "Registered: ${competition.title}",
            message = "Registration ID ${newRegistration.registrationId} confirmed for ${newRegistration.participantName}. Submit your entry before ${competition.submissionDeadline}.",
            targetCompetitionId = competition.id,
            targetCategory = competition.category
        )

        return RegistrationSubmitResult.Success(newRegistration)
    }

    override suspend fun toggleBookmark(competitionId: String) {
        _bookmarkedCompetitionIds.update { current ->
            if (competitionId in current) current - competitionId else current + competitionId
        }
    }

    override suspend fun toggleReminder(competitionId: String) {
        val wasReminded = competitionId in _remindedCompetitionIds.value
        _remindedCompetitionIds.update { current ->
            if (wasReminded) current - competitionId else current + competitionId
        }
        if (!wasReminded) {
            val comp = _competitions.value.firstOrNull { it.id == competitionId }
            if (comp != null) {
                emitEventNotification(
                    type = NotificationType.DEADLINE,
                    title = "Deadline Reminder Set: ${comp.title}",
                    message = "Reminder active for ${comp.submissionDeadline}. We will keep this deadline pinned in your Notification Center.",
                    targetCompetitionId = comp.id,
                    targetCategory = comp.category
                )
            }
        }
    }

    override suspend fun likeArtwork(artworkId: String): Boolean {
        // Strictly prevent the same user from liking an artwork more than once
        if (artworkId in _likedArtworkIds.value) {
            return false
        }
        val exists = _communityArtworks.value.any { it.id == artworkId }
        if (!exists) return false

        val nextLiked = _likedArtworkIds.value + artworkId
        _likedArtworkIds.value = nextLiked
        _communityArtworks.update { list ->
            list.map { item ->
                if (item.id == artworkId) {
                    item.copy(likeCount = item.likeCount + 1)
                } else {
                    item
                }
            }
        }
        persistActivityFeedState()
        return true
    }

    override suspend fun toggleWinnerApplause(winnerId: String) {
        val alreadyApplauded = winnerId in _applaudedWinnerIds.value
        _applaudedWinnerIds.update { current ->
            if (alreadyApplauded) current - winnerId else current + winnerId
        }
        _winners.update { winnersList ->
            winnersList.map { entry ->
                if (entry.id == winnerId) {
                    val delta = if (alreadyApplauded) -1 else 1
                    entry.copy(applauseCount = (entry.applauseCount + delta).coerceAtLeast(0))
                } else {
                    entry
                }
            }
        }
    }

    override suspend fun submitDrawingArtwork(
        request: DrawingSubmissionRequest
    ): DrawingSubmissionResult {
        val now = clockMillis()
        val competition = _competitions.value.firstOrNull { it.id == request.competitionId }
            ?: return DrawingSubmissionResult.AccessDenied(
                SubmissionAccessStatus.DeadlinePassed("This competition could not be found.")
            )

        val registration = _registrations.value.firstOrNull { it.competitionId == competition.id }
        val accessStatus = DrawingSubmissionValidator.checkSubmissionAccess(
            competition = competition,
            existingRegistration = registration,
            existingSubmissions = _submissions.value,
            nowMillis = now
        )
        if (accessStatus !is SubmissionAccessStatus.Allowed) {
            return DrawingSubmissionResult.AccessDenied(accessStatus)
        }

        val validationErrors = DrawingSubmissionValidator.validateRequest(request)
        if (validationErrors.hasErrors) {
            return DrawingSubmissionResult.ValidationFailed(validationErrors)
        }

        val uniqueSuffix = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        val submissionId = "TV-SUB-2026-$uniqueSuffix"

        val persistedFile = submissionStore.persistArtworkFile(
            sourceUri = request.artworkFile.sourceUri,
            originalFileName = request.artworkFile.fileName,
            submissionId = submissionId
        ).getOrElse { error ->
            return DrawingSubmissionResult.StorageError(
                error.message ?: "Unable to save artwork file locally. Please try uploading again."
            )
        }

        val submittedAtLabel = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).format(Date(now))
        val newSubmission = UserSubmission(
            id = submissionId,
            submissionId = submissionId,
            competitionId = competition.id,
            competitionTitle = competition.title,
            competitionTopic = competition.topic,
            category = competition.category,
            entryTitle = request.artworkTitle.trim(),
            creatorNotes = request.artworkDescription.trim(),
            storyText = "",
            attachmentName = persistedFile.fileName,
            attachmentUri = persistedFile.localFileUri,
            localFilePath = persistedFile.localFilePath,
            mimeType = request.artworkFile.mimeType,
            fileSizeBytes = persistedFile.fileSizeBytes,
            submittedAtLabel = submittedAtLabel,
            submittedAtEpochMillis = now,
            status = SubmissionStatus.PENDING_REVIEW,
            statusLabel = SubmissionStatus.PENDING_REVIEW.label
        )

        val updatedSubmissions = listOf(newSubmission) + _submissions.value
        _submissions.value = updatedSubmissions
        submissionStore.saveSubmissions(updatedSubmissions)

        // Surface newly uploaded drawing artwork in the community activity feed
        val currentProfile = _profile.value
        val feedArtwork = CommunityArtworkItem(
            id = "art_sub_$submissionId",
            title = newSubmission.entryTitle,
            description = newSubmission.creatorNotes,
            artistId = "artist_device_primary",
            artistName = currentProfile.displayName,
            artistUsername = currentProfile.handle,
            artistTier = currentProfile.membershipTier,
            category = CompetitionCategory.DRAWING,
            imageRes = competition.bannerRes,
            localFilePath = newSubmission.localFilePath,
            competitionTitle = competition.title,
            likeCount = 0,
            isFeatured = false,
            isTrending = false,
            timestampLabel = "Just now",
            createdAtEpochMillis = now
        )
        _communityArtworks.update { listOf(feedArtwork) + it }

        emitEventNotification(
            type = NotificationType.SUBMISSION,
            title = "Artwork Submitted: ${newSubmission.entryTitle}",
            message = "Submission ID $submissionId saved locally for ${competition.title}. Status: Pending Review.",
            targetCompetitionId = competition.id,
            targetCategory = competition.category,
            opensProfileTab = 1
        )

        return DrawingSubmissionResult.Success(newSubmission)
    }

    override suspend fun submitAudioEntry(
        request: AudioSubmissionRequest
    ): AudioSubmissionResult {
        val now = clockMillis()
        val competition = _competitions.value.firstOrNull { it.id == request.competitionId }
            ?: return AudioSubmissionResult.AccessDenied(
                SubmissionAccessStatus.DeadlinePassed("This competition could not be found.")
            )

        if (competition.category == CompetitionCategory.DRAWING) {
            return AudioSubmissionResult.AccessDenied(
                SubmissionAccessStatus.DeadlinePassed(
                    "Audio submission is only available for Singing, Storytelling, and Voiceover competitions."
                )
            )
        }

        val registration = _registrations.value.firstOrNull { it.competitionId == competition.id }
        val accessStatus = AudioSubmissionValidator.checkSubmissionAccess(
            competition = competition,
            existingRegistration = registration,
            existingSubmissions = _submissions.value,
            nowMillis = now
        )
        if (accessStatus !is SubmissionAccessStatus.Allowed) {
            return AudioSubmissionResult.AccessDenied(accessStatus)
        }

        val validationErrors = AudioSubmissionValidator.validateRequest(request)
        if (validationErrors.hasErrors) {
            return AudioSubmissionResult.ValidationFailed(validationErrors)
        }

        val uniqueSuffix = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        val submissionId = "TV-SUB-2026-$uniqueSuffix"

        val persistedFile = submissionStore.persistAudioFile(
            sourceUri = request.audioFile.sourceUri,
            originalFileName = request.audioFile.fileName,
            submissionId = submissionId
        ).getOrElse { error ->
            return AudioSubmissionResult.StorageError(
                error.message ?: "Unable to save audio file locally. Please try uploading again."
            )
        }

        val submittedAtLabel = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).format(Date(now))
        val newSubmission = UserSubmission(
            id = submissionId,
            submissionId = submissionId,
            competitionId = competition.id,
            competitionTitle = competition.title,
            competitionTopic = competition.topic,
            category = competition.category,
            entryTitle = request.title.trim(),
            creatorNotes = request.description.trim(),
            storyText = "",
            attachmentName = persistedFile.fileName,
            attachmentUri = persistedFile.localFileUri,
            localFilePath = persistedFile.localFilePath,
            mimeType = request.audioFile.mimeType,
            fileSizeBytes = persistedFile.fileSizeBytes,
            durationMillis = request.audioFile.durationMillis,
            submittedAtLabel = submittedAtLabel,
            submittedAtEpochMillis = now,
            status = SubmissionStatus.PENDING_REVIEW,
            statusLabel = SubmissionStatus.PENDING_REVIEW.label
        )

        val updatedSubmissions = listOf(newSubmission) + _submissions.value
        _submissions.value = updatedSubmissions
        submissionStore.saveSubmissions(updatedSubmissions)

        val categoryLabel = when (competition.category) {
            CompetitionCategory.SINGING -> "Vocal Track"
            CompetitionCategory.STORYTELLING -> "Story Audio"
            CompetitionCategory.VOICEOVER -> "Voiceover Audio"
            CompetitionCategory.DRAWING -> "Audio Entry"
        }
        emitEventNotification(
            type = NotificationType.SUBMISSION,
            title = "$categoryLabel Submitted: ${newSubmission.entryTitle}",
            message = "Submission ID $submissionId saved locally for ${competition.title}. Status: Pending Review.",
            targetCompetitionId = competition.id,
            targetCategory = competition.category,
            opensProfileTab = 1
        )

        return AudioSubmissionResult.Success(newSubmission)
    }

    override suspend fun submitEntry(
        competition: Competition,
        entryTitle: String,
        creatorNotes: String,
        storyText: String,
        attachmentName: String?,
        attachmentUri: String?
    ): UserSubmission {
        val now = clockMillis()
        val alreadyRegistered = _registrations.value.any { it.competitionId == competition.id }
        val uniqueSuffix = UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.US)
        val submissionId = "TV-SUB-2026-$uniqueSuffix"
        val submittedAtLabel = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).format(Date(now))
        val newSubmission = UserSubmission(
            id = submissionId,
            submissionId = submissionId,
            competitionId = competition.id,
            competitionTitle = competition.title,
            competitionTopic = competition.topic,
            category = competition.category,
            entryTitle = entryTitle.trim(),
            creatorNotes = creatorNotes.trim(),
            storyText = storyText.trim(),
            attachmentName = attachmentName,
            attachmentUri = attachmentUri,
            localFilePath = null,
            mimeType = null,
            fileSizeBytes = 0L,
            submittedAtLabel = submittedAtLabel,
            submittedAtEpochMillis = now,
            status = SubmissionStatus.PENDING_REVIEW,
            statusLabel = SubmissionStatus.PENDING_REVIEW.label
        )
        val updatedSubmissions = listOf(newSubmission) + _submissions.value
        _submissions.value = updatedSubmissions
        submissionStore.saveSubmissions(updatedSubmissions)
        if (!alreadyRegistered) {
            _competitions.update { list ->
                list.map { comp ->
                    if (comp.id == competition.id) {
                        val nextAvailable = (comp.availableSlots - 1).coerceAtLeast(0)
                        val nextStatus = if (nextAvailable == 0 && comp.status == CompetitionStatus.REGISTRATION_OPEN) {
                            CompetitionStatus.SLOTS_FULL
                        } else {
                            comp.status
                        }
                        comp.copy(availableSlots = nextAvailable, status = nextStatus)
                    } else {
                        comp
                    }
                }
            }
        }
        emitEventNotification(
            type = NotificationType.SUBMISSION,
            title = "Entry Received: ${newSubmission.entryTitle}",
            message = "Your submission ($submissionId) for ${competition.title} is now queued for jury evaluation.",
            targetCompetitionId = competition.id,
            targetCategory = competition.category,
            opensProfileTab = 1
        )
        return newSubmission
    }

    override fun currentPushNotificationStatus(): PushNotificationStatus =
        pushGateway.currentStatus(_notificationPreferences.value)

    override suspend fun markNotificationRead(notificationId: String) {
        _notifications.update { list ->
            list.map { item ->
                if (item.id == notificationId) item.copy(isUnread = false) else item
            }
        }
        notificationStore.saveNotifications(_notifications.value)
    }

    override suspend fun markAllNotificationsRead() {
        _notifications.update { list -> list.map { it.copy(isUnread = false) } }
        notificationStore.saveNotifications(_notifications.value)
    }

    override suspend fun deleteNotification(notificationId: String) {
        _notifications.update { list -> list.filterNot { it.id == notificationId } }
        notificationStore.saveNotifications(_notifications.value)
    }

    override suspend fun updateNotificationPreferences(preferences: NotificationPreferences) {
        _notificationPreferences.value = preferences
        notificationStore.savePreferences(preferences)
        pushGateway.syncTopicSubscriptions(preferences)
    }

    override suspend fun updateProfile(
        displayName: String,
        bio: String,
        city: String,
        primaryDiscipline: CompetitionCategory,
        username: String?,
        creativeInterests: List<String>?,
        profileBannerTagline: String?
    ) {
        val normalizedHandle = username?.trim()?.takeIf { it.isNotBlank() }?.let { raw ->
            val cleaned = raw.removePrefix("@").replace("\\s+".toRegex(), ".").lowercase(Locale.US)
            "@$cleaned"
        }
        val cleanedInterests = creativeInterests
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.distinct()
            ?.take(8)
        _profile.update { current ->
            current.copy(
                displayName = displayName.trim().ifEmpty { current.displayName },
                handle = normalizedHandle ?: current.handle,
                bio = bio.trim().ifEmpty { current.bio },
                city = city.trim().ifEmpty { current.city },
                primaryDiscipline = primaryDiscipline,
                creativeInterests = cleanedInterests?.takeIf { it.isNotEmpty() } ?: current.creativeInterests,
                profileBannerTagline = profileBannerTagline?.trim()?.ifBlank { current.profileBannerTagline }
                    ?: current.profileBannerTagline
            )
        }
        profileStore.saveProfile(_profile.value)
    }

    override suspend fun updateProfileAvatar(sourceUri: String?) {
        val resolvedUri = if (sourceUri.isNullOrBlank()) {
            null
        } else {
            profileStore.persistAvatarImage(sourceUri).getOrElse { sourceUri }
        }
        _profile.update { current -> current.copy(avatarUri = resolvedUri) }
        profileStore.saveProfile(_profile.value)
    }

    override fun currentMembershipPlan(): MembershipPlan = billingProvider.currentPlan()

    override suspend fun requestPremiumSubscription(): BillingPurchaseResult {
        val result = billingProvider.requestSubscriptionPurchase()
        if (result is BillingPurchaseResult.VerifiedPurchase) {
            val verifiedTier = billingProvider.verifiedTierForCurrentUser()
            _profile.update { it.copy(membershipTier = verifiedTier) }
            profileStore.saveProfile(_profile.value)
            emitEventNotification(
                type = NotificationType.PREMIUM_MEMBERSHIP,
                title = "Premium Membership Activated",
                message = "Your verified TalentVerse Premium subscription (${result.productId}) is now active across your profile, Hall of Fame, and Leaderboard.",
                opensPremiumScreen = true
            )
        }
        return result
    }

    override suspend fun setGlobalAdsEnabled(enabled: Boolean) {
        _adNetworkConfig.update { current -> current.copy(adsGloballyEnabled = enabled) }
        adConfigStore.saveConfig(_adNetworkConfig.value)
    }

    override suspend fun setAdPlacementEnabled(placementId: AdPlacementId, enabled: Boolean) {
        _adNetworkConfig.update { current ->
            current.copy(
                placements = current.placements.map { placement ->
                    if (placement.placementId == placementId) {
                        placement.copy(enabled = enabled)
                    } else {
                        placement
                    }
                }
            )
        }
        adConfigStore.saveConfig(_adNetworkConfig.value)
    }

    override suspend fun saveAdminCompetition(
        draft: AdminCompetitionDraft
    ): AdminCompetitionSaveResult {
        val now = clockMillis()
        val existing = draft.id?.let { targetId ->
            _competitions.value.firstOrNull { it.id == targetId }
        }
        val occupiedSlots = existing?.registeredCount ?: 0

        val validationErrors = AdminCompetitionValidator.validateDraft(
            draft = draft,
            occupiedSlots = occupiedSlots,
            requirePublishChecks = draft.isPublished
        )
        if (validationErrors.hasErrors) {
            return AdminCompetitionSaveResult.ValidationFailed(validationErrors)
        }

        val generatedId = existing?.id ?: run {
            val prefix = when (draft.category) {
                CompetitionCategory.DRAWING -> "comp_draw_adm"
                CompetitionCategory.SINGING -> "comp_sing_adm"
                CompetitionCategory.STORYTELLING -> "comp_story_adm"
                CompetitionCategory.VOICEOVER -> "comp_voice_adm"
            }
            val suffix = UUID.randomUUID().toString().replace("-", "").take(6).lowercase(Locale.US)
            "${prefix}_$suffix"
        }

        val persistedBannerUrl = draft.bannerImageUrl?.takeIf { it.isNotBlank() }?.let { rawUri ->
            if (rawUri == existing?.bannerImageUrl) {
                rawUri
            } else {
                competitionStore.persistBannerImage(rawUri, generatedId).getOrElse { rawUri }
            }
        }

        val savedCompetition = AdminCompetitionValidator.buildCompetitionFromDraft(
            draft = draft,
            existing = existing,
            generatedId = generatedId,
            nowMillis = now,
            persistedBannerUrl = persistedBannerUrl
        )

        val updatedList = if (existing != null) {
            _competitions.value.map { if (it.id == existing.id) savedCompetition else it }
        } else {
            listOf(savedCompetition) + _competitions.value
        }

        _competitions.value = updatedList
        _competitionsLoadState.value = if (updatedList.isEmpty()) {
            CompetitionsLoadState.Empty
        } else {
            CompetitionsLoadState.Ready
        }
        competitionStore.saveCompetitions(updatedList)

        // Keep existing registrations & submissions displaying up-to-date competition metadata
        if (existing != null && (existing.title != savedCompetition.title ||
                existing.topic != savedCompetition.topic ||
                existing.submissionDeadline != savedCompetition.submissionDeadline)
        ) {
            val syncedRegs = _registrations.value.map { reg ->
                if (reg.competitionId == savedCompetition.id) {
                    reg.copy(
                        competitionName = savedCompetition.title,
                        competitionTopic = savedCompetition.topic,
                        submissionDeadline = savedCompetition.submissionDeadline
                    )
                } else {
                    reg
                }
            }
            _registrations.value = syncedRegs
            registrationStore.saveRegistrations(syncedRegs)

            val syncedSubs = _submissions.value.map { sub ->
                if (sub.competitionId == savedCompetition.id) {
                    sub.copy(
                        competitionTitle = savedCompetition.title,
                        competitionTopic = savedCompetition.topic
                    )
                } else {
                    sub
                }
            }
            _submissions.value = syncedSubs
            submissionStore.saveSubmissions(syncedSubs)
        }

        if (existing == null && savedCompetition.isPublished) {
            emitEventNotification(
                type = NotificationType.NEW_COMPETITION,
                title = "New Competition Live: ${savedCompetition.title}",
                message = "${savedCompetition.category.title} • ${savedCompetition.entryLabel} • ${savedCompetition.totalSlots} slots open now in Explore.",
                targetCompetitionId = savedCompetition.id,
                targetCategory = savedCompetition.category
            )
        }

        return AdminCompetitionSaveResult.Success(savedCompetition)
    }

    override suspend fun setCompetitionPublished(
        competitionId: String,
        publish: Boolean
    ): AdminCompetitionSaveResult {
        val target = _competitions.value.firstOrNull { it.id == competitionId }
            ?: return AdminCompetitionSaveResult.Error("Competition could not be found.")

        if (publish) {
            val errors = AdminCompetitionValidator.validateExistingForPublish(target)
            if (errors.hasErrors) {
                return AdminCompetitionSaveResult.ValidationFailed(errors)
            }
        }

        val updated = target.copy(isPublished = publish)
        val updatedList = _competitions.value.map { if (it.id == competitionId) updated else it }
        _competitions.value = updatedList
        competitionStore.saveCompetitions(updatedList)

        if (!target.isPublished && publish) {
            emitEventNotification(
                type = NotificationType.NEW_COMPETITION,
                title = "New Competition Published: ${updated.title}",
                message = "${updated.category.title} is now live with ${updated.availableSlots} free slots open for entry.",
                targetCompetitionId = updated.id,
                targetCategory = updated.category
            )
        }

        return AdminCompetitionSaveResult.Success(updated)
    }

    override suspend fun deleteDraftCompetition(competitionId: String): AdminActionResult {
        val target = _competitions.value.firstOrNull { it.id == competitionId }
            ?: return AdminActionResult.Error("Competition could not be found.")

        if (target.isPublished) {
            return AdminActionResult.Error("Only draft competitions can be deleted. Unpublish it first.")
        }

        val hasRegistrations = _registrations.value.any { it.competitionId == competitionId }
        val hasSubmissions = _submissions.value.any { it.competitionId == competitionId }
        if (hasRegistrations || hasSubmissions) {
            return AdminActionResult.Error(
                "Cannot delete a competition that already has participant registrations or submissions."
            )
        }

        val updatedList = _competitions.value.filterNot { it.id == competitionId }
        _competitions.value = updatedList
        competitionStore.saveCompetitions(updatedList)
        return AdminActionResult.Success("Draft \"${target.title}\" deleted.")
    }

    override suspend fun reviewSubmission(
        submissionId: String,
        newStatus: SubmissionStatus,
        rejectionReason: String?
    ): AdminActionResult {
        val target = _submissions.value.firstOrNull {
            it.id == submissionId || it.submissionId == submissionId
        } ?: return AdminActionResult.Error("Submission could not be found.")

        val cleanedReason = rejectionReason?.trim()?.ifBlank { null }
        if (newStatus == SubmissionStatus.REJECTED && cleanedReason == null) {
            return AdminActionResult.Error("Please provide a clear rejection reason before rejecting a submission.")
        }

        val reviewedLabel = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).format(Date(clockMillis()))
        val updatedSub = target.copy(
            status = newStatus,
            statusLabel = newStatus.label,
            rejectionReason = if (newStatus == SubmissionStatus.REJECTED) cleanedReason else null,
            reviewedAtLabel = if (newStatus == SubmissionStatus.PENDING_REVIEW) null else reviewedLabel
        )

        val updatedList = _submissions.value.map {
            if (it.id == target.id) updatedSub else it
        }
        _submissions.value = updatedList
        submissionStore.saveSubmissions(updatedList)

        if (newStatus == SubmissionStatus.APPROVED || newStatus == SubmissionStatus.REJECTED) {
            val statusTitle = if (newStatus == SubmissionStatus.APPROVED) {
                "Submission Approved: ${target.entryTitle}"
            } else {
                "Submission Rejected: ${target.entryTitle}"
            }
            val statusMsg = if (newStatus == SubmissionStatus.APPROVED) {
                "Your entry (${target.submissionId}) for ${target.competitionTitle} has been approved by the TalentVerse panel."
            } else {
                "Your entry (${target.submissionId}) for ${target.competitionTitle} was not accepted. Reason: $cleanedReason"
            }
            emitEventNotification(
                type = NotificationType.SUBMISSION_REVIEW,
                title = statusTitle,
                message = statusMsg,
                targetCompetitionId = target.competitionId,
                targetCategory = target.category,
                opensProfileTab = 1
            )

            // Issue a real verified digital certificate upon approval & notify the creator
            if (newStatus == SubmissionStatus.APPROVED) {
                val certId = "cert_${target.submissionId}"
                val alreadyHasCert = _profile.value.certificates.any { it.id == certId }
                if (!alreadyHasCert) {
                    val issueDate = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(clockMillis()))
                    val newCert = AchievementCertificate(
                        id = certId,
                        title = "Verified Competition Participation Certificate",
                        competitionTitle = target.competitionTitle,
                        category = target.category,
                        issuedDateLabel = issueDate,
                        badgeLabel = "Approved Entry",
                        verificationCode = "TV-CERT-${target.submissionId.takeLast(6)}"
                    )
                    _profile.update { current ->
                        current.copy(certificates = listOf(newCert) + current.certificates)
                    }
                    profileStore.saveProfile(_profile.value)

                    emitEventNotification(
                        type = NotificationType.CERTIFICATE,
                        title = "Certificate Available: ${target.competitionTitle}",
                        message = "Your verified digital certificate (${newCert.verificationCode}) for \"${target.entryTitle}\" is ready to view in your Profile.",
                        targetCategory = target.category,
                        opensProfileTab = 3
                    )
                }
            }
        }

        return AdminActionResult.Success("Submission ${target.submissionId} marked as ${newStatus.label}.")
    }

    override suspend fun publishPlatformAnnouncement(
        title: String,
        message: String
    ): AdminActionResult {
        val cleanTitle = title.trim()
        val cleanMessage = message.trim()
        if (cleanTitle.length < 4) {
            return AdminActionResult.Error("Announcement title must be at least 4 characters.")
        }
        if (cleanMessage.length < 10) {
            return AdminActionResult.Error("Announcement message must be at least 10 characters.")
        }
        emitEventNotification(
            type = NotificationType.PLATFORM_ANNOUNCEMENT,
            title = cleanTitle,
            message = cleanMessage,
            opensExploreScreen = true,
            deliveryChannelLabel = "Admin Broadcast • Local Prototype (FCM Ready)"
        )
        return AdminActionResult.Success("Platform announcement published to the Notification Center.")
    }

    override suspend fun sendCompetitionAnnouncement(
        competitionId: String,
        title: String,
        message: String
    ): AdminActionResult {
        val competition = _competitions.value.firstOrNull { it.id == competitionId }
            ?: return AdminActionResult.Error("Please select a valid competition.")
        val cleanTitle = title.trim().ifBlank { "Competition Update: ${competition.title}" }
        val cleanMessage = message.trim()
        if (cleanMessage.length < 8) {
            return AdminActionResult.Error("Please enter a clear competition announcement message (8+ characters).")
        }
        emitEventNotification(
            type = NotificationType.NEW_COMPETITION,
            title = cleanTitle,
            message = cleanMessage,
            targetCompetitionId = competition.id,
            targetCategory = competition.category,
            deliveryChannelLabel = "Competition Broadcast • Local Prototype (FCM Ready)"
        )
        return AdminActionResult.Success("Competition announcement sent for \"${competition.title}\".")
    }

    override suspend fun publishWinnerAnnouncement(
        competitionId: String,
        winnerName: String,
        entryTitle: String,
        summary: String
    ): AdminActionResult {
        val competition = _competitions.value.firstOrNull { it.id == competitionId }
            ?: return AdminActionResult.Error("Please select a competition for the winner announcement.")
        val cleanWinner = winnerName.trim()
        val cleanEntry = entryTitle.trim()
        if (cleanWinner.length < 2) {
            return AdminActionResult.Error("Please enter the winner's name.")
        }
        if (cleanEntry.length < 3) {
            return AdminActionResult.Error("Please enter the winning work title.")
        }
        val cleanSummary = summary.trim().ifBlank {
            "Selected by the TalentVerse panel for standout artistry in ${competition.title}."
        }
        val handle = "@" + cleanWinner.lowercase(Locale.US).replace("[^a-z0-9]+".toRegex(), ".")
        val newWinner = WinnerEntry(
            id = "win_adm_${UUID.randomUUID().toString().take(6)}",
            winnerName = cleanWinner,
            winnerHandle = handle,
            city = "TalentVerse Community",
            competitionTitle = competition.title,
            category = competition.category,
            rank = 1,
            seasonLabel = "Season 5 • Live Results",
            entryTitle = cleanEntry,
            entrySummary = cleanSummary,
            judgeCitation = cleanSummary,
            imageRes = competition.bannerRes,
            applauseCount = 1,
            membershipTier = MembershipTier.FREE,
            juryScore = 96.5
        )
        _winners.update { listOf(newWinner) + it }

        emitEventNotification(
            type = NotificationType.WINNER,
            title = "Winner Announced: $cleanWinner",
            message = "\"$cleanEntry\" won 1st Place in ${competition.title}! Explore the Hall of Fame to view the winning showcase.",
            targetCompetitionId = competition.id,
            targetCategory = competition.category,
            opensWinnersGallery = true,
            deliveryChannelLabel = "Winner Broadcast • Local Prototype (FCM Ready)"
        )
        return AdminActionResult.Success("Winner announcement for $cleanWinner published to Hall of Fame & Notification Center.")
    }

    override suspend fun setArtistFeatured(artistId: String, featured: Boolean): AdminActionResult {
        val target = _publicArtists.value.firstOrNull { it.id == artistId }
            ?: return AdminActionResult.Error("Artist profile not found.")
        _publicArtists.update { list ->
            list.map { if (it.id == artistId) it.copy(isFeatured = featured) else it }
        }
        persistActivityFeedState()
        val verb = if (featured) "featured on Home" else "removed from Featured Artists"
        return AdminActionResult.Success("${target.displayName} $verb.")
    }

    override suspend fun setArtworkFeatured(artworkId: String, featured: Boolean): AdminActionResult {
        val target = _communityArtworks.value.firstOrNull { it.id == artworkId }
            ?: return AdminActionResult.Error("Artwork entry not found.")
        _communityArtworks.update { list ->
            list.map { if (it.id == artworkId) it.copy(isFeatured = featured) else it }
        }
        persistActivityFeedState()
        val verb = if (featured) "featured in the Activity Feed" else "unfeatured from Spotlight Artwork"
        return AdminActionResult.Success("\"${target.title}\" $verb.")
    }

    private fun emitEventNotification(
        type: NotificationType,
        title: String,
        message: String,
        targetCompetitionId: String? = null,
        targetCategory: CompetitionCategory? = null,
        opensWinnersGallery: Boolean = false,
        opensProfileTab: Int? = null,
        opensPremiumScreen: Boolean = false,
        opensExploreScreen: Boolean = false,
        deliveryChannelLabel: String = "Local In-App Event"
    ) {
        if (!_notificationPreferences.value.isEnabledFor(type)) {
            return
        }
        val now = clockMillis()
        val formattedDateTime = formatDateTime(now)
        val notification = AppNotification(
            id = "notif_${UUID.randomUUID()}",
            type = type,
            title = title,
            message = message,
            timestampLabel = formattedDateTime,
            isUnread = true,
            targetCompetitionId = targetCompetitionId,
            targetCategory = targetCategory,
            opensWinnersGallery = opensWinnersGallery,
            opensProfileTab = opensProfileTab,
            opensPremiumScreen = opensPremiumScreen,
            opensExploreScreen = opensExploreScreen,
            createdAtEpochMillis = now,
            dateTimeLabel = formattedDateTime,
            deliveryChannelLabel = deliveryChannelLabel
        )
        _notifications.update { listOf(notification) + it }
        notificationStore.saveNotifications(_notifications.value)
        pushGateway.recordLocalDelivery(notification)
    }

    private fun persistActivityFeedState() {
        activityFeedStore.saveState(
            ActivityFeedPersistedState(
                likedArtworkIds = _likedArtworkIds.value,
                featuredArtistIds = _publicArtists.value.filter { it.isFeatured }.map { it.id }.toSet(),
                featuredArtworkIds = _communityArtworks.value.filter { it.isFeatured }.map { it.id }.toSet()
            )
        )
    }

    private fun formatDateTime(epochMillis: Long): String =
        SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).format(Date(epochMillis))

    companion object {
        private const val DAY_MS = 24L * 60L * 60L * 1000L

        fun seedCertificates(): List<AchievementCertificate> = listOf(
            AchievementCertificate(
                id = "cert_s4_draw",
                title = "Season 4 Finalist Certificate",
                competitionTitle = "Golden Hour Canvas Showcase",
                category = CompetitionCategory.DRAWING,
                issuedDateLabel = "Nov 30, 2026",
                badgeLabel = "Top 10 Finalist",
                verificationCode = "TV-CERT-S4-DRW812"
            ),
            AchievementCertificate(
                id = "cert_s4_sing",
                title = "Vocal Distinction Certificate",
                competitionTitle = "Acoustic Spotlight Sessions",
                category = CompetitionCategory.SINGING,
                issuedDateLabel = "Nov 28, 2026",
                badgeLabel = "Jury Merit",
                verificationCode = "TV-CERT-S4-SNG409"
            )
        )

        fun seedProfile(): CreatorProfile = CreatorProfile(
            displayName = "Aarav Sen",
            handle = "@aarav.creates",
            bio = "Visual storyteller, late-night sketcher, and acoustic vocalist exploring bold worlds across canvas and sound.",
            primaryDiscipline = CompetitionCategory.DRAWING,
            city = "Bengaluru, IN",
            joinedLabel = "Member since Season 4",
            avatarUri = null,
            creativeInterests = listOf(
                "Watercolor & Ink",
                "Digital Illustration",
                "Acoustic Vocals",
                "Spoken Stories"
            ),
            profileBannerTagline = "Creating across canvas and sound",
            membershipTier = MembershipTier.FREE,
            selectedProfileTheme = ProfileThemePreset.CLASSIC_STUDIO,
            certificates = seedCertificates()
        )

        fun seedRegistrations(nowMillis: Long = System.currentTimeMillis()): List<CompetitionRegistration> = listOf(
            CompetitionRegistration(
                registrationId = "TV-2026-4109",
                competitionId = "comp_draw_evaluating",
                competitionName = "Nocturne Watercolor Invitational",
                competitionCategory = CompetitionCategory.DRAWING,
                competitionTopic = "Rain-Slick Streets After Midnight",
                participantName = "Aarav Sen",
                emailAddress = "aarav.sen@talentverse.example",
                phoneNumber = "+91 98450 22109",
                registrationDateLabel = "Nov 28, 2026",
                registeredAtEpochMillis = nowMillis - (12L * DAY_MS),
                submissionDeadline = "Dec 6, 2026 (Ended)",
                status = RegistrationStatus.UNDER_EVALUATION,
                rulesAccepted = true
            )
        )

        fun seedCompetitions(nowMillis: Long = System.currentTimeMillis()): List<Competition> = listOf(
            // 1. REGISTRATION_OPEN (FREE ENTRY) — Drawing & Painting
            Competition(
                id = "comp_draw_gold",
                title = "Chromatic Horizons Art Showcase",
                subtitle = "Expressive painting & fine illustration inspired by twilight contrasts",
                category = CompetitionCategory.DRAWING,
                description = "Create an original visual piece celebrating light emerging from shadow. Traditional canvases photographed in crisp natural light and high-resolution digital paintings are equally welcome — 100% free entry.",
                topic = "Light Emerging From Shadow",
                totalSlots = 200,
                availableSlots = 42,
                registrationDeadline = "Dec 15, 2026 • 11:59 PM",
                submissionDeadline = "Dec 16, 2026 • 11:59 PM",
                registrationDeadlineEpochMillis = nowMillis + (5L * DAY_MS),
                submissionDeadlineEpochMillis = nowMillis + (6L * DAY_MS),
                rules = listOf(
                    "Artwork must be 100% original and created within the last 12 months.",
                    "Upload a single high-resolution PNG or JPG image (minimum 2000px on the longest edge).",
                    "Include a brief artist statement describing your medium and creative process.",
                    "No AI-generated imagery or traced stock photography permitted."
                ),
                eligibility = listOf(
                    "Open free of charge to individual artists aged 14 and above worldwide.",
                    "Both emerging hobbyists and professional illustrators may participate.",
                    "Limited to one original submission per artist for this season."
                ),
                recognitionHighlight = "Gold Laurel Certificate & Gallery Spotlight",
                recognitionHighlights = listOf(
                    "1st Place: Gold Laurel Digital Certificate & Featured Winners Gallery Exhibition",
                    "2nd Place: Silver Laurel Certificate & Curated Community Spotlight",
                    "3rd Place: Bronze Laurel Certificate & Written Jury Portfolio Feedback",
                    "Top Finalists: Verified TalentVerse Achievement Badge & Certificate"
                ),
                status = CompetitionStatus.REGISTRATION_OPEN,
                bannerImage = R.drawable.img_drawing_hero_1797047404676,
                isFeatured = true,
                hostName = "Atelier Lumina Guild",
                deadlineLabel = "5 days left",
                scheduleDateLabel = "Closes Dec 16",
                specs = listOf(
                    CompetitionSpec("Accepted Formats", "PNG, JPG, High-Res Scan"),
                    CompetitionSpec("Aspect Ratio", "Any (Square, Portrait, Landscape)"),
                    CompetitionSpec("Entry Limit", "1 artwork per creator"),
                    CompetitionSpec("Jury Panel", "4 Fine Art Curators")
                ),
                judgingCriteria = listOf(
                    JudgingCriterion("Originality & Vision", 35, "Fresh perspective on the twilight contrast theme."),
                    JudgingCriterion("Craft & Technique", 30, "Command of brushwork, line confidence, and texture."),
                    JudgingCriterion("Color & Lighting", 20, "Emotional depth through palette balance and focal glow."),
                    JudgingCriterion("Composition", 15, "Visual flow, framing, and spatial storytelling.")
                ),
                tags = listOf("Oil & Acrylic", "Watercolor", "Digital Paint", "Charcoal"),
                mediumOptions = listOf("Acrylic", "Watercolor", "Oil", "Digital Illustration", "Ink & Charcoal")
            ),

            // 2. SUBMISSION_OPEN (FREE ENTRY) — Singing
            Competition(
                id = "comp_sing_velvet",
                title = "Velvet Mic Vocal Championship",
                subtitle = "Unplugged acoustic & soulful vocal showcase for solo performers",
                category = CompetitionCategory.SINGING,
                description = "Step up to the virtual spotlight with a raw, heartfelt vocal performance. Whether you sing classic soul, indie folk, pop ballads, or semi-classical ragas, let your authentic timbre take center stage — completely free to join.",
                topic = "Unplugged Emotion: Raw Acoustic Vocals",
                totalSlots = 150,
                availableSlots = 9,
                registrationDeadline = "Dec 12, 2026 • 11:59 PM",
                submissionDeadline = "Dec 13, 2026 • 11:59 PM",
                registrationDeadlineEpochMillis = nowMillis + (2L * DAY_MS),
                submissionDeadlineEpochMillis = nowMillis + (3L * DAY_MS),
                rules = listOf(
                    "Submit an unedited live vocal recording between 90 seconds and 3 minutes long.",
                    "Light acoustic accompaniment or clean karaoke backing track is allowed.",
                    "Heavy pitch correction or studio vocal layering is strictly prohibited.",
                    "Original songs and reimagined covers are judged on equal footing."
                ),
                eligibility = listOf(
                    "Open free of charge to solo vocalists aged 16+ across all musical genres.",
                    "Performers may sing in any language (include English lyric summary if non-English).",
                    "Independent artists and student vocalists are welcome."
                ),
                recognitionHighlight = "Grand Vocalist Certificate & Acoustic Showcase",
                recognitionHighlights = listOf(
                    "1st Place: Grand Vocalist Certificate & Headline Winners Gallery Feature",
                    "2nd Place: Silver Mic Certificate & Featured Acoustic Community Spotlight",
                    "3rd Place: Bronze Mic Certificate & Detailed Vocal Jury Critique",
                    "Finalists: Verified TalentVerse Vocalist Distinction Certificate"
                ),
                status = CompetitionStatus.SUBMISSION_OPEN,
                bannerImage = R.drawable.img_singing_hero_1797047406177,
                isFeatured = true,
                hostName = "Resonance Live Collective",
                deadlineLabel = "2 days left",
                scheduleDateLabel = "Closes Dec 13",
                specs = listOf(
                    CompetitionSpec("Duration", "1:30 – 3:00 minutes"),
                    CompetitionSpec("Audio Format", "MP3 or WAV only"),
                    CompetitionSpec("Accompaniment", "A cappella, acoustic, or backing track"),
                    CompetitionSpec("Vocal Style", "Solo performance")
                ),
                judgingCriteria = listOf(
                    JudgingCriterion("Pitch & Vocal Control", 35, "Intonation accuracy, breath support, and range."),
                    JudgingCriterion("Emotional Delivery", 30, "Connection to lyrics and authentic phrasing."),
                    JudgingCriterion("Tone & Dynamics", 20, "Warmth, texture, and dynamic shading."),
                    JudgingCriterion("Artistic Interpretation", 15, "Memorable arrangement and personal signature.")
                ),
                tags = listOf("Acoustic", "Soul & R&B", "Indie Pop", "Classical Fusion"),
                vocalKeyOrGenre = "Open Genre • Live Unprocessed Vocals"
            ),

            // 3. REGISTRATION_OPEN (FREE ENTRY) — Storytelling
            Competition(
                id = "comp_story_constellation",
                title = "Midnight Ink Storytelling Cup",
                subtitle = "Evocative flash fiction & spoken tales woven around a single spark",
                category = CompetitionCategory.STORYTELLING,
                description = "Craft an unforgettable spoken story that transports listeners within the first two sentences. Record your narrated tale as a clean MP3 or WAV audio file — free community entry.",
                topic = "Signals Across the Midnight Sky",
                totalSlots = 120,
                availableSlots = 36,
                registrationDeadline = "Dec 18, 2026 • 11:59 PM",
                submissionDeadline = "Dec 20, 2026 • 11:59 PM",
                registrationDeadlineEpochMillis = nowMillis + (8L * DAY_MS),
                submissionDeadlineEpochMillis = nowMillis + (10L * DAY_MS),
                rules = listOf(
                    "Record an original spoken story between 2 and 5 minutes long.",
                    "Upload audio-only files in MP3 or WAV format (no video files accepted).",
                    "Stories must weave in the official Season 5 opening motif.",
                    "Previously unpublished original works only."
                ),
                eligibility = listOf(
                    "Open free of charge to writers and oral storytellers aged 15 and older.",
                    "Entries must be narrated in English.",
                    "Previously unpublished original stories only."
                ),
                recognitionHighlight = "Grand Quill Certificate & Anthology Spotlight",
                recognitionHighlights = listOf(
                    "1st Place: Grand Quill Digital Certificate & Lead Anthology Audio Feature",
                    "2nd Place: Silver Quill Certificate & Community Editorial Spotlight",
                    "3rd Place: Bronze Quill Certificate & Featured Listener Showcase",
                    "Honorees: Verified Storytelling Merit Certificate & Profile Badge"
                ),
                status = CompetitionStatus.REGISTRATION_OPEN,
                bannerImage = R.drawable.img_storytelling_hero_1797047407121,
                isFeatured = true,
                hostName = "Fable & Folio Society",
                deadlineLabel = "9 days left",
                scheduleDateLabel = "Closes Dec 20",
                specs = listOf(
                    CompetitionSpec("Duration", "2 – 5 minutes spoken audio"),
                    CompetitionSpec("Audio Format", "Audio Only (MP3 or WAV)"),
                    CompetitionSpec("Genre", "Speculative, Drama, Memoir, Folklore"),
                    CompetitionSpec("Delivery", "Clear narrated voice recording")
                ),
                judgingCriteria = listOf(
                    JudgingCriterion("Narrative Arc & Pacing", 35, "Compelling hook, tension build, and resonant ending."),
                    JudgingCriterion("Voice & Imagery", 30, "Distinct literary rhythm and sensory world-building."),
                    JudgingCriterion("Emotional Impact", 20, "Characters and stakes that linger after the last line."),
                    JudgingCriterion("Prompt Integration", 15, "Inventive use of the celestial lantern motif.")
                ),
                tags = listOf("Flash Fiction", "Folklore", "Spoken Word", "Sci-Fi"),
                creativePrompt = "“At midnight, the lighthouse keeper realized the beam was not warning ships away—it was answering a signal from the clouds.”"
            ),

            // 4. REGISTRATION_OPEN (FREE ENTRY) — Voiceover
            Competition(
                id = "comp_voice_echoes",
                title = "EchoCraft Voiceover Invitational",
                subtitle = "Character voice acting, documentary narration & trailer reads",
                category = CompetitionCategory.VOICEOVER,
                description = "Bring characters and cinematic narration to life using only your voice. Perform our official dramatic script or submit a 60-second original character reel showcasing emotional range and crystal-clear diction — 100% free to join.",
                topic = "The Sunken Library — Character & Narration Reel",
                totalSlots = 100,
                availableSlots = 32,
                registrationDeadline = "Dec 20, 2026 • 11:59 PM",
                submissionDeadline = "Dec 22, 2026 • 11:59 PM",
                registrationDeadlineEpochMillis = nowMillis + (10L * DAY_MS),
                submissionDeadlineEpochMillis = nowMillis + (12L * DAY_MS),
                rules = listOf(
                    "Record in a quiet space with minimal room echo and clean mic levels.",
                    "Keep total runtime between 45 and 90 seconds in MP3 or WAV format.",
                    "You may perform up to two distinct character voices in one take.",
                    "Subtle ambient music bed is optional; voice must remain clear and prominent."
                ),
                eligibility = listOf(
                    "Open free of charge to aspiring and professional voice actors aged 16+.",
                    "Home studio or clean mobile microphone setups are accepted.",
                    "One voice reel submission per participant."
                ),
                recognitionHighlight = "Voiceover Laurel Certificate & Showreel Spotlight",
                recognitionHighlights = listOf(
                    "1st Place: Grand Voiceover Certificate & Community Showreel Feature",
                    "2nd Place: Silver Booth Certificate & Curated Character Reel Spotlight",
                    "3rd Place: Bronze Booth Certificate & Detailed Voice Director Feedback",
                    "Finalists: Verified TalentVerse Voiceover Achievement Certificate"
                ),
                status = CompetitionStatus.REGISTRATION_OPEN,
                bannerImage = R.drawable.img_voiceover_hero_1797047407055,
                isFeatured = true,
                hostName = "SoundStage Foundry",
                deadlineLabel = "11 days left",
                scheduleDateLabel = "Closes Dec 22",
                specs = listOf(
                    CompetitionSpec("Runtime", "45 – 90 seconds"),
                    CompetitionSpec("Audio Quality", "44.1kHz+ MP3 or WAV"),
                    CompetitionSpec("Style", "Animation, Trailer, or Documentary"),
                    CompetitionSpec("Noise Floor", "Clean dry vocal preferred")
                ),
                judgingCriteria = listOf(
                    JudgingCriterion("Diction & Clarity", 30, "Crisp articulation, breath control, and studio presence."),
                    JudgingCriterion("Character Believability", 35, "Subtext, timing, and distinctive vocal identity."),
                    JudgingCriterion("Dynamic Pacing", 20, "Natural cadence shifts and dramatic pauses."),
                    JudgingCriterion("Audio Polish", 15, "Balanced levels free of plosives or clipping.")
                ),
                tags = listOf("Character Acting", "Narration", "Trailer Read", "Audiobook"),
                sampleScript = "“Every map ends where the storm begins. Step past the brass compass, lower your lantern, and listen closely—the sunken library only speaks to those brave enough to ask the right question.”"
            ),

            // 4b. SUBMISSION_OPEN (FREE ENTRY) — Voiceover
            Competition(
                id = "comp_voice_booth_open",
                title = "Open Mic Character Voice Challenge",
                subtitle = "Free entry character acting & narration spotlight in MP3 or WAV audio",
                category = CompetitionCategory.VOICEOVER,
                description = "Bring a vivid character monologue or atmospheric narration to life using pure vocal craft. Upload a crisp MP3 or WAV audio recording directly from your device.",
                topic = "Voices From the Clockwork Harbor",
                totalSlots = 120,
                availableSlots = 48,
                registrationDeadline = "Dec 19, 2026 • 11:59 PM",
                submissionDeadline = "Dec 21, 2026 • 11:59 PM",
                registrationDeadlineEpochMillis = nowMillis + (9L * DAY_MS),
                submissionDeadlineEpochMillis = nowMillis + (11L * DAY_MS),
                rules = listOf(
                    "Upload an audio-only recording in MP3 or WAV format (no video files).",
                    "Keep runtime between 45 and 120 seconds with clear vocal levels.",
                    "Perform an original monologue or the official Clockwork Harbor script.",
                    "One voiceover audio entry per registered participant."
                ),
                eligibility = listOf(
                    "Open free of charge to aspiring and seasoned voice actors aged 15+ worldwide.",
                    "Home studio or clean mobile recordings welcome.",
                    "Entries must be original human voice performances."
                ),
                recognitionHighlight = "Character Voice Certificate & Community Feature",
                recognitionHighlights = listOf(
                    "1st Place: Character Voice Distinction Certificate & Winners Gallery Feature",
                    "2nd Place: Silver Narration Certificate & Audio Portfolio Highlight",
                    "3rd Place: Bronze Narration Certificate & Jury Craft Notes",
                    "Finalists: Verified Open Mic Voiceover Achievement Badge"
                ),
                status = CompetitionStatus.SUBMISSION_OPEN,
                bannerImage = R.drawable.img_voiceover_hero_1797047407055,
                isFeatured = false,
                hostName = "SoundStage Foundry",
                deadlineLabel = "10 days left",
                scheduleDateLabel = "Closes Dec 21",
                specs = listOf(
                    CompetitionSpec("Runtime", "45 – 120 seconds"),
                    CompetitionSpec("Audio Format", "Audio Only (MP3 or WAV)"),
                    CompetitionSpec("Style", "Character Acting or Narration"),
                    CompetitionSpec("Noise Floor", "Clean dry vocal preferred")
                ),
                judgingCriteria = listOf(
                    JudgingCriterion("Character Presence", 35, "Distinct vocal identity, timing, and emotional subtext."),
                    JudgingCriterion("Diction & Clarity", 30, "Crisp articulation and natural breath pacing."),
                    JudgingCriterion("Dynamic Control", 20, "Expressive shifts in energy and rhythm."),
                    JudgingCriterion("Audio Cleanliness", 15, "Balanced recording free of clipping.")
                ),
                tags = listOf("Voiceover", "Character Acting", "Free Entry", "Audio Only"),
                sampleScript = "“Listen closely to the harbor bells at dusk—every gear beneath the pier turns for a traveler who never returned.”"
            ),

            // 5. SLOTS_FULL (FREE ENTRY) — Drawing & Painting
            Competition(
                id = "comp_draw_monochrome",
                title = "Monochrome Masters Ink Challenge",
                subtitle = "High-contrast ink & charcoal visual storytelling in pure black and white",
                category = CompetitionCategory.DRAWING,
                description = "Explore dramatic shadow play, architectural lines, and quiet urban solitude using strictly monochrome ink, graphite, or charcoal mediums.",
                topic = "Architecture of Silence",
                totalSlots = 80,
                availableSlots = 0,
                registrationDeadline = "Dec 15, 2026 • 11:59 PM",
                submissionDeadline = "Dec 17, 2026 • 11:59 PM",
                registrationDeadlineEpochMillis = nowMillis + (5L * DAY_MS),
                submissionDeadlineEpochMillis = nowMillis + (7L * DAY_MS),
                rules = listOf(
                    "Only ink, graphite, charcoal, or digital monochrome brush strokes allowed.",
                    "Submit a clean scan with no watermarks or border frames."
                ),
                eligibility = listOf(
                    "Open free of charge to illustrators and sketch artists aged 14+.",
                    "Monochrome palettes only (black, white, and neutral grayscale)."
                ),
                recognitionHighlight = "Ink Monograph Certificate & Gallery Feature",
                recognitionHighlights = listOf(
                    "1st Place: Ink Master Certificate & Digital Monograph Cover Spotlight",
                    "2nd Place: Silver Ink Certificate & Curated Monochrome Exhibition",
                    "3rd Place: Bronze Ink Certificate & Community Portfolio Feature",
                    "Finalists: Curated Jury Commendation Certificate"
                ),
                status = CompetitionStatus.SLOTS_FULL,
                bannerImage = R.drawable.img_drawing_hero_1797047404676,
                isFeatured = false,
                hostName = "Noir Ink Collective",
                deadlineLabel = "All slots filled",
                scheduleDateLabel = "Closes Dec 17",
                specs = listOf(
                    CompetitionSpec("Palette", "Strictly Monochrome"),
                    CompetitionSpec("Resolution", "2400px minimum"),
                    CompetitionSpec("Capacity", "80 curated artist slots")
                ),
                judgingCriteria = listOf(
                    JudgingCriterion("Value Contrast", 40, "Mastery of pure blacks, crisp whites, and hatching."),
                    JudgingCriterion("Atmospheric Mood", 35, "Evocative interpretation of silence and form."),
                    JudgingCriterion("Line Discipline", 25, "Confident contour and texture craft.")
                ),
                tags = listOf("Monochrome", "Ink", "Charcoal"),
                mediumOptions = listOf("India Ink", "Fineliner", "Charcoal", "Graphite")
            ),

            // 6. REGISTRATION_CLOSED (FREE ENTRY) — Singing
            Competition(
                id = "comp_sing_closed",
                title = "Autumn Ballad Vocal Gala",
                subtitle = "Heartfelt acoustic & piano ballads with closed registration",
                category = CompetitionCategory.SINGING,
                description = "Registration has closed for this season's Autumn Ballad Vocal Gala. Registered vocalists may finalize their recordings prior to the submission cutoff.",
                topic = "Letters Never Sent — Lyric Ballads",
                totalSlots = 100,
                availableSlots = 4,
                registrationDeadline = "Dec 10, 2026 (Closed)",
                submissionDeadline = "Dec 14, 2026 • 11:59 PM",
                registrationDeadlineEpochMillis = nowMillis - (2L * DAY_MS),
                submissionDeadlineEpochMillis = nowMillis + (2L * DAY_MS),
                rules = listOf(
                    "No new registrations accepted after the Dec 10 cutoff.",
                    "Registered participants must keep tracks under 3 minutes."
                ),
                eligibility = listOf(
                    "Restricted to vocalists who completed free registration before Dec 10.",
                    "Solo ballad performances with piano, guitar, or a cappella."
                ),
                recognitionHighlight = "Gala Headliner Certificate & Vocal Showcase",
                recognitionHighlights = listOf(
                    "1st Place: Gala Laureate Certificate & Featured Audio Showcase",
                    "2nd Place: Silver Ballad Certificate & Jury Vocal Feedback",
                    "3rd Place: Bronze Ballad Certificate & Acoustic Spotlight",
                    "Finalists: Gala Finalist Achievement Certificate"
                ),
                status = CompetitionStatus.REGISTRATION_CLOSED,
                bannerImage = R.drawable.img_singing_hero_1797047406177,
                isFeatured = false,
                hostName = "Lyric Stage House",
                deadlineLabel = "Reg. closed",
                scheduleDateLabel = "Reg. Closed Dec 10",
                specs = listOf(
                    CompetitionSpec("Duration", "2:00 – 3:00 minutes"),
                    CompetitionSpec("Stage", "Awaiting Final Uploads"),
                    CompetitionSpec("Accompaniment", "Piano, Acoustic Guitar, or A Cappella")
                ),
                judgingCriteria = listOf(
                    JudgingCriterion("Lyric Storytelling", 40, "Emotional truth and intimate phrasing."),
                    JudgingCriterion("Vocal Control", 35, "Sustained notes, resonance, and pitch precision."),
                    JudgingCriterion("Musicality", 25, "Tempo freedom and tasteful dynamics.")
                ),
                tags = listOf("Ballad", "Piano Vocal", "Acoustic"),
                vocalKeyOrGenre = "Ballad • Piano & Acoustic"
            ),

            // 7. SUBMISSION_CLOSED (FREE ENTRY) — Voiceover
            Competition(
                id = "comp_voice_sub_closed",
                title = "Broadcast Documentary Voice Cup",
                subtitle = "Warm, authoritative narrative reads for nature & history features",
                category = CompetitionCategory.VOICEOVER,
                description = "All documentary voiceover reels have been locked after the submission deadline. The production team is verifying audio formats ahead of jury scoring.",
                topic = "Voices of Ancient Trade Routes",
                totalSlots = 90,
                availableSlots = 0,
                registrationDeadline = "Dec 5, 2026 (Ended)",
                submissionDeadline = "Dec 9, 2026 (Closed)",
                registrationDeadlineEpochMillis = nowMillis - (6L * DAY_MS),
                submissionDeadlineEpochMillis = nowMillis - (2L * DAY_MS),
                rules = listOf(
                    "Submission portal is locked after Dec 9.",
                    "Verified reels move directly to blind audio evaluation."
                ),
                eligibility = listOf(
                    "Open to documentary narrators aged 18+ who submitted before Dec 9.",
                    "Clean dry narration without sound effects."
                ),
                recognitionHighlight = "Broadcast Merit Certificate & Narration Feature",
                recognitionHighlights = listOf(
                    "1st Place: Documentary Laureate Certificate & Featured Reel Spotlight",
                    "2nd Place: Silver Narrator Certificate & Community Showcase",
                    "3rd Place: Bronze Narrator Certificate & Jury Diction Notes",
                    "Finalists: Broadcast Merit Digital Certificate"
                ),
                status = CompetitionStatus.SUBMISSION_CLOSED,
                bannerImage = R.drawable.img_voiceover_hero_1797047407055,
                isFeatured = false,
                hostName = "Chronicle Audio Guild",
                deadlineLabel = "Uploads locked",
                scheduleDateLabel = "Submitted Dec 9",
                specs = listOf(
                    CompetitionSpec("Runtime", "60 – 90 seconds"),
                    CompetitionSpec("Status", "Audio QC In Progress"),
                    CompetitionSpec("Style", "Documentary Narration")
                ),
                judgingCriteria = listOf(
                    JudgingCriterion("Warmth & Authority", 40, "Inviting credibility suited for broadcast features."),
                    JudgingCriterion("Pacing & Breath", 35, "Effortless rhythm across complex phrasing."),
                    JudgingCriterion("Broadcast Polish", 25, "Zero distortion and balanced vocal presence.")
                ),
                tags = listOf("Documentary", "Narration", "Broadcast"),
                sampleScript = "“Across three thousand miles of desert wind and coastal fog, caravans carried more than silk—they carried songs, star charts, and stories.”"
            ),

            // 8. UNDER_EVALUATION (FREE ENTRY) — Drawing & Painting
            Competition(
                id = "comp_draw_evaluating",
                title = "Nocturne Watercolor Invitational",
                subtitle = "Atmospheric night landscapes currently scored by our fine-art jury",
                category = CompetitionCategory.DRAWING,
                description = "Our international panel of four watercolor curators is evaluating all 110 submitted nocturne paintings across luminous washes, pigment control, and nocturnal mood.",
                topic = "Rain-Slick Streets After Midnight",
                totalSlots = 110,
                availableSlots = 0,
                registrationDeadline = "Dec 1, 2026 (Ended)",
                submissionDeadline = "Dec 6, 2026 (Ended)",
                registrationDeadlineEpochMillis = nowMillis - (10L * DAY_MS),
                submissionDeadlineEpochMillis = nowMillis - (5L * DAY_MS),
                rules = listOf(
                    "Entries are locked while jury evaluation is underway.",
                    "Results will be announced in the Winners Gallery on Dec 18."
                ),
                eligibility = listOf(
                    "Submitted traditional watercolor and gouache artists aged 15+.",
                    "Blind judging by four independent fine-art curators."
                ),
                recognitionHighlight = "Nocturne Laureate Certificate & Exhibition",
                recognitionHighlights = listOf(
                    "1st Place: Fine Art Laureate Certificate & Featured Gallery Exhibition",
                    "2nd Place: Silver Wash Certificate & Curated Community Feature",
                    "3rd Place: Bronze Wash Certificate & Curator Feedback Notes",
                    "Finalists: Jury Shortlist Achievement Certificate"
                ),
                status = CompetitionStatus.UNDER_EVALUATION,
                bannerImage = R.drawable.img_drawing_hero_1797047404676,
                isFeatured = false,
                hostName = "Pigment & Wash Society",
                deadlineLabel = "Jury scoring",
                scheduleDateLabel = "Results Dec 18",
                specs = listOf(
                    CompetitionSpec("Submitted Works", "110 paintings"),
                    CompetitionSpec("Stage", "Final Jury Scoring"),
                    CompetitionSpec("Announcement", "Dec 18, 2026")
                ),
                judgingCriteria = listOf(
                    JudgingCriterion("Luminous Washes", 40, "Transparency, wet-on-wet bloom, and pigment glow."),
                    JudgingCriterion("Nocturnal Mood", 35, "Evocative nighttime light and shadow storytelling."),
                    JudgingCriterion("Composition", 25, "Strong silhouette read and atmospheric perspective.")
                ),
                tags = listOf("Watercolor", "Nocturne", "Landscape"),
                mediumOptions = listOf("Watercolor", "Gouache", "Ink & Wash")
            ),

            // 9. RESULTS_ANNOUNCED (FREE ENTRY) — Singing
            Competition(
                id = "comp_sing_results",
                title = "Acoustic Spotlight Sessions",
                subtitle = "Season 4 vocal winners have been announced — explore the laureates",
                category = CompetitionCategory.SINGING,
                description = "The jury has crowned the top four vocalists of Season 4's Acoustic Spotlight Sessions. Tap View Results to celebrate the winning performances in the Winners Gallery.",
                topic = "One Voice, One Instrument",
                totalSlots = 140,
                availableSlots = 0,
                registrationDeadline = "Nov 20, 2026 (Ended)",
                submissionDeadline = "Nov 26, 2026 (Ended)",
                registrationDeadlineEpochMillis = nowMillis - (20L * DAY_MS),
                submissionDeadlineEpochMillis = nowMillis - (14L * DAY_MS),
                rules = listOf(
                    "Official rankings have been published in the Winners Gallery.",
                    "Verified digital certificates have been awarded to all top finalists."
                ),
                eligibility = listOf(
                    "Season 4 acoustic soloists worldwide.",
                    "Results verified by the Resonance Live jury."
                ),
                recognitionHighlight = "Season 4 Laureate Certificates • Winners Live",
                recognitionHighlights = listOf(
                    "1st Place: Grand Winner Certificate & Spotlight (Daniel Okafor)",
                    "2nd Place: Silver Laureate Certificate & Acoustic Showcase",
                    "3rd Place: Third Place Distinction Certificate (Nadia Al-Mansoor)",
                    "Finalists: Rising Vocalist Achievement Certificates"
                ),
                status = CompetitionStatus.RESULTS_ANNOUNCED,
                bannerImage = R.drawable.img_singing_hero_1797047406177,
                isFeatured = false,
                hostName = "Resonance Live Collective",
                deadlineLabel = "Winners live",
                scheduleDateLabel = "Results Announced",
                specs = listOf(
                    CompetitionSpec("Entries Judged", "140 vocal takes"),
                    CompetitionSpec("Outcome", "Top 4 Announced"),
                    CompetitionSpec("Showcase", "Winners Gallery")
                ),
                judgingCriteria = listOf(
                    JudgingCriterion("Vocal Purity", 40, "Pitch accuracy and effortless breath control."),
                    JudgingCriterion("Soul & Expression", 35, "Intimate connection with the listener."),
                    JudgingCriterion("Arrangement", 25, "Tasteful acoustic accompaniment.")
                ),
                tags = listOf("Season 4", "Acoustic", "Winners Live"),
                vocalKeyOrGenre = "Unplugged Acoustic Solo"
            ),

            // 10. COMPLETED (FREE ENTRY) — Storytelling
            Competition(
                id = "comp_story_completed",
                title = "Starlight Flash Fiction Cup",
                subtitle = "Completed Season 4 literary showcase celebrating magical realism",
                category = CompetitionCategory.STORYTELLING,
                description = "Season 4's flagship storytelling cup brought together 120 luminous flash-fiction entries from around the globe. All digital certificates have been issued and winning works archived for reference.",
                topic = "The Cartographer of Forgotten Doors",
                totalSlots = 120,
                availableSlots = 0,
                registrationDeadline = "Nov 18, 2026 (Ended)",
                submissionDeadline = "Nov 25, 2026 (Ended)",
                registrationDeadlineEpochMillis = nowMillis - (23L * DAY_MS),
                submissionDeadlineEpochMillis = nowMillis - (16L * DAY_MS),
                rules = listOf(
                    "Submissions are closed and archived.",
                    "Winning stories are preserved in the Season 4 Anthology."
                ),
                eligibility = listOf(
                    "Season 4 competition has concluded; archived for reference.",
                    "Explore open Season 5 Storytelling competitions to participate free."
                ),
                recognitionHighlight = "Season 4 Archive • Certified Laureates",
                recognitionHighlights = listOf(
                    "1st Place: Grand Quill Certificate & Anthology Lead (Clara Lindholm)",
                    "2nd Place: Silver Quill Certificate & Anthology Spotlight",
                    "3rd Place: Bronze Quill Certificate & Community Feature",
                    "Finalists: Reader's Choice Honor Certificates"
                ),
                status = CompetitionStatus.COMPLETED,
                bannerImage = R.drawable.img_storytelling_hero_1797047407121,
                isFeatured = false,
                hostName = "Fable & Folio Society",
                deadlineLabel = "Completed",
                scheduleDateLabel = "Concluded Nov 28",
                specs = listOf(
                    CompetitionSpec("Final Entries", "120 stories judged"),
                    CompetitionSpec("Word Limit", "1,000 words"),
                    CompetitionSpec("Outcome", "Completed & Archived")
                ),
                judgingCriteria = listOf(
                    JudgingCriterion("Narrative Craft", 40, "Memorable imagery and tight pacing."),
                    JudgingCriterion("Originality", 35, "Distinctive magical realism voice."),
                    JudgingCriterion("Resonance", 25, "Lasting emotional echo.")
                ),
                tags = listOf("Season 4", "Flash Fiction", "Archived"),
                creativePrompt = "“Every city hides a door that only opens during the five minutes before sunrise.”"
            ),

            // 11. UPCOMING (FREE ENTRY) — Drawing & Painting
            Competition(
                id = "comp_draw_botanical",
                title = "Botanical Ink & Line Biennale",
                subtitle = "Minimalist botanical studies in fineliner, graphite & wash",
                category = CompetitionCategory.DRAWING,
                description = "Celebrate intricate flora, wild herbs, and architectural leaves using monochrome ink or subtle watercolor wash — free to join when registration opens.",
                topic = "Wild Flora in Delicate Ink",
                totalSlots = 150,
                availableSlots = 150,
                registrationDeadline = "Dec 26, 2026 • 11:59 PM",
                submissionDeadline = "Dec 29, 2026 • 11:59 PM",
                registrationDeadlineEpochMillis = nowMillis + (15L * DAY_MS),
                submissionDeadlineEpochMillis = nowMillis + (18L * DAY_MS),
                rules = listOf(
                    "Use ink, graphite, charcoal, or light botanical watercolor wash.",
                    "High-contrast scan or top-down natural daylight photograph required."
                ),
                eligibility = listOf(
                    "Open free of charge to artists aged 13+ worldwide.",
                    "Traditional sketchbook or digital ink pieces welcome."
                ),
                recognitionHighlight = "Botanical Laurel Certificate & Zine Feature",
                recognitionHighlights = listOf(
                    "1st Place: Botanical Master Certificate & Digital Zine Cover Spotlight",
                    "2nd Place: Silver Ink Certificate & Curated Portfolio Exhibition",
                    "3rd Place: Bronze Ink Certificate & Community Feature",
                    "Finalists: Botanical Merit Digital Certificates"
                ),
                status = CompetitionStatus.UPCOMING,
                bannerImage = R.drawable.img_drawing_hero_1797047404676,
                isFeatured = false,
                hostName = "Paper & Pigment Collective",
                deadlineLabel = "Opens in 4 days",
                scheduleDateLabel = "Opens Dec 15",
                specs = listOf(
                    CompetitionSpec("Medium", "Ink, Graphite, Wash"),
                    CompetitionSpec("Opens", "Dec 15, 2026"),
                    CompetitionSpec("Submission Window", "14 days")
                ),
                judgingCriteria = listOf(
                    JudgingCriterion("Line Precision", 40, "Delicate hatching, contour rhythm, and detail."),
                    JudgingCriterion("Botanical Observation", 35, "Natural form, proportion, and organic vitality."),
                    JudgingCriterion("Negative Space", 25, "Elegant page balance and minimalist restraint.")
                ),
                tags = listOf("Ink", "Sketchbook", "Botanical"),
                mediumOptions = listOf("Fineliner Ink", "Graphite", "Watercolor Wash")
            ),

            // 12. UPCOMING (FREE ENTRY) — Storytelling
            Competition(
                id = "comp_story_lantern",
                title = "One-Minute Oral Folklore Fest",
                subtitle = "Crisp micro-stories steeped in myth, heritage & wonder",
                category = CompetitionCategory.STORYTELLING,
                description = "Distill a timeless folk tale or modern urban legend into a vivid 60-second spoken audio performance in MP3 or WAV format — completely free to join.",
                topic = "Whispers Beneath the Banyan Tree",
                totalSlots = 120,
                availableSlots = 120,
                registrationDeadline = "Jan 2, 2027 • 11:59 PM",
                submissionDeadline = "Jan 5, 2027 • 11:59 PM",
                registrationDeadlineEpochMillis = nowMillis + (22L * DAY_MS),
                submissionDeadlineEpochMillis = nowMillis + (25L * DAY_MS),
                rules = listOf(
                    "Maximum 60 seconds of spoken audio in MP3 or WAV format (no video files).",
                    "Must open with a vivid setting in the very first sentence."
                ),
                eligibility = listOf(
                    "Open free of charge to storytellers of all experience levels aged 14+.",
                    "Original retellings or newly invented myths welcome."
                ),
                recognitionHighlight = "Folklore Laurel Certificate & Audio Collection",
                recognitionHighlights = listOf(
                    "1st Place: Grand Storyteller Certificate & Featured Oral Collection Lead",
                    "2nd Place: Silver Heritage Certificate & Community Spotlight",
                    "3rd Place: Bronze Heritage Certificate & Listener Highlight",
                    "Finalists: Heritage Honor Digital Certificates"
                ),
                status = CompetitionStatus.UPCOMING,
                bannerImage = R.drawable.img_storytelling_hero_1797047407121,
                isFeatured = false,
                hostName = "Oral Tradition Studio",
                deadlineLabel = "Opens in 10 days",
                scheduleDateLabel = "Opens Dec 21",
                specs = listOf(
                    CompetitionSpec("Length", "Up to 60 seconds spoken audio"),
                    CompetitionSpec("Opens", "Dec 21, 2026"),
                    CompetitionSpec("Audio Format", "Audio Only (MP3 or WAV)")
                ),
                judgingCriteria = listOf(
                    JudgingCriterion("Economy of Words", 40, "Maximum magic in minimal space."),
                    JudgingCriterion("Cultural Texture", 35, "Authentic voice, rhythm, and atmosphere."),
                    JudgingCriterion("Twist or Resonance", 25, "A memorable closing beat.")
                ),
                tags = listOf("Micro-Fiction", "Folklore", "Oral Tradition"),
                creativePrompt = "“My grandmother swore the banyan tree at the crossroads remembered every promise whispered beneath its roots.”"
            ),

            // 13. UPCOMING (FREE ENTRY) — Voiceover
            Competition(
                id = "comp_voice_cinema",
                title = "Cinema Trailer Voice Showdown",
                subtitle = "High-impact dramatic narration for indie sci-fi & fantasy teasers",
                category = CompetitionCategory.VOICEOVER,
                description = "Deliver gripping gravitas, whispered suspense, and soaring crescendos in a 45-second theatrical trailer read — 100% free community competition.",
                topic = "Across the Silent Horizon",
                totalSlots = 80,
                availableSlots = 80,
                registrationDeadline = "Jan 4, 2027 • 11:59 PM",
                submissionDeadline = "Jan 8, 2027 • 11:59 PM",
                registrationDeadlineEpochMillis = nowMillis + (24L * DAY_MS),
                submissionDeadlineEpochMillis = nowMillis + (28L * DAY_MS),
                rules = listOf(
                    "Use the official 60-word trailer script provided at launch.",
                    "Clean dry vocal recording in MP3 or WAV format required; no heavy distortion."
                ),
                eligibility = listOf(
                    "Open free of charge to voiceover talent aged 18+ worldwide.",
                    "Clean studio-grade WAV or MP3 audio submission required."
                ),
                recognitionHighlight = "Trailer Voice Certificate & Showcase Credit",
                recognitionHighlights = listOf(
                    "1st Place: Grand Trailer Voice Certificate & Featured Community Reel",
                    "2nd Place: Silver Booth Certificate & Director Feedback Notes",
                    "3rd Place: Bronze Booth Certificate & Audio Portfolio Feature",
                    "Finalists: Finalist Showcase Digital Certificates"
                ),
                status = CompetitionStatus.UPCOMING,
                bannerImage = R.drawable.img_voiceover_hero_1797047407055,
                isFeatured = false,
                hostName = "Crescendo Audio Lab",
                deadlineLabel = "Opens in 12 days",
                scheduleDateLabel = "Opens Dec 23",
                specs = listOf(
                    CompetitionSpec("Length", "30 – 45 seconds"),
                    CompetitionSpec("Opens", "Dec 23, 2026"),
                    CompetitionSpec("Genre", "Sci-Fi & Epic Fantasy")
                ),
                judgingCriteria = listOf(
                    JudgingCriterion("Gravitas & Presence", 40, "Commanding authority and cinematic weight."),
                    JudgingCriterion("Timing & Beats", 35, "Precision pauses that heighten tension."),
                    JudgingCriterion("Clarity", 25, "Clean studio-ready enunciation.")
                ),
                tags = listOf("Trailer", "Dramatic", "Sci-Fi"),
                sampleScript = "“When the stars went silent, one signal refused to fade. This winter, cross the horizon where memory becomes power.”"
            )
        )

        fun seedWinners(): List<WinnerEntry> = listOf(
            WinnerEntry(
                id = "win_1",
                competitionTitle = "Golden Hour Canvas Showcase",
                category = CompetitionCategory.DRAWING,
                rank = 1,
                winnerName = "Meera Kulkarni",
                winnerHandle = "@meera.atelier",
                city = "Pune, IN",
                entryTitle = "Monsoon Lanterns on Slate",
                entrySummary = "Impasto acrylic and gold leaf study capturing rain-slick cobblestones glowing beneath dusk streetlamps.",
                judgeCitation = "“Masterful command of warm-cool temperature tension—every palette knife stroke radiates tactile light.”",
                imageRes = R.drawable.img_drawing_hero_1797047404676,
                applauseCount = 428,
                seasonLabel = "Season 4 Grand Winner",
                membershipTier = MembershipTier.FREE,
                juryScore = 98.4
            ),
            WinnerEntry(
                id = "win_2",
                competitionTitle = "Acoustic Spotlight Sessions",
                category = CompetitionCategory.SINGING,
                rank = 1,
                winnerName = "Daniel Okafor",
                winnerHandle = "@danielsings",
                city = "London, UK",
                entryTitle = "Amber Echoes (Unplugged)",
                entrySummary = "An intimate, breath-controlled falsetto ballad accompanied only by fingerpicked nylon guitar.",
                judgeCitation = "“Effortless dynamic phrasing that hushed the entire jury panel from the very first bar.”",
                imageRes = R.drawable.img_singing_hero_1797047406177,
                applauseCount = 391,
                seasonLabel = "Season 4 Grand Winner",
                membershipTier = MembershipTier.PREMIUM,
                juryScore = 97.2
            ),
            WinnerEntry(
                id = "win_3",
                competitionTitle = "Starlight Flash Fiction Cup",
                category = CompetitionCategory.STORYTELLING,
                rank = 1,
                winnerName = "Clara Lindholm",
                winnerHandle = "@clarawrites",
                city = "Stockholm, SE",
                entryTitle = "The Cartographer of Forgotten Doors",
                entrySummary = "A luminous 850-word fable about a clockmaker who charts secret doorways appearing only at dawn.",
                judgeCitation = "“Exquisite lyrical cadence and a closing paragraph that rewards rereading three times over.”",
                imageRes = R.drawable.img_storytelling_hero_1797047407121,
                applauseCount = 347,
                seasonLabel = "Season 4 Grand Winner",
                membershipTier = MembershipTier.FREE,
                juryScore = 95.8
            ),
            WinnerEntry(
                id = "win_4",
                competitionTitle = "VoiceCraft Character Showcase",
                category = CompetitionCategory.VOICEOVER,
                rank = 1,
                winnerName = "Kenji Takahashi",
                winnerHandle = "@kenjivoice",
                city = "Tokyo, JP",
                entryTitle = "The Clockwork Archivist",
                entrySummary = "Seamless dual-voice performance shifting between an elderly automaton keeper and a curious traveler.",
                judgeCitation = "“Razor-sharp diction and uncanny vocal agility—two fully realized characters in sixty seconds.”",
                imageRes = R.drawable.img_voiceover_hero_1797047407055,
                applauseCount = 312,
                seasonLabel = "Season 4 Grand Winner",
                membershipTier = MembershipTier.PREMIUM,
                juryScore = 94.9
            ),
            WinnerEntry(
                id = "win_5",
                competitionTitle = "Golden Hour Canvas Showcase",
                category = CompetitionCategory.DRAWING,
                rank = 2,
                winnerName = "Sofia Morales",
                winnerHandle = "@sofia.pigment",
                city = "Madrid, ES",
                entryTitle = "Cobalt Nocturne Study",
                entrySummary = "Layered gouache and mineral watercolor depicting rooftops dissolving into indigo twilight.",
                judgeCitation = "“Bold negative space and poetic restraint in an unforgettable cobalt-and-ochre palette.”",
                imageRes = R.drawable.img_drawing_hero_1797047404676,
                applauseCount = 264,
                seasonLabel = "Season 4 Runner-Up",
                membershipTier = MembershipTier.FREE,
                juryScore = 93.6
            ),
            WinnerEntry(
                id = "win_6",
                competitionTitle = "Acoustic Spotlight Sessions",
                category = CompetitionCategory.SINGING,
                rank = 3,
                winnerName = "Nadia Al-Mansoor",
                winnerHandle = "@nadiavocals",
                city = "Dubai, AE",
                entryTitle = "Desert Rain Lullaby",
                entrySummary = "Haunting a cappella performance blending contemporary jazz harmonies with traditional melisma.",
                judgeCitation = "“Crystalline pitch purity and deeply expressive storytelling through vocal ornamentation.”",
                imageRes = R.drawable.img_singing_hero_1797047406177,
                applauseCount = 219,
                seasonLabel = "Season 4 Third Place",
                membershipTier = MembershipTier.PREMIUM,
                juryScore = 92.4
            )
        )

        /**
         * Community leaderboard ranked strictly by genuine competition performance.
         * Intentionally demonstrates Free members holding #1 and #3 ahead of Premium members
         * at #2, #4, #6, and #8 so Premium visibility is purely visual and never alters rankings.
         */
        fun seedLeaderboard(): List<LeaderboardEntry> = LeaderboardRanker.rankByPerformance(
            listOf(
                LeaderboardEntry(
                    id = "lb_meera",
                    creatorName = "Meera Kulkarni",
                    username = "@meera.atelier",
                    city = "Pune, IN",
                    category = CompetitionCategory.DRAWING,
                    membershipTier = MembershipTier.FREE,
                    competitionScore = 98.4,
                    competitionsEntered = 9,
                    winsCount = 4,
                    certificatesCount = 7,
                    signatureWorkTitle = "Monsoon Lanterns on Slate"
                ),
                LeaderboardEntry(
                    id = "lb_daniel",
                    creatorName = "Daniel Okafor",
                    username = "@danielsings",
                    city = "London, UK",
                    category = CompetitionCategory.SINGING,
                    membershipTier = MembershipTier.PREMIUM,
                    competitionScore = 97.2,
                    competitionsEntered = 8,
                    winsCount = 3,
                    certificatesCount = 6,
                    signatureWorkTitle = "Amber Echoes (Unplugged)"
                ),
                LeaderboardEntry(
                    id = "lb_clara",
                    creatorName = "Clara Lindholm",
                    username = "@clarawrites",
                    city = "Stockholm, SE",
                    category = CompetitionCategory.STORYTELLING,
                    membershipTier = MembershipTier.FREE,
                    competitionScore = 95.8,
                    competitionsEntered = 7,
                    winsCount = 3,
                    certificatesCount = 5,
                    signatureWorkTitle = "The Cartographer of Forgotten Doors"
                ),
                LeaderboardEntry(
                    id = "lb_kenji",
                    creatorName = "Kenji Takahashi",
                    username = "@kenjivoice",
                    city = "Tokyo, JP",
                    category = CompetitionCategory.VOICEOVER,
                    membershipTier = MembershipTier.PREMIUM,
                    competitionScore = 94.9,
                    competitionsEntered = 6,
                    winsCount = 2,
                    certificatesCount = 5,
                    signatureWorkTitle = "The Clockwork Archivist"
                ),
                LeaderboardEntry(
                    id = "lb_sofia",
                    creatorName = "Sofia Morales",
                    username = "@sofia.pigment",
                    city = "Madrid, ES",
                    category = CompetitionCategory.DRAWING,
                    membershipTier = MembershipTier.FREE,
                    competitionScore = 93.6,
                    competitionsEntered = 6,
                    winsCount = 2,
                    certificatesCount = 4,
                    signatureWorkTitle = "Cobalt Nocturne Study"
                ),
                LeaderboardEntry(
                    id = "lb_nadia",
                    creatorName = "Nadia Al-Mansoor",
                    username = "@nadiavocals",
                    city = "Dubai, AE",
                    category = CompetitionCategory.SINGING,
                    membershipTier = MembershipTier.PREMIUM,
                    competitionScore = 92.4,
                    competitionsEntered = 5,
                    winsCount = 1,
                    certificatesCount = 4,
                    signatureWorkTitle = "Desert Rain Lullaby"
                ),
                LeaderboardEntry(
                    id = "lb_rohan",
                    creatorName = "Rohan Deshmukh",
                    username = "@rohan.narrates",
                    city = "Mumbai, IN",
                    category = CompetitionCategory.STORYTELLING,
                    membershipTier = MembershipTier.FREE,
                    competitionScore = 91.1,
                    competitionsEntered = 5,
                    winsCount = 1,
                    certificatesCount = 3,
                    signatureWorkTitle = "Echoes of the Last Ferry"
                ),
                LeaderboardEntry(
                    id = "lb_elena",
                    creatorName = "Elena Vance",
                    username = "@elena.booth",
                    city = "Toronto, CA",
                    category = CompetitionCategory.VOICEOVER,
                    membershipTier = MembershipTier.PREMIUM,
                    competitionScore = 89.7,
                    competitionsEntered = 4,
                    winsCount = 1,
                    certificatesCount = 3,
                    signatureWorkTitle = "Starbound Telemetry"
                )
            )
        )

        fun seedSubmissions(nowMillis: Long = System.currentTimeMillis()): List<UserSubmission> = listOf(
            UserSubmission(
                id = "TV-SUB-2026-1042",
                submissionId = "TV-SUB-2026-1042",
                competitionId = "comp_story_season4_archive",
                competitionTitle = "Midnight Ink Season 4 Cup",
                competitionTopic = "Signals Across the Midnight Sky",
                category = CompetitionCategory.STORYTELLING,
                entryTitle = "Lanterns Above the Salt Marsh",
                creatorNotes = "Drafted during a coastal storm; inspired by maritime folklore.",
                storyText = "At midnight, the lighthouse keeper realized the beam was not warning ships away—it was answering a slow golden pulse drifting across the clouds.",
                attachmentName = "lanterns_salt_marsh.mp3",
                attachmentUri = null,
                localFilePath = null,
                mimeType = "audio/mpeg",
                fileSizeBytes = 2_480_000L,
                durationMillis = 148_000L,
                submittedAtLabel = "Dec 10, 2026 • 8:15 PM",
                submittedAtEpochMillis = nowMillis - (2L * DAY_MS),
                status = SubmissionStatus.SHORTLIST_REVIEW,
                statusLabel = SubmissionStatus.SHORTLIST_REVIEW.label
            )
        )

        fun seedNotifications(nowMillis: Long = System.currentTimeMillis()): List<AppNotification> {
            val fmt = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US)
            fun labelAt(offsetMs: Long): String = fmt.format(Date(nowMillis - offsetMs))
            val hourMs = 60L * 60L * 1000L
            return listOf(
                AppNotification(
                    id = "notif_1",
                    type = NotificationType.DEADLINE,
                    title = "Final 48 Hours: Velvet Mic Vocal Championship",
                    message = "Only 9 free slots remain before Dec 13. Polish your acoustic take and submit before the deadline.",
                    timestampLabel = labelAt(20L * 60L * 1000L),
                    dateTimeLabel = labelAt(20L * 60L * 1000L),
                    createdAtEpochMillis = nowMillis - (20L * 60L * 1000L),
                    isUnread = true,
                    targetCompetitionId = "comp_sing_velvet",
                    targetCategory = CompetitionCategory.SINGING
                ),
                AppNotification(
                    id = "notif_2",
                    type = NotificationType.WINNER,
                    title = "Season 4 Winners Gallery is Live!",
                    message = "Explore the winning paintings, vocals, stories, and voiceover reels selected by our international jury.",
                    timestampLabel = labelAt(2L * hourMs),
                    dateTimeLabel = labelAt(2L * hourMs),
                    createdAtEpochMillis = nowMillis - (2L * hourMs),
                    isUnread = true,
                    opensWinnersGallery = true
                ),
                AppNotification(
                    id = "notif_cert_1",
                    type = NotificationType.CERTIFICATE,
                    title = "Certificate Ready: Season 4 Finalist",
                    message = "Your verified digital certificate (TV-CERT-S4-DRW812) for Golden Hour Canvas Showcase is available in your Profile.",
                    timestampLabel = labelAt(10L * hourMs),
                    dateTimeLabel = labelAt(10L * hourMs),
                    createdAtEpochMillis = nowMillis - (10L * hourMs),
                    isUnread = true,
                    targetCategory = CompetitionCategory.DRAWING,
                    opensProfileTab = 3
                ),
                AppNotification(
                    id = "notif_3",
                    type = NotificationType.SUBMISSION,
                    title = "Submission Confirmed: Lanterns Above the Salt Marsh",
                    message = "Your Storytelling audio entry passed initial format checks and is currently in Shortlist Review.",
                    timestampLabel = labelAt(2L * DAY_MS),
                    dateTimeLabel = labelAt(2L * DAY_MS),
                    createdAtEpochMillis = nowMillis - (2L * DAY_MS),
                    isUnread = false,
                    targetCompetitionId = "comp_story_constellation",
                    targetCategory = CompetitionCategory.STORYTELLING,
                    opensProfileTab = 1
                ),
                AppNotification(
                    id = "notif_4",
                    type = NotificationType.NEW_COMPETITION,
                    title = "New Competition Open: EchoCraft Voiceover",
                    message = "The official dramatic narration script is now unlocked. Step into the booth and submit your MP3/WAV reel for free.",
                    timestampLabel = labelAt(3L * DAY_MS),
                    dateTimeLabel = labelAt(3L * DAY_MS),
                    createdAtEpochMillis = nowMillis - (3L * DAY_MS),
                    isUnread = false,
                    targetCompetitionId = "comp_voice_echoes",
                    targetCategory = CompetitionCategory.VOICEOVER
                ),
                AppNotification(
                    id = "notif_5",
                    type = NotificationType.PLATFORM_ANNOUNCEMENT,
                    title = "Welcome to Free TalentVerse + Optional Premium Visibility",
                    message = "Every competition is now 100% free to join. Optional Premium Membership adds visual distinction without ever affecting scores or rankings.",
                    timestampLabel = labelAt(5L * DAY_MS),
                    dateTimeLabel = labelAt(5L * DAY_MS),
                    createdAtEpochMillis = nowMillis - (5L * DAY_MS),
                    isUnread = false,
                    opensPremiumScreen = true
                )
            )
        }

        fun seedPublicArtists(): List<PublicArtistProfile> = listOf(
            PublicArtistProfile(
                id = "artist_meera",
                displayName = "Meera Kulkarni",
                username = "@meera.atelier",
                city = "Pune, IN",
                bio = "Atmospheric gouache and ink illustrator capturing monsoon light, nocturnal streets, and architectural memory.",
                primaryDiscipline = CompetitionCategory.DRAWING,
                membershipTier = MembershipTier.FREE,
                isFeatured = true,
                competitionsEntered = 9,
                winsCount = 4,
                certificatesCount = 7,
                juryScore = 98.4,
                creativeInterests = listOf("Gouache", "Architectural Ink", "Nocturne Studies"),
                featuredWorkTitle = "Monsoon Lanterns on Slate",
                featuredWorkImageRes = R.drawable.img_drawing_hero_1797047404676
            ),
            PublicArtistProfile(
                id = "artist_daniel",
                displayName = "Daniel Okafor",
                username = "@danielsings",
                city = "London, UK",
                bio = "Soulful acoustic vocalist and composer crafting intimate one-take harmonies and studio sessions.",
                primaryDiscipline = CompetitionCategory.SINGING,
                membershipTier = MembershipTier.PREMIUM,
                isFeatured = true,
                competitionsEntered = 8,
                winsCount = 3,
                certificatesCount = 6,
                juryScore = 97.2,
                creativeInterests = listOf("Acoustic Soul", "Vocal Arrangement", "Live Studio"),
                featuredWorkTitle = "Amber Echoes (Unplugged)",
                featuredWorkImageRes = R.drawable.img_singing_hero_1797047406177
            ),
            PublicArtistProfile(
                id = "artist_clara",
                displayName = "Clara Lindholm",
                username = "@clarawrites",
                city = "Stockholm, SE",
                bio = "Audio fiction storyteller weaving speculative folklore, coastal mysteries, and quiet character portraits.",
                primaryDiscipline = CompetitionCategory.STORYTELLING,
                membershipTier = MembershipTier.FREE,
                isFeatured = false,
                competitionsEntered = 7,
                winsCount = 3,
                certificatesCount = 5,
                juryScore = 95.8,
                creativeInterests = listOf("Speculative Fiction", "Audio Drama", "Folklore"),
                featuredWorkTitle = "The Cartographer of Forgotten Doors",
                featuredWorkImageRes = R.drawable.img_storytelling_hero_1797047407121
            ),
            PublicArtistProfile(
                id = "artist_kenji",
                displayName = "Kenji Takahashi",
                username = "@kenjivoice",
                city = "Tokyo, JP",
                bio = "Voice actor and narrator specializing in character contrast, cinematic pacing, and documentary narration.",
                primaryDiscipline = CompetitionCategory.VOICEOVER,
                membershipTier = MembershipTier.PREMIUM,
                isFeatured = true,
                competitionsEntered = 6,
                winsCount = 2,
                certificatesCount = 5,
                juryScore = 94.9,
                creativeInterests = listOf("Character Acting", "Narration", "Audiobooks"),
                featuredWorkTitle = "The Clockwork Archivist",
                featuredWorkImageRes = R.drawable.img_voiceover_hero_1797047407055
            ),
            PublicArtistProfile(
                id = "artist_sofia",
                displayName = "Sofia Morales",
                username = "@sofia.pigment",
                city = "Madrid, ES",
                bio = "Fine-art painter exploring bold impasto palettes, twilight portraits, and expressive brushwork.",
                primaryDiscipline = CompetitionCategory.DRAWING,
                membershipTier = MembershipTier.FREE,
                isFeatured = false,
                competitionsEntered = 6,
                winsCount = 2,
                certificatesCount = 4,
                juryScore = 93.6,
                creativeInterests = listOf("Oil & Acrylic", "Portraits", "Color Theory"),
                featuredWorkTitle = "Cobalt Nocturne Study",
                featuredWorkImageRes = R.drawable.img_drawing_hero_1797047404676
            )
        )

        fun seedCommunityArtworks(nowMillis: Long = System.currentTimeMillis()): List<CommunityArtworkItem> {
            val hourMs = 60L * 60L * 1000L
            return listOf(
                CommunityArtworkItem(
                    id = "art_monsoon_lanterns",
                    title = "Monsoon Lanterns on Slate",
                    description = "Layered gouache study of warm alley lanterns reflecting over rain-soaked cobblestone.",
                    artistId = "artist_meera",
                    artistName = "Meera Kulkarni",
                    artistUsername = "@meera.atelier",
                    artistTier = MembershipTier.FREE,
                    category = CompetitionCategory.DRAWING,
                    imageRes = R.drawable.img_drawing_hero_1797047404676,
                    competitionTitle = "Golden Hour Canvas Showcase",
                    likeCount = 184,
                    isFeatured = true,
                    isTrending = true,
                    timestampLabel = "3h ago",
                    createdAtEpochMillis = nowMillis - (3L * hourMs)
                ),
                CommunityArtworkItem(
                    id = "art_cobalt_nocturne",
                    title = "Cobalt Nocturne Study",
                    description = "Expressive twilight acrylic piece contrasting cool indigo washes with amber rim lighting.",
                    artistId = "artist_sofia",
                    artistName = "Sofia Morales",
                    artistUsername = "@sofia.pigment",
                    artistTier = MembershipTier.FREE,
                    category = CompetitionCategory.DRAWING,
                    imageRes = R.drawable.img_storytelling_hero_1797047407121,
                    competitionTitle = "Chromatic Horizons Art Cup",
                    likeCount = 142,
                    isFeatured = true,
                    isTrending = true,
                    timestampLabel = "6h ago",
                    createdAtEpochMillis = nowMillis - (6L * hourMs)
                ),
                CommunityArtworkItem(
                    id = "art_velvet_stage",
                    title = "Amber Echoes — Studio Frame",
                    description = "Behind-the-mic visual companion to Daniel's acoustic championship winning performance.",
                    artistId = "artist_daniel",
                    artistName = "Daniel Okafor",
                    artistUsername = "@danielsings",
                    artistTier = MembershipTier.PREMIUM,
                    category = CompetitionCategory.SINGING,
                    imageRes = R.drawable.img_singing_hero_1797047406177,
                    competitionTitle = "Velvet Mic Vocal Championship",
                    likeCount = 129,
                    isFeatured = false,
                    isTrending = true,
                    timestampLabel = "9h ago",
                    createdAtEpochMillis = nowMillis - (9L * hourMs)
                ),
                CommunityArtworkItem(
                    id = "art_botanical_ink",
                    title = "Botanical Fern & Gold Leaf",
                    description = "Fine-liner botanical ink drawing finished with delicate gold ink highlights.",
                    artistId = "artist_kenji",
                    artistName = "Kenji Takahashi",
                    artistUsername = "@kenjivoice",
                    artistTier = MembershipTier.PREMIUM,
                    category = CompetitionCategory.DRAWING,
                    imageRes = R.drawable.img_voiceover_hero_1797047407055,
                    competitionTitle = "Botanical Ink & Line Biennale",
                    likeCount = 96,
                    isFeatured = false,
                    isTrending = false,
                    timestampLabel = "1d ago",
                    createdAtEpochMillis = nowMillis - DAY_MS
                )
            )
        }
    }
}
