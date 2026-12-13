package com.example

import com.example.data.model.CompetitionDetailUiState
import com.example.data.model.CompetitionStatus
import com.example.data.model.CompetitionsLoadState
import com.example.data.model.JoinActionState
import com.example.data.repository.SampleTalentVerseRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompetitionDetailsUnitTest {

    @Test
    fun `every competition is 100 percent free to join with FREE ENTRY label`() {
        val competitions = SampleTalentVerseRepository.seedCompetitions()
        assertTrue(competitions.isNotEmpty())
        competitions.forEach { comp ->
            assertEquals("FREE ENTRY", comp.entryLabel)
            assertFalse(comp.title.contains("$"))
        }
    }

    @Test
    fun `recognition highlights provide non-monetary awards and certificates for every competition`() {
        val competitions = SampleTalentVerseRepository.seedCompetitions()
        competitions.forEach { comp ->
            assertTrue(comp.recognitionHighlight.isNotBlank())
            assertTrue(comp.recognitionHighlights.isNotEmpty())
            assertTrue(comp.recognitionHighlights.all { it.isNotBlank() && !it.contains("$") })
        }
    }

    @Test
    fun `all 9 competition statuses are covered and map to accurate join button states`() {
        val competitions = SampleTalentVerseRepository.seedCompetitions()
        val presentStatuses = competitions.map { it.status }.toSet()

        assertEquals(CompetitionStatus.entries.toSet(), presentStatuses)

        val byStatus = competitions.associateBy { it.status }
        assertEquals(JoinActionState.UPCOMING, byStatus.getValue(CompetitionStatus.UPCOMING).resolveJoinActionState())
        assertEquals(JoinActionState.CAN_JOIN, byStatus.getValue(CompetitionStatus.REGISTRATION_OPEN).resolveJoinActionState())
        assertEquals(JoinActionState.SLOTS_FULL, byStatus.getValue(CompetitionStatus.SLOTS_FULL).resolveJoinActionState())
        assertEquals(JoinActionState.REGISTRATION_CLOSED, byStatus.getValue(CompetitionStatus.REGISTRATION_CLOSED).resolveJoinActionState())
        assertEquals(JoinActionState.SUBMISSION_OPEN, byStatus.getValue(CompetitionStatus.SUBMISSION_OPEN).resolveJoinActionState())
        assertEquals(JoinActionState.SUBMISSION_CLOSED, byStatus.getValue(CompetitionStatus.SUBMISSION_CLOSED).resolveJoinActionState())
        assertEquals(JoinActionState.UNDER_EVALUATION, byStatus.getValue(CompetitionStatus.UNDER_EVALUATION).resolveJoinActionState())
        assertEquals(JoinActionState.RESULTS_ANNOUNCED, byStatus.getValue(CompetitionStatus.RESULTS_ANNOUNCED).resolveJoinActionState())
        assertEquals(JoinActionState.COMPLETED, byStatus.getValue(CompetitionStatus.COMPLETED).resolveJoinActionState())

        // Verify open competition with zero available slots resolves to SLOTS_FULL
        val zeroSlotOpen = byStatus.getValue(CompetitionStatus.REGISTRATION_OPEN).copy(availableSlots = 0)
        assertEquals(CompetitionStatus.SLOTS_FULL, zeroSlotOpen.effectiveStatus)
        assertEquals(JoinActionState.SLOTS_FULL, zeroSlotOpen.resolveJoinActionState())
    }

    @Test
    fun `observeCompetitionDetail emits loading, error, empty, and success states`() = runTest {
        val loadingRepo = SampleTalentVerseRepository(initialLoadState = CompetitionsLoadState.Loading)
        assertTrue(loadingRepo.observeCompetitionDetail("comp_draw_gold").first() is CompetitionDetailUiState.Loading)

        val errorRepo = SampleTalentVerseRepository(
            initialLoadState = CompetitionsLoadState.Error("Network unavailable")
        )
        val errorState = errorRepo.observeCompetitionDetail("comp_draw_gold").first()
        assertTrue(errorState is CompetitionDetailUiState.Error)
        assertEquals("Network unavailable", (errorState as CompetitionDetailUiState.Error).message)

        val readyRepo = SampleTalentVerseRepository()
        val emptyState = readyRepo.observeCompetitionDetail("non_existent_id").first()
        assertTrue(emptyState is CompetitionDetailUiState.Empty)

        val successState = readyRepo.observeCompetitionDetail("comp_draw_gold").first()
        assertTrue(successState is CompetitionDetailUiState.Success)
        assertEquals("Chromatic Horizons Art Showcase", (successState as CompetitionDetailUiState.Success).competition.title)
    }

    @Test
    fun `submitting free entry decrements available slots dynamically`() = runTest {
        val repo = SampleTalentVerseRepository()
        val before = (repo.observeCompetitionDetail("comp_draw_gold").first() as CompetitionDetailUiState.Success).competition
        val initialAvailable = before.availableSlots

        repo.submitEntry(
            competition = before,
            entryTitle = "Golden Dusk Study",
            creatorNotes = "Acrylic on linen",
            storyText = "",
            attachmentName = "study.png",
            attachmentUri = null
        )

        val after = (repo.observeCompetitionDetail("comp_draw_gold").first() as CompetitionDetailUiState.Success).competition
        assertEquals(initialAvailable - 1, after.availableSlots)
        assertEquals(CompetitionStatus.REGISTRATION_OPEN, after.status)
    }
}
