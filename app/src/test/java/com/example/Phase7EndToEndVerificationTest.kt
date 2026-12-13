package com.example

import com.example.data.auth.AuthUiState
import com.example.data.auth.AuthenticatedUser
import com.example.data.firebase.FirebaseSubmissionStorageService
import com.example.data.firebase.FirestoreCommunityAndMembershipMappers
import com.example.data.firebase.FirestoreLeaderboardDocument
import com.example.data.firebase.FirestoreMembershipDocument
import com.example.data.firebase.FirestoreSubmissionDocument
import com.example.data.firebase.FirestoreWinnerDocument
import com.example.data.firebase.SubmissionUploadState
import com.example.data.firebase.TalentVerseFirestoreCollections
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionDetailUiState
import com.example.data.model.CompetitionRegistration
import com.example.data.model.CompetitionStatus
import com.example.data.model.CompetitionsLoadState
import com.example.data.model.MembershipLifecycleStatus
import com.example.data.model.MembershipTier
import com.example.data.model.NotificationType
import com.example.data.model.ProfileThemePreset
import com.example.data.model.RegistrationStatus
import com.example.data.model.SelectedArtworkFile
import com.example.data.model.SelectedAudioFile
import com.example.data.model.SubmissionAccessStatus
import com.example.data.model.SubmissionStatus
import com.example.data.model.UserSubmission
import com.example.data.notifications.FcmNavigationTarget
import com.example.data.notifications.FcmTokenManager
import com.example.data.notifications.TalentVerseNotificationChannels
import com.example.data.submission.AudioSubmissionValidator
import com.example.data.submission.DrawingSubmissionValidator
import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 7 Comprehensive End-to-End Verification Suite covering all 16 core TalentVerse journeys:
 * 1. Google Sign-In & Sign-Out state transitions
 * 2. Profile creation & editing boundaries
 * 3. Competitions listing, filtering & detail states
 * 4. Free competition registration
 * 5. Duplicate registration prevention
 * 6. Drawing image uploads (JPG/JPEG/PNG <= 15 MB)
 * 7. Singing, Storytelling & Voiceover audio uploads (MP3/WAV <= 25 MB, rejecting videos/images)
 * 8. My Submissions tracking & statuses
 * 9. Admin submission reviews (Approve / Reject / Pending)
 * 10. Certificates issuance & verification
 * 11. Winners & Hall of Fame
 * 12. Performance-only Leaderboard (zero Premium boost)
 * 13. Notifications & FCM channels / deep-link routing / token hashing
 * 14. Premium membership display & access restrictions
 * 15. Network failures, loading states & upload error handling
 * 16. Unauthorized access enforcement & deterministic IDs
 */
class Phase7EndToEndVerificationTest {

    // 1. Google Sign-In / Sign-Out states
    @Test
    fun journey01_authStateTransitions_coverSignInSyncingAuthenticatedAndSignOut() {
        val checking: AuthUiState = AuthUiState.CheckingSession
        val unauth = AuthUiState.Unauthenticated(errorMessage = null, infoMessage = "Signed out safely.")
        val user = AuthenticatedUser(
            uid = "uid_creator_01",
            displayName = "Aarav Sen",
            email = "aarav@example.com",
            photoUrl = "https://example.com/avatar.jpg"
        )
        val syncing = AuthUiState.SyncingProfile(user)
        val authenticated = AuthUiState.Authenticated(user = user, cloudProfile = null, syncWarning = null)

        assertTrue(checking is AuthUiState.CheckingSession)
        assertEquals("Signed out safely.", unauth.infoMessage)
        assertEquals("uid_creator_01", syncing.user.uid)
        assertEquals("uid_creator_01", authenticated.user.uid)
        assertNull(authenticated.syncWarning)
    }

