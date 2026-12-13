package com.example

import com.example.data.admin.AdminCompetitionValidator
import com.example.data.admin.DevelopmentAdminAccessProvider
import com.example.data.admin.InMemoryCompetitionStore
import com.example.data.model.AdminActionResult
import com.example.data.model.AdminCompetitionDraft
import com.example.data.model.AdminCompetitionSaveResult
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionStatus
import com.example.data.model.RegistrationRequest
import com.example.data.model.RegistrationSubmitResult
import com.example.data.model.SubmissionStatus
import com.example.data.repository.SampleTalentVerseRepository
import com.example.data.submission.InMemorySubmissionStore
import com.example.viewmodel.TalentVerseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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

@OptIn(ExperimentalCoroutinesApi::class)
class AdminDashboardUnitTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val dayMs = 24L * 60L * 60L * 1000L

    private fun validDraft(
        title: String = "Autumn Sketch Open",
        maxSlots: String = "80",
        isPublished: Boolean = true,
        recognitionHighlight: String = "Official Digital Certificate & Winners Gallery Spotlight"
    ): AdminCompetitionDraft {
        val now = System.currentTimeMillis()
        val regEpoch = now + 7L * dayMs
        val subEpoch = now + 14L * dayMs
        return AdminCompetitionDraft(
            title = title,
            category = CompetitionCategory.DRAWING,
            description = "An expressive seasonal illustration showcase celebrating atmospheric ink and color.",
            topic = "Rainy Evening Skylines",
            maxSlotsInput = maxSlots,
            registrationDeadline = AdminCompetitionValidator.formatDeadlineLabel(regEpoch),
            submissionDeadline = AdminCompetitionValidator.formatDeadlineLabel(subEpoch),
            registrationDeadlineEpochMillis = regEpoch,
            submissionDeadlineEpochMillis = subEpoch,
            rules = listOf(
                "Original artwork only.",
                "Export in JPG or PNG up to 15 MB."
            ),
            recognitionHighlight = recognitionHighlight,
            status = CompetitionStatus.REGISTRATION_OPEN,
            isPublished = isPublished
        )
    }

    @Test
    fun validatorRejectsMissingRequiredFieldsOnPublish() {
        val emptyDraft = AdminCompetitionDraft(
            title = "",
            description = "",
            topic = "",
            maxSlotsInput = "0",
            registrationDeadline = "",
            submissionDeadline = "",
            rules = listOf(""),
            isPublished = true
        )
        val errors = AdminCompetitionValidator.validateDraft(emptyDraft, occupiedSlots = 0, requirePublishChecks = true)
        assertTrue(errors.hasErrors)
        assertNotNull(errors.titleError)
        assertNotNull(errors.descriptionError)
        assertNotNull(errors.topicError)
        assertNotNull(errors.maxSlotsError)
        assertNotNull(errors.registrationDeadlineError)
        assertNotNull(errors.submissionDeadlineError)
        assertNotNull(errors.rulesError)
    }

    @Test
    fun validatorRejectsMaxSlotsLessThanOccupiedAndInvertedDeadlines() {
        val now = System.currentTimeMillis()
        val draft = validDraft(maxSlots = "5").copy(
            registrationDeadlineEpochMillis = now + 10L * dayMs,
            submissionDeadlineEpochMillis = now + 5L * dayMs
        )
        val errors = AdminCompetitionValidator.validateDraft(draft, occupiedSlots = 12, requirePublishChecks = true)
        assertNotNull(errors.maxSlotsError)
        assertNotNull(errors.submissionDeadlineError)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun draftCompetitionIsHiddenFromExploreAndCanBeDeletedWhilePublishedCannotBeDeleted() = runTest {
        val compStore = InMemoryCompetitionStore()
        val repo = SampleTalentVerseRepository(
            submissionStore = InMemorySubmissionStore(),
            competitionStore = compStore
        )
        val vm = TalentVerseViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        // Create a Draft competition
        val draftResult = vm.saveAdminCompetition(
            validDraft(title = "Internal Voiceover Draft", isPublished = false)
                .copy(category = CompetitionCategory.VOICEOVER)
        )
        assertTrue(draftResult is AdminCompetitionSaveResult.Success)
        val createdDraft = (draftResult as AdminCompetitionSaveResult.Success).competition
        assertFalse(createdDraft.isPublished)

        // Draft appears in admin competitions list, NOT in published / Explore list
        assertTrue(vm.uiState.value.competitions.any { it.id == createdDraft.id })
        assertFalse(vm.uiState.value.publishedCompetitions.any { it.id == createdDraft.id })
        assertFalse(vm.uiState.value.filteredExploreCompetitions.any { it.id == createdDraft.id })

        // Deleting a draft succeeds
        val deleteDraftResult = vm.deleteDraftCompetition(createdDraft.id)
        assertTrue(deleteDraftResult is AdminActionResult.Success)
        assertFalse(vm.uiState.value.competitions.any { it.id == createdDraft.id })

        // Deleting a published competition is blocked
        val seededPublished = vm.uiState.value.publishedCompetitions.first()
        val deletePublishedResult = vm.deleteDraftCompetition(seededPublished.id)
        assertTrue(deletePublishedResult is AdminActionResult.Error)
        assertTrue(vm.uiState.value.competitions.any { it.id == seededPublished.id })
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun publishedAdminFreeCompetitionPersistsRecognitionAndSyncsEditsEverywhere() = runTest {
        val compStore = InMemoryCompetitionStore()
        val subStore = InMemorySubmissionStore()
        val repo = SampleTalentVerseRepository(
            submissionStore = subStore,
            competitionStore = compStore
        )
        val vm = TalentVerseViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        // Create a published free competition with custom recognition highlight
        val saveRes = vm.saveAdminCompetition(
            validDraft(
                title = "Midnight Watercolor Cup",
                maxSlots = "50",
                isPublished = true,
                recognitionHighlight = "Verified Illustrator Certificate & Home Spotlight"
            )
        )
        assertTrue(saveRes is AdminCompetitionSaveResult.Success)
        val created = (saveRes as AdminCompetitionSaveResult.Success).competition
        assertEquals("FREE ENTRY", created.entryLabel)
        assertEquals("Verified Illustrator Certificate & Home Spotlight", created.recognitionHighlight)
        assertTrue(vm.uiState.value.publishedCompetitions.any { it.id == created.id })

        // Participant registers freely
        val regRes = vm.registerForCompetition(
            RegistrationRequest(
                competitionId = created.id,
                participantName = "Maya Lin",
                emailAddress = "maya@example.com",
                phoneNumber = "555-0199",
                rulesAccepted = true
            )
        )
        assertTrue(regRes is RegistrationSubmitResult.Success)

        // Admin edits the title, updates maxSlots to 60 and recognition highlight
        val editDraft = AdminCompetitionValidator.toDraft(created).copy(
            title = "Midnight Watercolor Cup — Community Edition",
            maxSlotsInput = "60",
            recognitionHighlight = "Gold Laureate Certificate & Featured Gallery Profile"
        )
        val editRes = vm.saveAdminCompetition(editDraft)
        assertTrue(editRes is AdminCompetitionSaveResult.Success)
        val updated = (editRes as AdminCompetitionSaveResult.Success).competition

        assertEquals("Midnight Watercolor Cup — Community Edition", updated.title)
        assertEquals("FREE ENTRY", updated.entryLabel)
        assertEquals(60, updated.totalSlots)
        assertEquals(59, updated.availableSlots) // 1 occupied slot preserved
        assertEquals("Gold Laureate Certificate & Featured Gallery Profile", updated.recognitionHighlight)

        // Synced registration reflects updated competition title
        val syncedReg = vm.uiState.value.registrationFor(created.id)
        assertNotNull(syncedReg)
        assertEquals("Midnight Watercolor Cup — Community Edition", syncedReg?.competitionName)

        // Reloading repository from same local store preserves admin-created competition
        val reloadedRepo = SampleTalentVerseRepository(
            submissionStore = subStore,
            competitionStore = compStore
        )
        val reloadedComp = reloadedRepo.competitions.first().firstOrNull { it.id == created.id }
        assertNotNull(reloadedComp)
        assertEquals("Midnight Watercolor Cup — Community Edition", reloadedComp?.title)
        assertEquals("Gold Laureate Certificate & Featured Gallery Profile", reloadedComp?.recognitionHighlight)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun adminSubmissionReviewHandlesApproveRejectWithReasonAndPending() = runTest {
        val repo = SampleTalentVerseRepository(
            submissionStore = InMemorySubmissionStore(),
            competitionStore = InMemoryCompetitionStore()
        )
        val vm = TalentVerseViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        val targetSub = vm.uiState.value.submissions.first()

        // Reject without reason fails
        val blankReject = vm.reviewSubmission(targetSub.id, SubmissionStatus.REJECTED, "   ")
        assertTrue(blankReject is AdminActionResult.Error)

        // Reject with reason succeeds and persists rejectionReason
        val validReject = vm.reviewSubmission(
            targetSub.id,
            SubmissionStatus.REJECTED,
            "Audio clipping detected in chorus."
        )
        assertTrue(validReject is AdminActionResult.Success)
        val afterReject = vm.uiState.value.submissions.first { it.id == targetSub.id }
        assertEquals(SubmissionStatus.REJECTED, afterReject.status)
        assertEquals("Audio clipping detected in chorus.", afterReject.rejectionReason)
        assertNotNull(afterReject.reviewedAtLabel)

        // Approve clears rejection reason
        val approveRes = vm.reviewSubmission(targetSub.id, SubmissionStatus.APPROVED, null)
        assertTrue(approveRes is AdminActionResult.Success)
        val afterApprove = vm.uiState.value.submissions.first { it.id == targetSub.id }
        assertEquals(SubmissionStatus.APPROVED, afterApprove.status)
        assertNull(afterApprove.rejectionReason)

        // Reset to pending works
        val pendingRes = vm.reviewSubmission(targetSub.id, SubmissionStatus.PENDING_REVIEW, null)
        assertTrue(pendingRes is AdminActionResult.Success)
        val afterPending = vm.uiState.value.submissions.first { it.id == targetSub.id }
        assertEquals(SubmissionStatus.PENDING_REVIEW, afterPending.status)
    }

    @Test
    fun adminAccessDescriptorClearlyMarksDevelopmentOnlyPrototype() {
        val provider = DevelopmentAdminAccessProvider()
        val descriptor = provider.currentAccess()
        assertTrue(descriptor.isDevelopmentPrototype)
        assertEquals("DEVELOPMENT ONLY", descriptor.badgeLabel)
        assertTrue(provider.canAccessAdminDashboard())
        assertTrue(descriptor.securityNotice.contains("Firebase Authentication", ignoreCase = true))
    }
}
