package com.example

import com.example.data.admin.UserRole
import com.example.data.admin.VerifiedAdminAccessFactory
import com.example.data.auth.AuthenticatedUser
import com.example.data.auth.FirestoreNotificationPreferences
import com.example.data.auth.FirestoreUserProfile
import com.example.data.auth.UserProfileCloudRepository
import com.example.data.firebase.FirestoreCompetitionDocument
import com.example.data.firebase.FirestoreRegistrationDocument
import com.example.data.firebase.FirestoreTalentVerseMappers
import com.example.data.firebase.TalentVerseFirestoreCollections
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.firebase.friendlyFirestoreMessageForCode
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionDetailUiState
import com.example.data.model.CompetitionStatus
import com.example.data.model.CompetitionsLoadState
import com.example.data.model.CreatorProfile
import com.example.data.model.MembershipTier
import com.example.data.model.NotificationPreferences
import com.example.data.model.RegistrationRequest
import com.example.data.model.RegistrationStatus
import com.example.data.model.RegistrationSubmitResult
import com.example.data.registration.RegistrationValidator
import com.example.data.repository.FirestoreTalentVerseRepository
import com.example.data.repository.SampleTalentVerseRepository
import com.example.viewmodel.TalentVerseViewModel
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class Phase4FirestoreIntegrationTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // -------------------------------------------------------------------------
    // 1. User Profile Creation, Editing, Notification Preferences & Persistence
    // -------------------------------------------------------------------------

    @Test
    fun `profile merge preserves edited cloud fields and never exposes admin or premium overrides`() {
        val local = CreatorProfile(
            displayName = "Default Name",
            handle = "@default",
            bio = "Local default bio",
            primaryDiscipline = CompetitionCategory.DRAWING,
            city = "Local City",
            joinedLabel = "Member since Season 4",
            membershipTier = MembershipTier.FREE
        )
        val authUser = AuthenticatedUser(
            uid = "uid_creator_1",
            displayName = "Google Name",
            email = "creator@example.com",
            photoUrl = "https://lh3.googleusercontent.com/google_avatar",
            isEmailVerified = true
        )
        val cloud = FirestoreUserProfile(
            id = "uid_creator_1",
            userId = "uid_creator_1",
            displayName = "Meera Edited",
            handle = "@meera.studio",
            email = "creator@example.com",
            photoUrl = "https://storage.googleapis.com/talentverse/meera.jpg",
            bio = "Watercolor artist & spoken word creator",
            city = "Pune, IN",
            primaryDiscipline = CompetitionCategory.STORYTELLING.name,
            profileBannerTagline = "Stories in ink and voice",
            creativeInterests = listOf("Watercolor & Ink", "Spoken Stories"),
            notificationPreferences = FirestoreNotificationPreferences(
                competitionAnnouncements = true,
                registrationAndSubmissions = true,
                deadlineReminders = false,
                winnerAndCertificates = true,
                premiumUpdates = false,
                platformAnnouncements = true
            )
        )

        val merged = FirestoreTalentVerseMappers.mergeProfileWithCloudAccount(local, authUser, cloud)

        assertEquals("Meera Edited", merged.displayName)
        assertEquals("@meera.studio", merged.handle)
        assertEquals("Watercolor artist & spoken word creator", merged.bio)
        assertEquals("Pune, IN", merged.city)
        assertEquals(CompetitionCategory.STORYTELLING, merged.primaryDiscipline)
        assertEquals("Stories in ink and voice", merged.profileBannerTagline)
        assertEquals(listOf("Watercolor & Ink", "Spoken Stories"), merged.creativeInterests)
        assertEquals("https://storage.googleapis.com/talentverse/meera.jpg", merged.avatarUri)
        // Membership tier remains strictly FREE (cannot be elevated via /users profile document)
        assertEquals(MembershipTier.FREE, merged.membershipTier)

        val prefs = cloud.resolvedNotificationPreferences()
        assertNotNull(prefs)
        assertFalse(prefs!!.deadlineReminders)
        assertFalse(prefs.premiumUpdates)
        assertTrue(prefs.competitionAnnouncements)
    }

    @Test
    fun `profile edits persist across ViewModel restart using cloud profile repository`() = runTest {
        val fakeCloudRepo = InMemoryCloudProfileRepo()
        val authUser = AuthenticatedUser(
            uid = "uid_persist_42",
            displayName = "Aarav Google",
            email = "aarav@example.com",
            photoUrl = "https://example.com/aarav.png",
            isEmailVerified = true
        )
        fakeCloudRepo.syncUserProfileOnSignIn(authUser)

        val vm1 = TalentVerseViewModel(
            repository = SampleTalentVerseRepository(),
            authenticatedUser = authUser,
            initialCloudProfile = fakeCloudRepo.currentProfile(),
            cloudProfileRepository = fakeCloudRepo
        )
        vm1.updateProfile(
            displayName = "Aarav Cloud Studio",
            bio = "Persisted bio across restarts",
            city = "Jaipur, IN",
            primaryDiscipline = CompetitionCategory.SINGING,
            username = "aarav_cloud",
            creativeInterests = listOf("Acoustic Vocals", "Classical & Fusion"),
            profileBannerTagline = "Voices of the Monsoon"
        )
        advanceUntilIdle()

        // Simulate logout -> login / app restart with fresh ViewModel & re-sync
        val resynced = fakeCloudRepo.syncUserProfileOnSignIn(authUser).getOrThrow()
        assertEquals("Aarav Cloud Studio", resynced.displayName)
        assertEquals("@aarav_cloud", resynced.handle)
        assertEquals("Persisted bio across restarts", resynced.bio)
        assertEquals("Jaipur, IN", resynced.city)
        assertEquals(CompetitionCategory.SINGING, resynced.resolvedDiscipline())
    }

    // -------------------------------------------------------------------------
    // 2. Competitions Mapping (Active, Upcoming, Completed & Rules Parity)
    // -------------------------------------------------------------------------

    @Test
    fun `competition Firestore documents map active, upcoming, and completed states with full details`() {
        val now = 1_780_000_000_000L
        val futureReg = Timestamp(Date(now + 5L * 86_400_000L))
        val futureSub = Timestamp(Date(now + 10L * 86_400_000L))

        val activeDoc = FirestoreCompetitionDocument(
            id = "comp_active_1",
            title = "Monsoon Ink Showcase",
            subtitle = "Fine art in monochrome ink",
            category = CompetitionCategory.DRAWING.name,
            description = "Submit an original ink illustration inspired by city rain.",
            topic = "Monsoon Silhouettes",
            totalSlots = 120L,
            availableSlots = 35L,
            registrationDeadline = "Nov 15, 2026",
            submissionDeadline = "Nov 20, 2026",
            registrationDeadlineAt = futureReg,
            submissionDeadlineAt = futureSub,
            rules = listOf("Original artwork only", "PNG or JPG under 15MB"),
            eligibility = listOf("Creators 14+ worldwide"),
            recognitionHighlight = "Verified Certificate & Hall of Fame",
            status = CompetitionStatus.REGISTRATION_OPEN.name,
            bannerPreset = CompetitionCategory.DRAWING.name,
            featured = true,
            published = true,
            hostName = "TalentVerse Curators",
            tags = listOf("ink", "drawing"),
            createdBy = "admin_1",
            createdAt = Timestamp(Date(now - 3600_000L))
        )
        val upcomingDoc = activeDoc.copy(id = "comp_upcoming_1", status = CompetitionStatus.UPCOMING.name)
        val completedDoc = activeDoc.copy(
            id = "comp_completed_1",
            status = CompetitionStatus.COMPLETED.name,
            availableSlots = 0L
        )

        val active = FirestoreTalentVerseMappers.toDomainCompetition(activeDoc, now)
        val upcoming = FirestoreTalentVerseMappers.toDomainCompetition(upcomingDoc, now)
        val completed = FirestoreTalentVerseMappers.toDomainCompetition(completedDoc, now)

        assertEquals(CompetitionStatus.REGISTRATION_OPEN, active.status)
        assertEquals(120, active.totalSlots)
        assertEquals(35, active.availableSlots)
        assertEquals(85, active.registeredCount)
        assertEquals(2, active.rules.size)
        assertEquals(CompetitionCategory.DRAWING.defaultBannerRes, active.bannerImage)
        assertTrue(active.isPublished)
        assertTrue(active.isFeatured)

        assertEquals(CompetitionStatus.UPCOMING, upcoming.status)
        assertEquals("Opens soon", upcoming.deadlineLabel)

        assertEquals(CompetitionStatus.COMPLETED, completed.status)
        assertEquals("Completed", completed.deadlineLabel)

        // Verify Firestore create payload contains exact required fields & no protected drift
        val payload = FirestoreTalentVerseMappers.toCompetitionCreatePayload(active, "admin_1")
        assertEquals("Monsoon Ink Showcase", payload["title"])
        assertEquals("DRAWING", payload["category"])
        assertEquals(120, payload["totalSlots"])
        assertEquals(35, payload["availableSlots"])
        assertEquals(true, payload["published"])
        assertEquals("admin_1", payload["createdBy"])
        assertFalse(payload.containsKey("id"))
    }

    // -------------------------------------------------------------------------
    // 3. Free Competition Registration, Duplicate Prevention & My Competitions
    // -------------------------------------------------------------------------

    @Test
    fun `deterministic registration ID and payload enforce single registration per competition per user`() {
        val compDoc = FirestoreCompetitionDocument(
            id = "comp_draw_01",
            title = "Midnight Sketch",
            category = CompetitionCategory.DRAWING.name,
            description = "Original nighttime charcoal drawing challenge.",
            topic = "Night Sky",
            totalSlots = 50L,
            availableSlots = 12L,
            registrationDeadline = "Dec 1, 2026",
            submissionDeadline = "Dec 10, 2026",
            status = CompetitionStatus.REGISTRATION_OPEN.name,
            bannerPreset = CompetitionCategory.DRAWING.name,
            published = true,
            hostName = "TalentVerse",
            createdBy = "admin_1"
        )
        val comp = FirestoreTalentVerseMappers.toDomainCompetition(compDoc)
        val detId = TalentVerseFirestoreCollections.deterministicRegistrationId(comp.id, "uid_alice")
        assertEquals("comp_draw_01_uid_alice", detId)

        val payload = FirestoreTalentVerseMappers.toRegistrationCreatePayload(
            uid = "uid_alice",
            competition = comp,
            participantName = "Alice Sen",
            emailAddress = "alice@example.com",
            phoneNumber = "+919876543210",
            rulesAccepted = true
        )
        assertEquals("uid_alice", payload["userId"])
        assertEquals("comp_draw_01", payload["competitionId"])
        assertEquals("CONFIRMED", payload["status"])
        assertEquals(true, payload["rulesAccepted"])
        assertFalse(payload.containsKey("id"))

        // Map FirestoreRegistrationDocument back to domain for My Competitions
        val regDoc = FirestoreRegistrationDocument(
            id = detId,
            userId = "uid_alice",
            competitionId = comp.id,
            competitionName = comp.title,
            competitionCategory = comp.category.name,
            competitionTopic = comp.topic,
            participantName = "Alice Sen",
            emailAddress = "alice@example.com",
            phoneNumber = "+919876543210",
            submissionDeadline = comp.submissionDeadline,
            status = "CONFIRMED",
            rulesAccepted = true,
            createdAt = Timestamp(Date(1_780_000_000_000L))
        )
        val domainReg = FirestoreTalentVerseMappers.toDomainRegistration(regDoc)
        assertEquals(detId, domainReg.registrationId)
        assertEquals(RegistrationStatus.CONFIRMED, domainReg.status)

        // Duplicate registration check rejects second registration for same competition
        val duplicateCheck = RegistrationValidator.checkCompetitionEligibility(
            competition = comp,
            existingRegistrations = listOf(domainReg),
            nowMillis = 1_780_000_000_000L
        )
        assertTrue(duplicateCheck is RegistrationSubmitResult.DuplicateRegistration)
    }

    @Test
    fun `registration eligibility blocks upcoming, expired deadline, and zero-slot competitions`() {
        val now = 1_780_000_000_000L
        val baseComp = FirestoreTalentVerseMappers.toDomainCompetition(
            FirestoreCompetitionDocument(
                id = "comp_check",
                title = "Vocal Echoes",
                category = CompetitionCategory.SINGING.name,
                description = "Solo vocal competition for independent singers.",
                topic = "Acoustic Dusk",
                totalSlots = 20L,
                availableSlots = 5L,
                registrationDeadline = "Nov 5, 2026",
                submissionDeadline = "Nov 12, 2026",
                status = CompetitionStatus.REGISTRATION_OPEN.name,
                bannerPreset = CompetitionCategory.SINGING.name,
                published = true,
                hostName = "TalentVerse",
                createdBy = "admin_1"
            ),
            nowMillis = now
        )

        val upcomingIssue = RegistrationValidator.checkCompetitionEligibility(
            competition = baseComp.copy(status = CompetitionStatus.UPCOMING),
            existingRegistrations = emptyList(),
            nowMillis = now
        )
        assertTrue(upcomingIssue is RegistrationSubmitResult.RegistrationUnavailable)

        val expiredIssue = RegistrationValidator.checkCompetitionEligibility(
            competition = baseComp.copy(registrationDeadlineEpochMillis = now - 60_000L),
            existingRegistrations = emptyList(),
            nowMillis = now
        )
        assertTrue(expiredIssue is RegistrationSubmitResult.RegistrationUnavailable)

        val fullIssue = RegistrationValidator.checkCompetitionEligibility(
            competition = baseComp.copy(availableSlots = 0),
            existingRegistrations = emptyList(),
            nowMillis = now
        )
        assertTrue(fullIssue is RegistrationSubmitResult.RegistrationUnavailable)

        val openIssue = RegistrationValidator.checkCompetitionEligibility(
            competition = baseComp,
            existingRegistrations = emptyList(),
            nowMillis = now
        )
        assertNull(openIssue)
    }

    @Test
    fun `my competitions and competition detail handle loading, empty, and error states`() = runTest {
        val emptyRepo = SampleTalentVerseRepository(
            initialCompetitions = emptyList(),
            initialLoadState = CompetitionsLoadState.Empty
        )
        assertEquals(CompetitionsLoadState.Empty, emptyRepo.competitionsLoadState.first())
        val emptyDetail = emptyRepo.observeCompetitionDetail("missing_id").first()
        assertTrue(emptyDetail is CompetitionDetailUiState.Empty)

        val errorRepo = SampleTalentVerseRepository(
            initialCompetitions = emptyList(),
            initialLoadState = CompetitionsLoadState.Error("Offline: network unavailable")
        )
        val errorDetail = errorRepo.observeCompetitionDetail("any_id").first()
        assertTrue(errorDetail is CompetitionDetailUiState.Error)
        assertEquals("Offline: network unavailable", (errorDetail as CompetitionDetailUiState.Error).message)

        val readyRepo = SampleTalentVerseRepository()
        val firstComp = readyRepo.competitions.first().first { it.status == CompetitionStatus.REGISTRATION_OPEN }
        val result = readyRepo.registerForCompetition(
            RegistrationRequest(
                competitionId = firstComp.id,
                participantName = "Kiran Rao",
                emailAddress = "kiran@example.com",
                phoneNumber = "+919988776655",
                rulesAccepted = true
            )
        )
        assertTrue(result is RegistrationSubmitResult.Success)
        val myRegs = readyRepo.registrations.first()
        assertTrue(myRegs.any { it.competitionId == firstComp.id })
    }

    // -------------------------------------------------------------------------
    // 4. Unauthorized Admin Access & Offline/Error Handling
    // -------------------------------------------------------------------------

    @Test
    fun `verified admin access strictly requires verified email or server admin marker`() {
        val spoofedOwner = AuthenticatedUser(
            uid = "spoof_1",
            displayName = "Spoof",
            email = "harshmahato150@gmail.com",
            photoUrl = null,
            isEmailVerified = false
        )
        val verifiedOwner = spoofedOwner.copy(isEmailVerified = true)
        val normalUser = AuthenticatedUser(
            uid = "user_99",
            displayName = "Normal Creator",
            email = "normal@example.com",
            photoUrl = null,
            isEmailVerified = true
        )

        assertFalse(FirestoreTalentVerseRepository.isBootstrappedOwnerEmail(spoofedOwner))
        assertTrue(FirestoreTalentVerseRepository.isBootstrappedOwnerEmail(verifiedOwner))
        assertFalse(FirestoreTalentVerseRepository.isBootstrappedOwnerEmail(normalUser))

        val participantDesc = VerifiedAdminAccessFactory.descriptorFor(isVerifiedAdmin = false)
        assertEquals(UserRole.PARTICIPANT, participantDesc.role)
        val adminDesc = VerifiedAdminAccessFactory.descriptorFor(isVerifiedAdmin = true)
        assertEquals(UserRole.ADMIN, adminDesc.role)
    }

    @Test
    fun `offline and permission denied Firestore exceptions map to clear user-friendly messages`() {
        assertTrue(friendlyFirestoreMessageForCode("UNAVAILABLE", "Fallback").contains("internet", ignoreCase = true))
        assertTrue(friendlyFirestoreMessageForCode("PERMISSION_DENIED", "Fallback").contains("permission", ignoreCase = true))
        assertTrue(friendlyFirestoreMessageForCode("UNAUTHENTICATED", "Fallback").contains("sign in", ignoreCase = true))
        assertEquals(
            "Custom offline fallback",
            friendlyFirestoreMessage(java.io.IOException("Offline"), "Custom offline fallback")
        )
    }

    private class InMemoryCloudProfileRepo : UserProfileCloudRepository {
        private val flow = MutableStateFlow<FirestoreUserProfile?>(null)

        fun currentProfile(): FirestoreUserProfile? = flow.value

        override suspend fun syncUserProfileOnSignIn(user: AuthenticatedUser): Result<FirestoreUserProfile> {
            val existing = flow.value
            val synced = if (existing == null) {
                FirestoreUserProfile(
                    id = user.uid,
                    userId = user.uid,
                    displayName = user.displayName,
                    handle = "@${user.displayName.lowercase().replace(" ", "")}",
                    email = user.email,
                    photoUrl = user.photoUrl,
                    bio = "Default bio",
                    city = "Bengaluru, IN",
                    primaryDiscipline = CompetitionCategory.DRAWING.name,
                    profileBannerTagline = "Creating across canvas and sound",
                    creativeInterests = listOf("Digital Illustration"),
                    notificationPreferences = FirestoreNotificationPreferences()
                )
            } else {
                // Mirrors FirestoreUserProfileRepository: preserve user-edited displayName/photoUrl
                existing.copy(
                    email = user.email ?: existing.email,
                    photoUrl = existing.photoUrl ?: user.photoUrl
                )
            }
            flow.value = synced
            return Result.success(synced)
        }

        override fun observeUserProfile(userId: String): Flow<FirestoreUserProfile?> = flow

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
            val current = flow.value ?: return Result.failure(IllegalStateException("Missing profile"))
            val safeHandle = if (handle.startsWith("@")) handle else "@$handle"
            flow.value = current.copy(
                displayName = displayName,
                handle = safeHandle,
                bio = bio,
                city = city,
                primaryDiscipline = primaryDiscipline.name,
                profileBannerTagline = profileBannerTagline,
                creativeInterests = creativeInterests
            )
            return Result.success(Unit)
        }

        override suspend fun updateNotificationPreferences(
            userId: String,
            preferences: NotificationPreferences
        ): Result<Unit> {
            val current = flow.value ?: return Result.failure(IllegalStateException("Missing profile"))
            flow.value = current.copy(
                notificationPreferences = FirestoreNotificationPreferences.fromDomain(preferences)
            )
            return Result.success(Unit)
        }
    }
}