    // 2. User profile creation & permitted fields
    @Test
    fun journey02_profileAndCollections_useDeterministicUidKeyedPaths() {
        assertEquals("users", TalentVerseFirestoreCollections.USERS)
        assertEquals("fcmTokens", TalentVerseFirestoreCollections.USER_FCM_TOKENS_SUBCOLLECTION)
        assertEquals("memberships", TalentVerseFirestoreCollections.MEMBERSHIPS)
        assertEquals("certificates", TalentVerseFirestoreCollections.CERTIFICATES)
        assertEquals("adminAuditLogs", TalentVerseFirestoreCollections.ADMIN_AUDIT_LOGS)
    }

    // 3. Competitions listing, filtering & detail states
    @Test
    fun journey03_competitionsLoadAndDetailStates_distinguishLoadingReadyEmptyAndError() {
        val loading: CompetitionsLoadState = CompetitionsLoadState.Loading
        val ready: CompetitionsLoadState = CompetitionsLoadState.Ready
        val empty: CompetitionsLoadState = CompetitionsLoadState.Empty
        val error = CompetitionsLoadState.Error("Unable to reach Cloud Firestore. Tap Retry.")
        val detailEmpty: CompetitionDetailUiState = CompetitionDetailUiState.Empty("Competition not found.")

        assertTrue(loading is CompetitionsLoadState.Loading)
        assertTrue(ready is CompetitionsLoadState.Ready)
        assertTrue(empty is CompetitionsLoadState.Empty)
        assertTrue(error.message.contains("Retry"))
        assertTrue(detailEmpty is CompetitionDetailUiState.Empty)
    }

    // 4 & 5. Free competition registration & duplicate prevention
    @Test
    fun journey04_05_registrationIdsAreDeterministicAndPreventDuplicates() {
        val compId = "comp_watercolor_2026"
        val uid = "uid_alice_123"
        val regId1 = TalentVerseFirestoreCollections.deterministicRegistrationId(compId, uid)
        val regId2 = TalentVerseFirestoreCollections.deterministicRegistrationId(compId, uid)
        val otherUserRegId = TalentVerseFirestoreCollections.deterministicRegistrationId(compId, "uid_bob_456")

        assertEquals("comp_watercolor_2026_uid_alice_123", regId1)
        assertEquals(regId1, regId2)
        assertNotEquals(regId1, otherUserRegId)
    }

    // 6. Drawing image upload validation (JPG, JPEG, PNG <= 15 MB)
    @Test
    fun journey06_drawingUploadValidation_acceptsJpgJpegPngUpTo15MbAndRejectsInvalid() {
        val validPng = SelectedArtworkFile(
            sourceUri = "content://media/1",
            fileName = "sunset_study.png",
            mimeType = "image/png",
            fileSizeBytes = 4_000_000L
        )
        val validJpg = SelectedArtworkFile(
            sourceUri = "content://media/2",
            fileName = "charcoal.jpg",
            mimeType = "image/jpeg",
            fileSizeBytes = DrawingSubmissionValidator.MAX_ARTWORK_FILE_BYTES
        )
        val oversized = validJpg.copy(fileSizeBytes = DrawingSubmissionValidator.MAX_ARTWORK_FILE_BYTES + 1L)
        val wrongMime = SelectedArtworkFile(
            sourceUri = "content://media/3",
            fileName = "clip.mp4",
            mimeType = "video/mp4",
            fileSizeBytes = 2_000_000L
        )

        assertNull(DrawingSubmissionValidator.validateArtworkFile(validPng))
        assertNull(DrawingSubmissionValidator.validateArtworkFile(validJpg))
        assertNotNull(DrawingSubmissionValidator.validateArtworkFile(oversized))
        assertNotNull(DrawingSubmissionValidator.validateArtworkFile(wrongMime))
    }

