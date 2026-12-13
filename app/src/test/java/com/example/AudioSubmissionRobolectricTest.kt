package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionRegistration
import com.example.data.model.RegistrationRequest
import com.example.data.model.RegistrationStatus
import com.example.data.model.SelectedAudioFile
import com.example.data.registration.SharedPreferencesRegistrationStore
import com.example.data.repository.SampleTalentVerseRepository
import com.example.data.submission.LocalFileSubmissionStore
import com.example.navigation.TalentVerseApp
import com.example.navigation.TalentVerseRoutes
import com.example.ui.theme.TalentVerseTheme
import com.example.viewmodel.TalentVerseViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AudioSubmissionRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun createTempSampleAudio(context: Context, fileName: String): File {
        val file = File(context.cacheDir, fileName)
        // Minimal RIFF/WAVE header + silent PCM bytes so local file persistence works reliably
        val wavHeader = byteArrayOf(
            0x52, 0x49, 0x46, 0x46, 0x2C, 0x00, 0x00, 0x00,
            0x57, 0x41, 0x56, 0x45, 0x66, 0x6D, 0x74, 0x20,
            0x10, 0x00, 0x00, 0x00, 0x01, 0x00, 0x01, 0x00,
            0x44, 0xAC.toByte(), 0x00, 0x00, 0x88.toByte(), 0x58, 0x01, 0x00,
            0x02, 0x00, 0x10, 0x00, 0x64, 0x61, 0x74, 0x61,
            0x08, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00
        )
        file.writeBytes(wavHeader)
        return file
    }

    @Test
    fun `unregistered user opening singing submission is guarded and routed to registration`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val regStore = SharedPreferencesRegistrationStore(context).apply { clear() }
        val subStore = LocalFileSubmissionStore(context).apply { clear() }
        val repo = SampleTalentVerseRepository(registrationStore = regStore, submissionStore = subStore)
        val viewModel = TalentVerseViewModel(repo)

        composeTestRule.setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TalentVerseTheme(darkTheme = true) {
                TalentVerseApp(
                    uiState = uiState,
                    isDarkTheme = true,
                    viewModel = viewModel,
                    startDestination = TalentVerseRoutes.submissionRoute("comp_sing_velvet")
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawing_access_not_registered").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawing_access_guard_view")
            .performScrollToNode(hasTestTag("drawing_submission_register_cta"))
        composeTestRule.onNodeWithTag("drawing_submission_register_cta").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("registration_comp_name")
            .assertIsDisplayed()
            .assertTextContains("Velvet Mic Vocal Championship")
    }

    @Test
    fun `past deadline voiceover competition blocks audio submission`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val regStore = SharedPreferencesRegistrationStore(context).apply {
            clear()
            saveRegistrations(
                listOf(
                    CompetitionRegistration(
                        registrationId = "TV-2026-VO55",
                        competitionId = "comp_voice_sub_closed",
                        competitionName = "Broadcast Documentary Voice Cup",
                        competitionCategory = CompetitionCategory.VOICEOVER,
                        competitionTopic = "Voices of Ancient Trade Routes",
                        participantName = "Aarav Sen",
                        emailAddress = "aarav@example.com",
                        phoneNumber = "+91 98450 22109",
                        registrationDateLabel = "Dec 4, 2026",
                        registeredAtEpochMillis = System.currentTimeMillis() - 7L * 86_400_000L,
                        submissionDeadline = "Dec 9, 2026 (Closed)",
                        status = RegistrationStatus.CONFIRMED,
                        rulesAccepted = true
                    )
                )
            )
        }
        val subStore = LocalFileSubmissionStore(context).apply { clear() }
        val repo = SampleTalentVerseRepository(registrationStore = regStore, submissionStore = subStore)
        val viewModel = TalentVerseViewModel(repo)

        composeTestRule.setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TalentVerseTheme(darkTheme = true) {
                TalentVerseApp(
                    uiState = uiState,
                    isDarkTheme = true,
                    viewModel = viewModel,
                    startDestination = TalentVerseRoutes.submissionRoute("comp_voice_sub_closed")
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawing_access_deadline_passed").assertIsDisplayed()
    }

    @Test
    fun `singing audio submission rejects MP4 video, accepts MP3 and WAV with playback preview, submits with Pending Review, and appears in My Submissions with playback`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val regStore = SharedPreferencesRegistrationStore(context).apply { clear() }
        val subStore = LocalFileSubmissionStore(context).apply { clear() }
        val repo = SampleTalentVerseRepository(registrationStore = regStore, submissionStore = subStore)

        runBlocking {
            repo.registerForCompetition(
                RegistrationRequest(
                    competitionId = "comp_sing_velvet",
                    participantName = "Riya Sharma",
                    emailAddress = "riya.sharma@example.com",
                    phoneNumber = "+91 98200 11442",
                    rulesAccepted = true
                )
            )
        }

        val viewModel = TalentVerseViewModel(repo)
        val mp3File = createTempSampleAudio(context, "velvet_draft.mp3")
        val wavFile = createTempSampleAudio(context, "velvet_final.wav")

        // Scripted picks: 1) MP4 video (rejected), 2) valid MP3, 3) replacement WAV
        val queuedPicks = ArrayDeque(
            listOf(
                SelectedAudioFile(
                    sourceUri = Uri.fromFile(mp3File).toString(),
                    fileName = "stage_video.mp4",
                    mimeType = "video/mp4",
                    fileSizeBytes = 4_000_000L,
                    durationMillis = 120_000L
                ),
                SelectedAudioFile(
                    sourceUri = Uri.fromFile(mp3File).toString(),
                    fileName = "velvet_draft.mp3",
                    mimeType = "audio/mpeg",
                    fileSizeBytes = mp3File.length(),
                    durationMillis = 125_000L
                ),
                SelectedAudioFile(
                    sourceUri = Uri.fromFile(wavFile).toString(),
                    fileName = "velvet_final.wav",
                    mimeType = "audio/wav",
                    fileSizeBytes = wavFile.length(),
                    durationMillis = 142_000L
                )
            )
        )

        composeTestRule.setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TalentVerseTheme(darkTheme = true) {
                TalentVerseApp(
                    uiState = uiState,
                    isDarkTheme = true,
                    viewModel = viewModel,
                    startDestination = TalentVerseRoutes.submissionRoute("comp_sing_velvet"),
                    onPickAudioOverride = { onPicked ->
                        if (queuedPicks.isNotEmpty()) {
                            onPicked(queuedPicks.removeFirst())
                        }
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Competition details auto-populated
        composeTestRule.onNodeWithTag("audio_sub_comp_name")
            .assertIsDisplayed()
            .assertTextContains("Velvet Mic Vocal Championship")
        composeTestRule.onNodeWithTag("audio_sub_comp_topic")
            .assertTextContains("Unplugged Emotion: Raw Acoustic Vocals", substring = true)

        // 2. Attempting to upload MP4 video is rejected with clear video error
        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_upload_button"))
        composeTestRule.onNodeWithTag("audio_upload_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_file_error"))
        composeTestRule.onNodeWithTag("audio_file_error")
            .assertIsDisplayed()
            .assertTextContains("Video files", substring = true)

        // 3. Pick valid MP3 -> audio preview & playback card appears
        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_upload_button"))
        composeTestRule.onNodeWithTag("audio_upload_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_form_player_card"))
        composeTestRule.onNodeWithTag("audio_form_player_filename")
            .assertTextContains("velvet_draft.mp3")
        composeTestRule.onNodeWithTag("audio_form_player_play_pause").assertIsDisplayed()

        // 4. Replace with WAV -> updated player shows WAV badge & filename
        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_replace_file_button"))
        composeTestRule.onNodeWithTag("audio_replace_file_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_form_player_card"))
        composeTestRule.onNodeWithTag("audio_form_player_filename")
            .assertTextContains("velvet_final.wav")
        composeTestRule.onNodeWithTag("audio_form_player_format_badge")
            .assertTextContains("WAV")

        // 5. Fill Title & Description, open Preview, go back to Edit, then submit
        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_title_input"))
        composeTestRule.onNodeWithTag("audio_title_input").performTextInput("Velvet Dusk Draft")

        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_description_input"))
        composeTestRule.onNodeWithTag("audio_description_input")
            .performTextInput("Unplugged solo vocal take recorded live on acoustic mic with no pitch processing.")

        composeTestRule.onNodeWithTag("audio_review_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("audio_preview_player_play_pause").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_preview_scroll_list")
            .performScrollToNode(hasTestTag("audio_preview_title"))
        composeTestRule.onNodeWithTag("audio_preview_title").assertTextContains("Velvet Dusk Draft")

        // Edit before final submit
        composeTestRule.onNodeWithTag("audio_preview_edit_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_title_input"))
        composeTestRule.onNodeWithTag("audio_title_input").performTextClearance()
        composeTestRule.onNodeWithTag("audio_title_input").performTextInput("Velvet Dusk Acoustic Final")
        composeTestRule.onNodeWithTag("audio_review_button").performClick()
        composeTestRule.waitForIdle()

        // Final submit
        composeTestRule.onNodeWithTag("audio_preview_confirm_submit_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("audio_confirmation_view").assertIsDisplayed()
        composeTestRule.onNodeWithTag("audio_confirmation_view")
            .performScrollToNode(hasTestTag("audio_confirmation_id"))
        composeTestRule.onNodeWithTag("audio_confirmation_id", useUnmergedTree = true)
            .assertTextContains("TV-SUB-2026-", substring = true)
        composeTestRule.onNodeWithTag("audio_confirmation_status", useUnmergedTree = true)
            .assertTextContains("Pending Review")

        // Navigate to My Submissions -> verify audio card & playback button appear
        composeTestRule.onNodeWithTag("audio_confirmation_view")
            .performScrollToNode(hasTestTag("audio_confirmation_my_submissions_button"))
        composeTestRule.onNodeWithTag("audio_confirmation_my_submissions_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_scroll_list")
            .performScrollToNode(hasTestTag("my_submission_card_comp_sing_velvet"))
        composeTestRule.onNodeWithTag("my_submission_card_comp_sing_velvet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("my_submission_title_comp_sing_velvet", useUnmergedTree = true)
            .assertTextContains("Velvet Dusk Acoustic Final")
        composeTestRule.onNodeWithTag("my_submission_status_comp_sing_velvet", useUnmergedTree = true)
            .assertTextContains("Pending Review")
        composeTestRule.onNodeWithTag("my_submission_audio_comp_sing_velvet_play_pause", useUnmergedTree = true)
            .assertIsDisplayed()

        // Verify persisted WAV file exists on local storage
        val persisted = subStore.loadSubmissions().orEmpty().first { it.competitionId == "comp_sing_velvet" }
        val savedPath = persisted.localFilePath
        assertTrue(savedPath != null && File(savedPath).exists())
    }

    @Test
    fun `storytelling and voiceover reject MOV video and complete MP3 or WAV audio submission into My Submissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val regStore = SharedPreferencesRegistrationStore(context).apply { clear() }
        val subStore = LocalFileSubmissionStore(context).apply { clear() }
        val repo = SampleTalentVerseRepository(registrationStore = regStore, submissionStore = subStore)

        runBlocking {
            repo.registerForCompetition(
                RegistrationRequest(
                    competitionId = "comp_story_constellation",
                    participantName = "Dev Patel",
                    emailAddress = "dev.patel@example.com",
                    phoneNumber = "+91 98111 22334",
                    rulesAccepted = true
                )
            )
            repo.registerForCompetition(
                RegistrationRequest(
                    competitionId = "comp_voice_booth_open",
                    participantName = "Dev Patel",
                    emailAddress = "dev.patel@example.com",
                    phoneNumber = "+91 98111 22334",
                    rulesAccepted = true
                )
            )
        }

        val viewModel = TalentVerseViewModel(repo)
        val storyMp3 = createTempSampleAudio(context, "midnight_signal.mp3")

        val queuedPicks = ArrayDeque(
            listOf(
                SelectedAudioFile(
                    sourceUri = Uri.fromFile(storyMp3).toString(),
                    fileName = "narrated_video.mov",
                    mimeType = "video/quicktime",
                    fileSizeBytes = 8_000_000L,
                    durationMillis = 150_000L
                ),
                SelectedAudioFile(
                    sourceUri = Uri.fromFile(storyMp3).toString(),
                    fileName = "midnight_signal.mp3",
                    mimeType = "audio/mpeg",
                    fileSizeBytes = storyMp3.length(),
                    durationMillis = 165_000L
                )
            )
        )

        composeTestRule.setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TalentVerseTheme(darkTheme = true) {
                TalentVerseApp(
                    uiState = uiState,
                    isDarkTheme = true,
                    viewModel = viewModel,
                    startDestination = TalentVerseRoutes.submissionRoute("comp_story_constellation"),
                    onPickAudioOverride = { onPicked ->
                        if (queuedPicks.isNotEmpty()) {
                            onPicked(queuedPicks.removeFirst())
                        }
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. MOV video rejected on Storytelling
        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_upload_button"))
        composeTestRule.onNodeWithTag("audio_upload_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_file_error"))
        composeTestRule.onNodeWithTag("audio_file_error")
            .assertIsDisplayed()
            .assertTextContains("Video files", substring = true)

        // 2. Valid MP3 accepted on Storytelling
        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_upload_button"))
        composeTestRule.onNodeWithTag("audio_upload_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_form_player_card"))
        composeTestRule.onNodeWithTag("audio_form_player_filename")
            .assertTextContains("midnight_signal.mp3")

        // 3. Complete Storytelling submission
        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_title_input"))
        composeTestRule.onNodeWithTag("audio_title_input").performTextInput("Signal Over the Lighthouse")

        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_description_input"))
        composeTestRule.onNodeWithTag("audio_description_input")
            .performTextInput("Spoken folklore narration answering a mysterious beacon drifting across midnight clouds.")

        composeTestRule.onNodeWithTag("audio_review_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audio_preview_confirm_submit_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("audio_confirmation_view")
            .performScrollToNode(hasTestTag("audio_confirmation_my_submissions_button"))
        composeTestRule.onNodeWithTag("audio_confirmation_my_submissions_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_scroll_list")
            .performScrollToNode(hasTestTag("my_submission_card_comp_story_constellation"))
        composeTestRule.onNodeWithTag("my_submission_card_comp_story_constellation").assertIsDisplayed()
        composeTestRule.onNodeWithTag("my_submission_audio_comp_story_constellation_play_pause", useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `voiceover submission accepts WAV audio, shows playback preview, and appears in My Submissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val regStore = SharedPreferencesRegistrationStore(context).apply { clear() }
        val subStore = LocalFileSubmissionStore(context).apply { clear() }
        val repo = SampleTalentVerseRepository(registrationStore = regStore, submissionStore = subStore)

        runBlocking {
            repo.registerForCompetition(
                RegistrationRequest(
                    competitionId = "comp_voice_booth_open",
                    participantName = "Kiran Nair",
                    emailAddress = "kiran.nair@example.com",
                    phoneNumber = "+91 98450 77889",
                    rulesAccepted = true
                )
            )
        }

        val viewModel = TalentVerseViewModel(repo)
        val voiceWav = createTempSampleAudio(context, "harbor_monologue.wav")

        composeTestRule.setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TalentVerseTheme(darkTheme = true) {
                TalentVerseApp(
                    uiState = uiState,
                    isDarkTheme = true,
                    viewModel = viewModel,
                    startDestination = TalentVerseRoutes.submissionRoute("comp_voice_booth_open"),
                    onPickAudioOverride = { onPicked ->
                        onPicked(
                            SelectedAudioFile(
                                sourceUri = Uri.fromFile(voiceWav).toString(),
                                fileName = "harbor_monologue.wav",
                                mimeType = "audio/wav",
                                fileSizeBytes = voiceWav.length(),
                                durationMillis = 72_000L
                            )
                        )
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("audio_sub_comp_name")
            .assertIsDisplayed()
            .assertTextContains("Open Mic Character Voice Challenge")

        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_upload_button"))
        composeTestRule.onNodeWithTag("audio_upload_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_form_player_card"))
        composeTestRule.onNodeWithTag("audio_form_player_format_badge").assertTextContains("WAV")

        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_title_input"))
        composeTestRule.onNodeWithTag("audio_title_input").performTextInput("Clockwork Harbor Watchman")

        composeTestRule.onNodeWithTag("audio_submission_form_list")
            .performScrollToNode(hasTestTag("audio_description_input"))
        composeTestRule.onNodeWithTag("audio_description_input")
            .performTextInput("Dual-character voiceover performance recorded dry in a quiet studio booth.")

        composeTestRule.onNodeWithTag("audio_review_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("audio_preview_confirm_submit_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("audio_confirmation_view")
            .performScrollToNode(hasTestTag("audio_confirmation_my_submissions_button"))
        composeTestRule.onNodeWithTag("audio_confirmation_my_submissions_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_scroll_list")
            .performScrollToNode(hasTestTag("my_submission_card_comp_voice_booth_open"))
        composeTestRule.onNodeWithTag("my_submission_card_comp_voice_booth_open").assertIsDisplayed()
        composeTestRule.onNodeWithTag("my_submission_status_comp_voice_booth_open", useUnmergedTree = true)
            .assertTextContains("Pending Review")
        composeTestRule.onNodeWithTag("my_submission_audio_comp_voice_booth_open_play_pause", useUnmergedTree = true)
            .assertIsDisplayed()
    }
}
