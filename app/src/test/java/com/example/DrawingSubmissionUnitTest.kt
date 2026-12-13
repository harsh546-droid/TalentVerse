package com.example

import com.example.data.model.DrawingSubmissionRequest
import com.example.data.model.DrawingSubmissionResult
import com.example.data.model.RegistrationRequest
import com.example.data.model.RegistrationSubmitResult
import com.example.data.model.SelectedArtworkFile
import com.example.data.model.SubmissionAccessStatus
import com.example.data.model.SubmissionStatus
import com.example.data.registration.InMemoryRegistrationStore
import com.example.data.repository.SampleTalentVerseRepository
import com.example.data.submission.DrawingSubmissionValidator
import com.example.data.submission.InMemorySubmissionStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawingSubmissionUnitTest {

    private val validPngArtwork = SelectedArtworkFile(
        sourceUri = "file:///tmp/twilight_canvas.png",
        fileName = "twilight_canvas.png",
        mimeType = "image/png",
        fileSizeBytes = 512_000L
    )

    private val validJpgArtwork = SelectedArtworkFile(
        sourceUri = "file:///tmp/twilight_canvas.jpg",
        fileName = "twilight_canvas.jpg",
        mimeType = "image/jpeg",
        fileSizeBytes = 780_000L
    )

    private val validJpegArtwork = SelectedArtworkFile(
        sourceUri = "file:///tmp/twilight_canvas.jpeg",
        fileName = "twilight_canvas.jpeg",
        mimeType = "image/jpeg",
        fileSizeBytes = 640_000L
    )

    @Test
    fun `file validator accepts JPG, JPEG, and PNG and rejects unsupported formats, empty, and oversized files`() {
        assertNull(DrawingSubmissionValidator.validateArtworkFile(validPngArtwork))
        assertNull(DrawingSubmissionValidator.validateArtworkFile(validJpgArtwork))
        assertNull(DrawingSubmissionValidator.validateArtworkFile(validJpegArtwork))

        val webpError = DrawingSubmissionValidator.validateArtworkFile(
            SelectedArtworkFile("file:///tmp/art.webp", "art.webp", "image/webp", 200_000L)
        )
        assertNotNull(webpError)
        assertTrue(webpError!!.contains("JPG, JPEG, and PNG"))

        val pdfError = DrawingSubmissionValidator.validateArtworkFile(
            SelectedArtworkFile("file:///tmp/sketch.pdf", "sketch.pdf", "application/pdf", 200_000L)
        )
        assertNotNull(pdfError)

        val emptyError = DrawingSubmissionValidator.validateArtworkFile(
            validPngArtwork.copy(fileSizeBytes = 0L)
        )
        assertNotNull(emptyError)

        val oversizedError = DrawingSubmissionValidator.validateArtworkFile(
            validPngArtwork.copy(fileSizeBytes = DrawingSubmissionValidator.MAX_ARTWORK_FILE_BYTES + 1L)
        )
        assertNotNull(oversizedError)
    }

    @Test
    fun `form validator requires artwork title, description, and valid artwork file`() {
        val emptyErrors = DrawingSubmissionValidator.validateForm(
            artworkTitle = "  ",
            artworkDescription = "Too short",
            artworkFile = null
        )
        assertTrue(emptyErrors.hasErrors)
        assertNotNull(emptyErrors.titleError)
        assertNotNull(emptyErrors.descriptionError)
        assertNotNull(emptyErrors.artworkError)

        val validErrors = DrawingSubmissionValidator.validateForm(
            artworkTitle = "Twilight Horizon Study",
            artworkDescription = "Layered watercolor and gouache capturing dusk glow across quiet rooftops.",
            artworkFile = validPngArtwork
        )
        assertTrue(!validErrors.hasErrors)
    }

    @Test
    fun `unregistered artist cannot submit artwork to drawing competition`() = runTest {
        val repo = SampleTalentVerseRepository(
            registrationStore = InMemoryRegistrationStore(),
            submissionStore = InMemorySubmissionStore()
        )

        val result = repo.submitDrawingArtwork(
            DrawingSubmissionRequest(
                competitionId = "comp_draw_gold",
                artworkTitle = "Lantern Glow in Twilight",
                artworkDescription = "Oil on canvas inspired by evening reflections emerging from shadow.",
                artworkFile = validPngArtwork
            )
        )

        assertTrue(result is DrawingSubmissionResult.AccessDenied)
        val denied = result as DrawingSubmissionResult.AccessDenied
        assertTrue(denied.accessStatus is SubmissionAccessStatus.NotRegistered)
    }

    @Test
    fun `registered artist cannot submit after submission deadline has passed`() = runTest {
        val baseNow = 1_800_000_000_000L
        var currentNow = baseNow
        val competitions = SampleTalentVerseRepository.seedCompetitions(nowMillis = baseNow)
        val repo = SampleTalentVerseRepository(
            initialCompetitions = competitions,
            registrationStore = InMemoryRegistrationStore(),
            submissionStore = InMemorySubmissionStore(),
            clockMillis = { currentNow }
        )

        val regResult = repo.registerForCompetition(
            RegistrationRequest(
                competitionId = "comp_draw_gold",
                participantName = "Ananya Rao",
                emailAddress = "ananya@example.com",
                phoneNumber = "+91 98765 43210",
                rulesAccepted = true
            )
        )
        assertTrue(regResult is RegistrationSubmitResult.Success)

        // Advance clock past the 6-day submission deadline
        currentNow = baseNow + (8L * 24L * 60L * 60L * 1000L)

        val subResult = repo.submitDrawingArtwork(
            DrawingSubmissionRequest(
                competitionId = "comp_draw_gold",
                artworkTitle = "Late Twilight Study",
                artworkDescription = "Charcoal and acrylic contrast study submitted after the cutoff.",
                artworkFile = validJpgArtwork
            )
        )

        assertTrue(subResult is DrawingSubmissionResult.AccessDenied)
        val denied = subResult as DrawingSubmissionResult.AccessDenied
        assertTrue(denied.accessStatus is SubmissionAccessStatus.DeadlinePassed)
    }

    @Test
    fun `registered artist submits artwork successfully with Pending Review status and duplicate submission is blocked`() = runTest {
        val submissionStore = InMemorySubmissionStore()
        val repo = SampleTalentVerseRepository(
            registrationStore = InMemoryRegistrationStore(),
            submissionStore = submissionStore
        )

        val regResult = repo.registerForCompetition(
            RegistrationRequest(
                competitionId = "comp_draw_gold",
                participantName = "Ananya Rao",
                emailAddress = "ananya@example.com",
                phoneNumber = "+91 98765 43210",
                rulesAccepted = true
            )
        )
        assertTrue(regResult is RegistrationSubmitResult.Success)

        val firstResult = repo.submitDrawingArtwork(
            DrawingSubmissionRequest(
                competitionId = "comp_draw_gold",
                artworkTitle = "Luminous Dusk Canvas",
                artworkDescription = "Mixed media painting exploring warm lantern light emerging from indigo shadow.",
                artworkFile = validPngArtwork
            )
        )

        assertTrue(firstResult is DrawingSubmissionResult.Success)
        val created = (firstResult as DrawingSubmissionResult.Success).submission
        assertTrue(created.submissionId.startsWith("TV-SUB-2026-"))
        assertEquals(SubmissionStatus.PENDING_REVIEW, created.status)
        assertEquals("Pending Review", created.statusLabel)
        assertEquals("Chromatic Horizons Art Showcase", created.competitionTitle)
        assertEquals("Light Emerging From Shadow", created.competitionTopic)
        assertTrue(created.submittedAtLabel.isNotBlank())

        // Persisted in store and emitted in repository flow
        val allSubmissions = repo.submissions.first()
        assertTrue(allSubmissions.any { it.submissionId == created.submissionId })
        assertTrue(submissionStore.loadSubmissions()?.any { it.submissionId == created.submissionId } == true)

        // Second submission for same competition is blocked (duplicate prevention)
        val duplicateResult = repo.submitDrawingArtwork(
            DrawingSubmissionRequest(
                competitionId = "comp_draw_gold",
                artworkTitle = "Duplicate Canvas Attempt",
                artworkDescription = "Attempting to submit a second painting to the same drawing contest.",
                artworkFile = validJpgArtwork
            )
        )
        assertTrue(duplicateResult is DrawingSubmissionResult.AccessDenied)
        val denied = duplicateResult as DrawingSubmissionResult.AccessDenied
        assertTrue(denied.accessStatus is SubmissionAccessStatus.AlreadySubmitted)
    }
}