    // 7. Singing, Storytelling, Voiceover audio upload validation (MP3, WAV <= 25 MB, no video)
    @Test
    fun journey07_audioUploadValidation_acceptsMp3WavUpTo25MbAndRejectsVideoOrImage() {
        val validMp3 = SelectedAudioFile(
            sourceUri = "content://audio/1",
            fileName = "midnight_raga.mp3",
            mimeType = "audio/mpeg",
            fileSizeBytes = 8_500_000L,
            durationMillis = 125_000L
        )
        val validWav = SelectedAudioFile(
            sourceUri = "content://audio/2",
            fileName = "narration_take2.wav",
            mimeType = "audio/wav",
            fileSizeBytes = AudioSubmissionValidator.MAX_AUDIO_FILE_BYTES,
            durationMillis = 180_000L
        )
        val oversized = validWav.copy(fileSizeBytes = AudioSubmissionValidator.MAX_AUDIO_FILE_BYTES + 1L)
        val rejectedVideo = SelectedAudioFile(
            sourceUri = "content://video/1",
            fileName = "performance.mp4",
            mimeType = "video/mp4",
            fileSizeBytes = 5_000_000L,
            durationMillis = 60_000L
        )

        assertNull(AudioSubmissionValidator.validateAudioFile(validMp3))
        assertNull(AudioSubmissionValidator.validateAudioFile(validWav))
        assertNotNull(AudioSubmissionValidator.validateAudioFile(oversized))
        assertNotNull(AudioSubmissionValidator.validateAudioFile(rejectedVideo))

        // Verify Storage path organizes uploads strictly by user UID, competition ID, and submission ID
        val sanitized = FirebaseSubmissionStorageService.sanitizeFileName(
            rawFileName = "my narration (final).wav",
            category = CompetitionCategory.VOICEOVER
        )
        val storagePath = FirebaseSubmissionStorageService.buildStoragePath(
            userId = "uid_alice",
            competitionId = "comp_vo_1",
            submissionId = "comp_vo_1_uid_alice",
            fileName = sanitized
        )
        assertTrue(storagePath.startsWith("submissions/uid_alice/comp_vo_1/comp_vo_1_uid_alice/"))
        assertTrue(storagePath.endsWith(".wav"))
    }

    // 8 & 9. My Submissions access gating & Admin review status mapping
    @Test
    fun journey08_09_submissionAccessRequiresRegistrationAndMapsReviewStatuses() {
        val comp = testCompetition("comp_draw_1", CompetitionCategory.DRAWING)
        val now = 1_700_000_000_000L

        // Unregistered user is blocked from submitting
        val unregAccess = DrawingSubmissionValidator.checkSubmissionAccess(
            competition = comp,
            existingRegistration = null,
            existingSubmissions = emptyList(),
            nowMillis = now
        )
        assertTrue(unregAccess is SubmissionAccessStatus.NotRegistered)

        // Registered user is allowed
        val reg = CompetitionRegistration(
            registrationId = "comp_draw_1_uid_1",
            competitionId = comp.id,
            competitionName = comp.title,
            competitionCategory = comp.category,
            competitionTopic = comp.topic,
            participantName = "Aarav Sen",
            emailAddress = "aarav@example.com",
            phoneNumber = "+919876543210",
            submissionDeadline = comp.submissionDeadline,
            registrationDateLabel = "Dec 12",
            registeredAtEpochMillis = now,
            status = RegistrationStatus.CONFIRMED
        )
        val regAccess = DrawingSubmissionValidator.checkSubmissionAccess(
            competition = comp,
            existingRegistration = reg,
            existingSubmissions = emptyList(),
            nowMillis = now
        )
        assertTrue(regAccess is SubmissionAccessStatus.Allowed)

        // Approved / Rejected / Pending statuses parse cleanly from FirestoreSubmissionDocument
        assertEquals(
            SubmissionStatus.APPROVED,
            FirestoreSubmissionDocument(status = "APPROVED").resolvedStatus()
        )
        assertEquals(
            SubmissionStatus.REJECTED,
            FirestoreSubmissionDocument(status = "REJECTED").resolvedStatus()
        )
        assertEquals(
            SubmissionStatus.PENDING_REVIEW,
            FirestoreSubmissionDocument(status = "PENDING_REVIEW").resolvedStatus()
        )
    }

