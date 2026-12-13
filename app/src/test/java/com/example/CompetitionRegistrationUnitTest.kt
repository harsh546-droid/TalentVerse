package com.example

import com.example.data.model.CompetitionStatus
import com.example.data.model.RegistrationRequest
import com.example.data.model.RegistrationStatus
import com.example.data.model.RegistrationSubmitResult
import com.example.data.registration.InMemoryRegistrationStore
import com.example.data.registration.RegistrationValidator
import com.example.data.repository.SampleTalentVerseRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompetitionRegistrationUnitTest {

    @Test
    fun `form validation enforces required fields, valid email, valid phone, and rules acceptance`() {
        val emptyErrors = RegistrationValidator.validateForm(
            RegistrationRequest(
                competitionId = "comp_draw_gold",
                participantName = "",
                emailAddress = "",
                phoneNumber = "",
                rulesAccepted = false
            )
        )
        assertTrue(emptyErrors.hasErrors)
        assertNotNull(emptyErrors.participantNameError)
        assertNotNull(emptyErrors.emailError)
        assertNotNull(emptyErrors.phoneError)
        assertNotNull(emptyErrors.rulesError)

        val formatErrors = RegistrationValidator.validateForm(
            RegistrationRequest(
                competitionId = "comp_draw_gold",
                participantName = "A",
                emailAddress = "invalid-email@",
                phoneNumber = "123",
                rulesAccepted = true
            )
        )
        assertTrue(formatErrors.hasErrors)
        assertNotNull(formatErrors.participantNameError)
        assertNotNull(formatErrors.emailError)
        assertNotNull(formatErrors.phoneError)
        assertNull(formatErrors.rulesError)

        val valid = RegistrationValidator.validateForm(
            RegistrationRequest(
                competitionId = "comp_draw_gold",
                participantName = "Priya Sharma",
                emailAddress = "priya.sharma@example.com",
                phoneNumber = "+91 98765 43210",
                rulesAccepted = true
            )
        )
        assertFalse(valid.hasErrors)
    }

    @Test
    fun `free registration succeeds, persists locally, decrements slot, and prevents duplicates`() = runTest {
        val store = InMemoryRegistrationStore()
        val fixedNow = 1_797_050_000_000L
        val repo = SampleTalentVerseRepository(
            initialCompetitions = SampleTalentVerseRepository.seedCompetitions(fixedNow),
            registrationStore = store,
            clockMillis = { fixedNow }
        )

        val beforeSlots = repo.competitions.first().first { it.id == "comp_draw_gold" }.availableSlots
        assertEquals(42, beforeSlots)

        val result = repo.registerForCompetition(
            RegistrationRequest(
                competitionId = "comp_draw_gold",
                participantName = "Priya Sharma",
                emailAddress = "priya@example.com",
                phoneNumber = "+1 555 234 5678",
                rulesAccepted = true
            )
        )
        assertTrue(result is RegistrationSubmitResult.Success)
        val reg = (result as RegistrationSubmitResult.Success).registration
        assertEquals("Chromatic Horizons Art Showcase", reg.competitionName)
        assertEquals("Priya Sharma", reg.participantName)
        assertEquals("Light Emerging From Shadow", reg.competitionTopic)
        assertEquals(RegistrationStatus.CONFIRMED, reg.status)
        assertTrue(reg.registrationId.startsWith("TV-2026-"))

        // Slot decremented by 1
        val afterSlots = repo.competitions.first().first { it.id == "comp_draw_gold" }.availableSlots
        assertEquals(41, afterSlots)

        // Duplicate registration attempt must be blocked without deducting slots
        val duplicate = repo.registerForCompetition(
            RegistrationRequest(
                competitionId = "comp_draw_gold",
                participantName = "Priya Sharma",
                emailAddress = "priya@example.com",
                phoneNumber = "+1 555 234 5678",
                rulesAccepted = true
            )
        )
        assertTrue(duplicate is RegistrationSubmitResult.DuplicateRegistration)
        assertEquals(reg.registrationId, (duplicate as RegistrationSubmitResult.DuplicateRegistration).existing.registrationId)
        assertEquals(41, repo.competitions.first().first { it.id == "comp_draw_gold" }.availableSlots)

        // Re-creating repository with the same store preserves the registration and decremented slot count
        val refreshedRepo = SampleTalentVerseRepository(
            initialCompetitions = SampleTalentVerseRepository.seedCompetitions(fixedNow),
            registrationStore = store,
            clockMillis = { fixedNow }
        )
        val persistedRegs = refreshedRepo.registrations.first()
        assertTrue(persistedRegs.any { it.registrationId == reg.registrationId })
        assertEquals(41, refreshedRepo.competitions.first().first { it.id == "comp_draw_gold" }.availableSlots)
    }

    @Test
    fun `voiceover competition is free to join and confirms registration immediately`() = runTest {
        val store = InMemoryRegistrationStore()
        val fixedNow = 1_797_050_000_000L
        val repo = SampleTalentVerseRepository(
            initialCompetitions = SampleTalentVerseRepository.seedCompetitions(fixedNow),
            registrationStore = store,
            clockMillis = { fixedNow }
        )
        val initialRegCount = repo.registrations.first().size
        val initialSlots = repo.competitions.first().first { it.id == "comp_voice_echoes" }.availableSlots

        val result = repo.registerForCompetition(
            RegistrationRequest(
                competitionId = "comp_voice_echoes",
                participantName = "Rohan Verma",
                emailAddress = "rohan@example.com",
                phoneNumber = "+1 555 888 9999",
                rulesAccepted = true
            )
        )

        assertTrue(result is RegistrationSubmitResult.Success)
        assertEquals(initialRegCount + 1, repo.registrations.first().size)
        assertEquals(initialSlots - 1, repo.competitions.first().first { it.id == "comp_voice_echoes" }.availableSlots)
    }

    @Test
    fun `registration rejects expired deadline and zero available slots`() = runTest {
        val now = 1_797_050_000_000L
        val base = SampleTalentVerseRepository.seedCompetitions(now).first { it.id == "comp_draw_gold" }

        // Expired deadline even while status says REGISTRATION_OPEN
        val expiredComp = base.copy(
            id = "comp_expired_test",
            registrationDeadlineEpochMillis = now - 60_000L
        )
        val expiredRepo = SampleTalentVerseRepository(
            initialCompetitions = listOf(expiredComp),
            clockMillis = { now }
        )
        val expiredResult = expiredRepo.registerForCompetition(
            RegistrationRequest(
                competitionId = "comp_expired_test",
                participantName = "Maya Lin",
                emailAddress = "maya@example.com",
                phoneNumber = "5551234567",
                rulesAccepted = true
            )
        )
        assertTrue(expiredResult is RegistrationSubmitResult.RegistrationUnavailable)

        // Zero available slots
        val fullComp = base.copy(
            id = "comp_full_test",
            availableSlots = 0,
            status = CompetitionStatus.SLOTS_FULL
        )
        val fullRepo = SampleTalentVerseRepository(
            initialCompetitions = listOf(fullComp),
            clockMillis = { now }
        )
        val fullResult = fullRepo.registerForCompetition(
            RegistrationRequest(
                competitionId = "comp_full_test",
                participantName = "Maya Lin",
                emailAddress = "maya@example.com",
                phoneNumber = "5551234567",
                rulesAccepted = true
            )
        )
        assertTrue(fullResult is RegistrationSubmitResult.RegistrationUnavailable)
    }
}
