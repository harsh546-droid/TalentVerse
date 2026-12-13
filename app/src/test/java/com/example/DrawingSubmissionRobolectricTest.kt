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
import com.example.data.model.RegistrationRequest
import com.example.data.model.SelectedArtworkFile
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
class DrawingSubmissionRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun createTempSampleImage(context: Context, fileName: String): File {
        val file = File(context.cacheDir, fileName)
        // Minimal valid PNG header + bytes so local file copy succeeds
        file.writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x01, 0x02, 0x03, 0x04))
        return file
    }

    @Test
    fun `unregistered user opening drawing submission sees Registration Required guard and can route to registration`() {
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
                    startDestination = TalentVerseRoutes.submissionRoute("comp_draw_gold")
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
            .assertTextContains("Chromatic Horizons Art Showcase")
    }

    @Test
    fun `registered user on past-deadline drawing competition is blocked from submitting`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val regStore = SharedPreferencesRegistrationStore(context).apply { clear() }
        val subStore = LocalFileSubmissionStore(context).apply { clear() }
        val repo = SampleTalentVerseRepository(registrationStore = regStore, submissionStore = subStore)
        val viewModel = TalentVerseViewModel(repo)

        // comp_draw_evaluating is pre-seeded as registered, with status UNDER_EVALUATION & past deadline
        composeTestRule.setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TalentVerseTheme(darkTheme = true) {
                TalentVerseApp(
                    uiState = uiState,
                    isDarkTheme = true,
                    viewModel = viewModel,
                    startDestination = TalentVerseRoutes.submissionRoute("comp_draw_evaluating")
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawing_access_deadline_passed").assertIsDisplayed()
    }

    @Test
    fun `complete drawing submission flow validates file and fields, supports replace and edit preview, confirms with Pending Review, updates My Submissions, persists locally, and blocks duplicates`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val regStore = SharedPreferencesRegistrationStore(context).apply { clear() }
        val subStore = LocalFileSubmissionStore(context).apply { clear() }
        val repo = SampleTalentVerseRepository(registrationStore = regStore, submissionStore = subStore)

        // Pre-register user for comp_draw_gold so submission access is granted
        runBlocking {
            repo.registerForCompetition(
                RegistrationRequest(
                    competitionId = "comp_draw_gold",
                    participantName = "Ananya Rao",
                    emailAddress = "ananya.rao@example.com",
                    phoneNumber = "+91 98765 11223",
                    rulesAccepted = true
                )
            )
        }

        val viewModel = TalentVerseViewModel(repo)
        val firstPng = createTempSampleImage(context, "draft_twilight.png")
        val replacementJpg = createTempSampleImage(context, "final_horizon.jpg")

        // Scripted picker sequence: 1) invalid WEBP, 2) valid PNG, 3) replacement JPG
        val queuedPicks = ArrayDeque(
            listOf(
                SelectedArtworkFile(
                    sourceUri = Uri.fromFile(firstPng).toString(),
                    fileName = "unsupported_art.webp",
                    mimeType = "image/webp",
                    fileSizeBytes = 128_000L
                ),
                SelectedArtworkFile(
                    sourceUri = Uri.fromFile(firstPng).toString(),
                    fileName = "draft_twilight.png",
                    mimeType = "image/png",
                    fileSizeBytes = firstPng.length()
                ),
                SelectedArtworkFile(
                    sourceUri = Uri.fromFile(replacementJpg).toString(),
                    fileName = "final_horizon.jpg",
                    mimeType = "image/jpeg",
                    fileSizeBytes = replacementJpg.length()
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
                    startDestination = TalentVerseRoutes.HOME,
                    onPickArtworkOverride = { onPicked ->
                        queuedPicks.removeFirstOrNull()?.let(onPicked)
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Open comp_draw_gold from Home -> tap Registered Submit Artwork
        composeTestRule.onNodeWithTag("home_scroll_list")
            .performScrollToNode(hasTestTag("featured_card_comp_draw_gold"))
        composeTestRule.onNodeWithTag("featured_card_comp_draw_gold").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("detail_submit_entry_button").performClick()
        composeTestRule.waitForIdle()

        // 2. Verify auto-populated competition name and topic
        composeTestRule.onNodeWithTag("drawing_sub_comp_name")
            .assertTextContains("Chromatic Horizons Art Showcase")
        composeTestRule.onNodeWithTag("drawing_sub_comp_topic")
            .assertTextContains("Light Emerging From Shadow", substring = true)

        // 3. Pick invalid WEBP format -> error shown
        composeTestRule.onNodeWithTag("drawing_submission_form_list")
            .performScrollToNode(hasTestTag("drawing_upload_artwork_button"))
        composeTestRule.onNodeWithTag("drawing_upload_artwork_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawing_submission_form_list")
            .performScrollToNode(hasTestTag("drawing_artwork_error"))
        composeTestRule.onNodeWithTag("drawing_artwork_error")
            .assertTextContains("JPG, JPEG, and PNG", substring = true)

        // 4. Upload valid PNG -> preview & filename shown, then Replace with JPG
        composeTestRule.onNodeWithTag("drawing_submission_form_list")
            .performScrollToNode(hasTestTag("drawing_upload_artwork_button"))
        composeTestRule.onNodeWithTag("drawing_upload_artwork_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawing_submission_form_list")
            .performScrollToNode(hasTestTag("drawing_artwork_filename"))
        composeTestRule.onNodeWithTag("drawing_artwork_filename")
            .assertTextContains("draft_twilight.png")

        composeTestRule.onNodeWithTag("drawing_submission_form_list")
            .performScrollToNode(hasTestTag("drawing_replace_image_button"))
        composeTestRule.onNodeWithTag("drawing_replace_image_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawing_submission_form_list")
            .performScrollToNode(hasTestTag("drawing_artwork_filename"))
        composeTestRule.onNodeWithTag("drawing_artwork_filename")
            .assertTextContains("final_horizon.jpg")

        // 5. Try proceeding without title/description -> validation errors shown
        composeTestRule.onNodeWithTag("drawing_review_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawing_submission_form_list")
            .performScrollToNode(hasTestTag("drawing_title_input"))
        composeTestRule.onNodeWithTag("drawing_title_error", useUnmergedTree = true)
            .assertIsDisplayed()

        // 6. Fill valid artwork title & description -> open Preview
        composeTestRule.onNodeWithTag("drawing_title_input")
            .performTextInput("Amber Dawn Sketch")
        composeTestRule.onNodeWithTag("drawing_submission_form_list")
            .performScrollToNode(hasTestTag("drawing_description_input"))
        composeTestRule.onNodeWithTag("drawing_description_input")
            .performTextInput("Acrylic and ink study showing warm sunrise light breaking across dark valley mist.")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawing_review_button").performClick()
        composeTestRule.waitForIdle()

        // 7. Verify Preview screen shows artwork, title, description, competition details
        composeTestRule.onNodeWithTag("preview_artwork_image").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawing_preview_scroll_list")
            .performScrollToNode(hasTestTag("preview_artwork_title"))
        composeTestRule.onNodeWithTag("preview_artwork_title")
            .assertTextContains("Amber Dawn Sketch")

        // 8. Go back & Edit title before final submission
        composeTestRule.onNodeWithTag("preview_edit_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawing_submission_form_list")
            .performScrollToNode(hasTestTag("drawing_title_input"))
        composeTestRule.onNodeWithTag("drawing_title_input").performTextClearance()
        composeTestRule.onNodeWithTag("drawing_title_input")
            .performTextInput("Amber Dawn Over Slate")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawing_review_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawing_preview_scroll_list")
            .performScrollToNode(hasTestTag("preview_artwork_title"))
        composeTestRule.onNodeWithTag("preview_artwork_title")
            .assertTextContains("Amber Dawn Over Slate")

        // 9. Confirm final submission -> Confirmation screen with ID, date, Pending Review
        composeTestRule.onNodeWithTag("preview_confirm_submit_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("drawing_confirmation_view").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawing_confirmation_title")
            .assertTextContains("Artwork Submitted!")

        composeTestRule.onNodeWithTag("drawing_confirmation_view")
            .performScrollToNode(hasTestTag("drawing_confirmation_id"))
        composeTestRule.onNodeWithTag("drawing_confirmation_id")
            .assertTextContains("TV-SUB-2026-", substring = true)
        composeTestRule.onNodeWithTag("drawing_confirmation_status", useUnmergedTree = true)
            .assertTextContains("Pending Review")

        // 10. Navigate to My Submissions -> verify thumbnail, title, competition, ID, date, status
        composeTestRule.onNodeWithTag("drawing_confirmation_view")
            .performScrollToNode(hasTestTag("drawing_confirmation_my_submissions_button"))
        composeTestRule.onNodeWithTag("drawing_confirmation_my_submissions_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_scroll_list")
            .performScrollToNode(hasTestTag("my_submission_card_comp_draw_gold"))
        composeTestRule.onNodeWithTag("my_submission_title_comp_draw_gold", useUnmergedTree = true)
            .assertTextContains("Amber Dawn Over Slate")
        composeTestRule.onNodeWithTag("my_submission_comp_comp_draw_gold", useUnmergedTree = true)
            .assertTextContains("Chromatic Horizons Art Showcase")
        composeTestRule.onNodeWithTag("my_submission_id_comp_draw_gold", useUnmergedTree = true)
            .assertTextContains("TV-SUB-2026-", substring = true)
        composeTestRule.onNodeWithTag("my_submission_status_comp_draw_gold", useUnmergedTree = true)
            .assertTextContains("Pending Review")

        // 11. Re-open comp_draw_gold -> shows Submitted status & prevents duplicate submission
        composeTestRule.onNodeWithTag("my_submission_card_comp_draw_gold").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("detail_view_submission_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("drawing_already_submitted_view").assertIsDisplayed()

        // 12. Verify durable local file persistence survives reload
        val reloaded = LocalFileSubmissionStore(context).loadSubmissions()
        val persistedDrawing = reloaded?.firstOrNull { it.competitionId == "comp_draw_gold" }
        assertTrue(persistedDrawing != null)
        assertTrue(!persistedDrawing!!.localFilePath.isNullOrBlank())
        assertTrue(File(persistedDrawing.localFilePath!!).exists())
    }
}