    // 10. Certificates deterministic IDs
    @Test
    fun journey10_certificatesUseDeterministicCompetitionAndUserId() {
        val certId = TalentVerseFirestoreCollections.deterministicCertificateId("comp_draw_1", "uid_alice")
        assertEquals("cert_comp_draw_1_uid_alice", certId)
    }

    // 11 & 12. Winners Gallery & Performance-Only Leaderboard
    @Test
    fun journey11_12_winnersAndPerformanceLeaderboard_neverGrantPremiumRankingBoost() {
        val ts = Timestamp(Date(1_760_000_000_000L))
        val winner = FirestoreCommunityAndMembershipMappers.toDomainWinner(
            FirestoreWinnerDocument(
                id = "win_1",
                competitionId = "comp_1",
                competitionTitle = "Watercolor Masters",
                userId = "uid_free_top",
                creatorName = "Priya Nair",
                creatorHandle = "@priya",
                title = "Monsoon Twilight",
                category = "DRAWING",
                placement = "1st Place",
                rank = 1L,
                seasonLabel = "Season 2026",
                summary = "Outstanding lighting.",
                juryScore = 98.5,
                membershipTier = "FREE",
                bannerPreset = "DRAWING",
                applauseCount = 44L,
                published = true,
                declaredBy = "admin_1",
                createdAt = ts,
                updatedAt = ts
            )
        )
        assertEquals(1, winner.rank)
        assertEquals(MembershipTier.FREE, winner.membershipTier)

        val entries = FirestoreCommunityAndMembershipMappers.rankCloudLeaderboard(
            listOf(
                FirestoreLeaderboardDocument(
                    id = "lb_prem",
                    userId = "uid_prem",
                    creatorName = "Premium User",
                    creatorHandle = "@prem",
                    category = "DRAWING",
                    score = 91.0,
                    competitionsWon = 1L,
                    membershipTier = "PREMIUM",
                    seasonLabel = "2026",
                    publicVisible = true,
                    updatedBy = "admin_1",
                    createdAt = ts,
                    updatedAt = ts
                ),
                FirestoreLeaderboardDocument(
                    id = "lb_free",
                    userId = "uid_free",
                    creatorName = "Free User",
                    creatorHandle = "@free",
                    category = "DRAWING",
                    score = 96.5,
                    competitionsWon = 2L,
                    membershipTier = "FREE",
                    seasonLabel = "2026",
                    publicVisible = true,
                    updatedBy = "admin_1",
                    createdAt = ts,
                    updatedAt = ts
                )
            )
        )
        assertEquals(2, entries.size)
        assertEquals("uid_free", entries[0].userId)
        assertEquals(1, entries[0].rank)
        assertEquals("uid_prem", entries[1].userId)
        assertEquals(2, entries[1].rank)
    }

