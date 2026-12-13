package com.example

import com.example.data.model.AudioSubmissionRequest
import com.example.data.model.AudioSubmissionResult
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionRegistration
import com.example.data.model.RegistrationRequest
import com.example.data.model.RegistrationStatus
import com.example.data.model.SelectedAudioFile
import com.example.data.model.SubmissionAccessStatus
import com.example.data.model.SubmissionStatus
import com.example.data.registration.InMemoryRegistrationStore
import com.example.data.repository.SampleTalentVerseRepository
import com.example.data.submission.AudioSubmissionValidator
import com.example.data.submission.InMemorySubmissionStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioSubmissionUnitTest {

    @Test
    fun `audio validator accepts MP3 and WAV exclusively and rejects MP4 MOV and other video or non-audio formats`() {
        val validMp3 = SelectedAudioFile("content://audio/1", "velvet_take.mp3", "audio/mpeg", 1_500_000L, 120_000L)
        val validWav = SelectedAudioFile("content://audio/2", "story_master.wav", "audio/wav", 4_200_000L, 185_000L)
        val validXWav = SelectedAudioFile("content://audio/3", "voiceover_reel.wav", "audio/x-wav", 2_000_000L, 65_000L)

        assertNull(AudioSubmissionValidator.validateAudioFile(validMp3))
        assertNull(AudioSubmissionValidator.validateAudioFile(validWav))
        assertNull(AudioSubmissionValidator.validateAudioFile(validXWav))

        val invalidMp4 = SelectedAudioFile("content://video/1", "singing_video.mp4", "video/mp4", 5_000_000L, 90_000L)
        val invalidMov = SelectedAudioFile("content://video/2", "story_clip.mov", "video/quicktime", 6_000_000L, 90_000L)
        val invalidWebm = SelectedAudioFile("content://video/3", "reel.webm", "video/webm", 2_000_000L, 60_000L)
        val invalidM4a = SelectedAudioFile("content://audio/4", "memo.m4a", "audio/mp4", 900_000L, 60_000L)
        val invalidPdf = SelectedAudioFile("content://doc/5", "script.pdf", "application/pdf", 50_000L, null)
        val emptyFile = SelectedAudioFile("content://audio/6", "empty.mp3", "audio/mpeg", 0L, 0L)
        val oversizedFile = SelectedAudioFile(
            "content://audio/7",
            "huge.wav",
            "audio/wav",
            AudioSubmissionValidator.MAX_AUDIO_FILE_BYTES + 1L,
            300_000L
        )

        val mp4Error = AudioSubmissionValidator.validateAudioFile(invalidMp4)
        val movError = AudioSubmissionValidator.validateAudioFile(invalidMov)
        val webmError = AudioSubmissionValidator.validateAudioFile(invalidWebm)

        assertNotNull(mp4Error)
        assertTrue(mp4Error!!.contains("Video files", ignoreCase = true))
        assertNotNull(movError)
        assertTrue(movError!!.contains("Video files", ignoreCase = true))
        assertNotNull(webmError)
        assertTrue(webmError!!.contains("Video files", ignoreCase = true))

        assertNotNull(AudioSubmissionValidator.validateAudioFile(invalidM4a))
        assertNotNull(AudioSubmissionValidator.validateAudioFile(invalidPdf))
        assertNotNull(AudioSubmissionValidator.validateAudioFile(emptyFile))
        assertNotNull(AudioSubmissionValidator.validateAudioFile(oversizedFile))

        // Picker MIME types must never include video/*, mp4, or mov
        assertTrue(AudioSubmissionValidator.PICKER_MIME_TYPES.none { it.startsWith("video/") || it.contains("mp4") || it.contains("quicktime") })
    }

    @Test
    fun `form validation enforces required title, description, and MP3 or WAV audio`() {
        val missingAll = AudioSubmissionValidator.validateForm(
            title = "",
            description = "Too short",
            audioFile = null
        )
        assertTrue(missingAll.hasErrors)
        assertNotNull(missingAll.titleError)
        assertNotNull(missingAll.descriptionError)
        assertNotNull(missingAll.audioError)

        val valid = AudioSubmissionValidator.validateForm(
            title = "Amber Echoes (Unplugged)",
            description = "Live acoustic vocal recording performed in one take with nylon string guitar.",
            audioFile = SelectedAudioFile("file:///tmp/take.mp3", "take.mp3", "audio/mpeg", 2_048_000L, 145_000L)
        )
        assertTrue(!valid.hasErrors)
    }

    @Test
    fun `singing, storytelling, and voiceover enforce registration, persist locally with Pending Review, and block duplicates`() = runBlocking {
        val baseNow = 1_800_000_000_000L
        val regStore = InMemoryRegistrationStore()
        val subStore = InMemorySubmissionStore()
        val repo = SampleTalentVerseRepository(
            initialCompetitions = SampleTalentVerseRepository.seedCompetitions(nowMillis = baseNow),
            registrationStore = regStore,
            submissionStore = subStore,
            clockMillis = { baseNow }
        )

        val targets = listOf(
            Triple("comp_sing_velvet", CompetitionCategory.SINGING, SelectedAudioFile("file:///tmp/vocal.mp3", "vocal.mp3", "audio/mpeg", 1_800_000L, 132_000L)),
            Triple("comp_story_constellation", CompetitionCategory.STORYTELLING, SelectedAudioFile("file:///tmp/story.wav", "story.wav", "audio/wav", 3_100_000L, 195_000L)),
            Triple("comp_voice_booth_open", CompetitionCategory.VOICEOVER, SelectedAudioFile("file:///tmp/voice.wav", "voice.wav", "audio/x-wav", 2_200_000L, 74_000L))
        )

        for ((compId, expectedCategory, audioFile) in targets) {
            // 1. Unregistered participant must be denied
            val unregisteredResult = repo.submitAudioEntry(
                AudioSubmissionRequest(
                    competitionId = compId,
                    title = "Valid Entry Title",
                    description = "A rich description explaining the performance and artistic intent.",
                    audioFile = audioFile
                )
            )
            assertTrue(unregisteredResult is AudioSubmissionResult.AccessDenied)
            assertTrue((unregisteredResult as AudioSubmissionResult.AccessDenied).accessStatus is SubmissionAccessStatus.NotRegistered)

            // 2. Register for competition
            repo.registerForCompetition(
                RegistrationRequest(
                    competitionId = compId,
                    participantName = "Meera Das",
                    emailAddress = "meera.das@example.com",
                    phoneNumber = "+91 98111 44556",
                    rulesAccepted = true
                )
            )

            // 3. Submit valid MP3/WAV entry
            val successResult = repo.submitAudioEntry(
                AudioSubmissionRequest(
                    competitionId = compId,
                    title = "Showcase $expectedCategory",
                    description = "Original audio performance crafted specifically for this TalentVerse category.",
                    audioFile = audioFile
                )
            )
            assertTrue("Expected success for $compId", successResult is AudioSubmissionResult.Success)
            val saved = (successResult as AudioSubmissionResult.Success).submission
            assertEquals(expectedCategory, saved.category)
            assertTrue(saved.submissionId.startsWith("TV-SUB-2026-"))
            assertEquals(SubmissionStatus.PENDING_REVIEW, saved.status)
            assertEquals("Pending Review", saved.statusLabel)
            assertEquals(audioFile.durationMillis, saved.durationMillis)
            assertNotNull(saved.playableAudioSource)

            // 4. Duplicate submission must be prevented
            val dupResult = repo.submitAudioEntry(
                AudioSubmissionRequest(
                    competitionId = compId,
                    title = "Duplicate Attempt",
                    description = "Trying to submit a second time for the same competition.",
                    audioFile = audioFile
                )
            )
            assertTrue(dupResult is AudioSubmissionResult.AccessDenied)
            assertTrue((dupResult as AudioSubmissionResult.AccessDenied).accessStatus is SubmissionAccessStatus.AlreadySubmitted)
        }

        // Verify persistence across repository reload
        val reloaded = SampleTalentVerseRepository(
            initialCompetitions = SampleTalentVerseRepository.seedCompetitions(nowMillis = baseNow),
            registrationStore = regStore,
            submissionStore = subStore,
            clockMillis = { baseNow }
        )
        val persisted = reloaded.submissions.first()
        assertTrue(persisted.any { it.competitionId == "comp_sing_velvet" && it.status == SubmissionStatus.PENDING_REVIEW })
        assertTrue(persisted.any { it.competitionId == "comp_story_constellation" && it.status == SubmissionStatus.PENDING_REVIEW })
        assertTrue(persisted.any { it.competitionId == "comp_voice_booth_open" && it.status == SubmissionStatus.PENDING_REVIEW })
    }

    @Test
    fun `past deadline blocks audio submission even for registered participants`() = runBlocking {
        val baseNow = 1_800_000_000_000L
        val regStore = InMemoryRegistrationStore().apply {
            saveRegistrations(
                listOf(
                    CompetitionRegistration(
                        registrationId = "TV-2026-VO99",
                        competitionId = "comp_voice_sub_closed",
                        competitionName = "Broadcast Documentary Voice Cup",
                        competitionCategory = CompetitionCategory.VOICEOVER,
                        competitionTopic = "Voices of Ancient Trade Routes",
                        participantName = "Aarav Sen",
                        emailAddress = "aarav@example.com",
                        phoneNumber = "+91 98450 22109",
                        registrationDateLabel = "Dec 4, 2026",
                        registeredAtEpochMillis = baseNow - 7L * 86_400_000L,
                        submissionDeadline = "Dec 9, 2026 (Closed)",
                        status = RegistrationStatus.CONFIRMED,
                        rulesAccepted = true
                    )
                )
            )
        }
        val repo = SampleTalentVerseRepository(
            initialCompetitions = SampleTalentVerseRepository.seedCompetitions(nowMillis = baseNow),
            registrationStore = regStore,
            submissionStore = InMemorySubmissionStore(),
            clockMillis = { baseNow }
        )

        val result = repo.submitAudioEntry(
            AudioSubmissionRequest(
                competitionId = "comp_voice_sub_closed",
                title = "Late Voiceover",
                description = "Attempting to upload after the submission window closed.",
                audioFile = SelectedAudioFile("file:///tmp/late.wav", "late.wav", "audio/wav", 1_000_000L, 60_000L)
            )
        )
        assertTrue(result is AudioSubmissionResult.AccessDenied)
        assertTrue((result as AudioSubmissionResult.AccessDenied).accessStatus is SubmissionAccessStatus.DeadlinePassed)
    }
}