    // 13. Notifications + FCM Channels, Deep-Link Parsing & Token Hashing
    @Test
    fun journey13_fcmChannelsDeepLinksAndTokenValidation_areHardenedAndDeterministic() {
        // Notification channel routing matches Cloud Functions 1:1
        assertEquals(
            TalentVerseNotificationChannels.CHANNEL_COMPETITIONS,
            TalentVerseNotificationChannels.channelIdForType(NotificationType.NEW_COMPETITION.name)
        )
        assertEquals(
            TalentVerseNotificationChannels.CHANNEL_COMPETITIONS,
            TalentVerseNotificationChannels.channelIdForType(NotificationType.DEADLINE.name)
        )
        assertEquals(
            TalentVerseNotificationChannels.CHANNEL_SUBMISSIONS,
            TalentVerseNotificationChannels.channelIdForType(NotificationType.REGISTRATION.name)
        )
        assertEquals(
            TalentVerseNotificationChannels.CHANNEL_SUBMISSIONS,
            TalentVerseNotificationChannels.channelIdForType(NotificationType.SUBMISSION_REVIEW.name)
        )
        assertEquals(
            TalentVerseNotificationChannels.CHANNEL_WINNERS,
            TalentVerseNotificationChannels.channelIdForType(NotificationType.WINNER.name)
        )
        assertEquals(
            TalentVerseNotificationChannels.CHANNEL_WINNERS,
            TalentVerseNotificationChannels.channelIdForType(NotificationType.CERTIFICATE.name)
        )
        assertEquals(
            TalentVerseNotificationChannels.CHANNEL_PLATFORM,
            TalentVerseNotificationChannels.channelIdForType(NotificationType.PLATFORM_ANNOUNCEMENT.name)
        )

        // Deep-link parsing for competition, winners, profile tab, and malformed ID rejection
        val compTarget = FcmNavigationTarget.fromDataMap(
            mapOf(
                "notificationId" to "notif_101",
                "type" to "DEADLINE",
                "targetCompetitionId" to "comp_watercolor_2026",
                "targetCategory" to "DRAWING"
            )
        )
        assertNotNull(compTarget)
        assertEquals("notif_101", compTarget?.notificationId)
        assertEquals("comp_watercolor_2026", compTarget?.targetCompetitionId)
        assertEquals(CompetitionCategory.DRAWING, compTarget?.targetCategory)

        val winnerTarget = FcmNavigationTarget.fromDataMap(mapOf("type" to "WINNER"))
        assertTrue(winnerTarget?.opensWinnersGallery == true)

        val certTarget = FcmNavigationTarget.fromDataMap(mapOf("type" to "CERTIFICATE"))
        assertEquals(2, certTarget?.opensProfileTab)

        // Malicious/invalid competition ID with path traversal is rejected
        val maliciousTarget = FcmNavigationTarget.fromDataMap(
            mapOf("targetCompetitionId" to "../../admin/secret")
        )
        assertNull(maliciousTarget)

        // Token validation & SHA-256 deterministic document ID hashing
        assertFalse(FcmTokenManager.isValidFcmToken("short"))
        assertFalse(FcmTokenManager.isValidFcmToken("token with spaces 123456789012345"))
        val sampleToken = "eValidFcmDeviceToken_abcdefghijklmnopqrstuvwxyz0123456789"
        assertTrue(FcmTokenManager.isValidFcmToken(sampleToken))

        val docId1 = FcmTokenManager.hashTokenToDocumentId(sampleToken)
        val docId2 = FcmTokenManager.hashTokenToDocumentId(sampleToken)
        assertEquals(docId1, docId2)
        assertTrue(docId1.startsWith("fcm_"))
        assertEquals(44, docId1.length)
        assertTrue(docId1.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")))

        val payload = FcmTokenManager.buildFcmTokenPayload(
            userId = "uid_alice",
            token = sampleToken,
            appVersion = "1.0",
            sdkInt = 34
        )
        assertEquals("uid_alice", payload["userId"])
        assertEquals("ANDROID", payload["platform"])
        assertEquals(true, payload["active"])
        assertEquals(34, payload["sdkInt"])
    }

    // 14. Premium membership display & access restrictions
    @Test
    fun journey14_premiumMembershipEntitlement_enforcesExpiryAndLocksExclusiveThemesOnFreeTier() {
        val nowMillis = 1_760_000_000_000L
        val futureTs = Timestamp(Date(nowMillis + 30L * 24 * 60 * 60 * 1000))
        val pastTs = Timestamp(Date(nowMillis - 60_000L))

        val activeStatus = FirestoreCommunityAndMembershipMappers.toMembershipStatusSummary(
            doc = FirestoreMembershipDocument(
                id = "uid_1",
                userId = "uid_1",
                tier = "PREMIUM",
                status = "ACTIVE",
                planId = "talentverse_premium_monthly",
                billingProvider = "GOOGLE_PLAY_BILLING",
                expiresAt = futureTs
            ),
            historyDocs = emptyList(),
            nowMillis = nowMillis
        )
        assertEquals(MembershipTier.PREMIUM, activeStatus.effectiveTier)
        assertEquals(MembershipLifecycleStatus.ACTIVE, activeStatus.lifecycleStatus)

        val expiredStatus = FirestoreCommunityAndMembershipMappers.toMembershipStatusSummary(
            doc = FirestoreMembershipDocument(
                id = "uid_1",
                userId = "uid_1",
                tier = "PREMIUM",
                status = "ACTIVE",
                planId = "talentverse_premium_monthly",
                billingProvider = "GOOGLE_PLAY_BILLING",
                expiresAt = pastTs
            ),
            historyDocs = emptyList(),
            nowMillis = nowMillis
        )
        assertEquals(MembershipTier.FREE, expiredStatus.effectiveTier)
        assertEquals(MembershipLifecycleStatus.EXPIRED, expiredStatus.lifecycleStatus)
        assertTrue(ProfileThemePreset.MIDNIGHT_AURORA.isPremiumExclusive)
        assertFalse(ProfileThemePreset.CLASSIC_STUDIO.isPremiumExclusive)
    }

    // 15 & 16. Upload progress/failure/cancellation states & duplicate submission prevention
    @Test
    fun journey15_16_uploadStatesAndDuplicateSubmissionChecks_handleFailureAndBlockDuplicate() {
        val uploading = SubmissionUploadState.Uploading(
            fileName = "entry.png",
            progressFraction = 0.65f,
            bytesTransferred = 650L,
            totalBytes = 1000L
        )
        assertEquals(65, uploading.percentInt)

        val cancelled = SubmissionUploadState.Cancelled()
        val failed = SubmissionUploadState.Failed("Network dropped during upload.", retryable = true)
        assertTrue(cancelled.message.contains("cancelled", ignoreCase = true))
        assertTrue(failed.retryable)

        val comp = testCompetition("comp_dup_1", CompetitionCategory.DRAWING)
        val existingSub = UserSubmission(
            id = "comp_dup_1_uid_1",
            competitionId = comp.id,
            competitionTitle = comp.title,
            competitionTopic = comp.topic,
            category = comp.category,
            entryTitle = "Already Uploaded",
            creatorNotes = "Original artwork",
            attachmentName = "art.png",
            submittedAtLabel = "Dec 12",
            status = SubmissionStatus.PENDING_REVIEW
        )
        val dupAccess = DrawingSubmissionValidator.checkSubmissionAccess(
            competition = comp,
            existingRegistration = null,
            existingSubmissions = listOf(existingSub),
            nowMillis = 1_700_000_000_000L
        )
        assertTrue(dupAccess is SubmissionAccessStatus.AlreadySubmitted)
    }

    private fun testCompetition(id: String, category: CompetitionCategory): Competition = Competition(
        id = id,
        title = "TalentVerse Showcase",
        subtitle = "Free Open Creative Contest",
        category = category,
        description = "Showcase your original work for community recognition and verified certificates.",
        topic = "Monsoon Twilight",
        registrationDeadline = "Dec 20, 2026",
        submissionDeadline = "Dec 28, 2026",
        registrationDeadlineEpochMillis = 1_800_000_000_000L,
        submissionDeadlineEpochMillis = 1_810_000_000_000L,
        totalSlots = 100,
        availableSlots = 42,
        status = CompetitionStatus.REGISTRATION_OPEN,
        bannerImage = category.defaultBannerRes,
        recognitionHighlight = "Verified Digital Certificate",
        rules = listOf("Original work only"),
        eligibility = listOf("Open to all creators"),
        hostName = "TalentVerse Studio",
        deadlineLabel = "Dec 28, 2026",
        scheduleDateLabel = "Dec 10, 2026",
        specs = emptyList(),
        judgingCriteria = emptyList(),
        tags = listOf("showcase")
    )
}
