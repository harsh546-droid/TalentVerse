package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.admin.InMemoryCompetitionStore
import com.example.data.repository.SampleTalentVerseRepository
import com.example.data.submission.InMemorySubmissionStore
import com.example.navigation.TalentVerseApp
import com.example.navigation.TalentVerseRoutes
import com.example.ui.theme.TalentVerseTheme
import com.example.viewmodel.TalentVerseViewModel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminDashboardRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun launchApp(startDestination: String = TalentVerseRoutes.PROFILE): TalentVerseViewModel {
        val repo = SampleTalentVerseRepository(
            submissionStore = InMemorySubmissionStore(),
            competitionStore = InMemoryCompetitionStore()
        )
        val viewModel = TalentVerseViewModel(repo)
        composeRule.setContent {
            val state = viewModel.uiState.collectAsStateWithLifecycle().value
            TalentVerseTheme(darkTheme = true) {
                TalentVerseApp(
                    uiState = state,
                    isDarkTheme = true,
                    viewModel = viewModel,
                    startDestination = startDestination
                )
            }
        }
        composeRule.waitForIdle()
        return viewModel
    }

    @Test
    fun openAdminDashboardFromProfileShowsDevOnlyNoticeAndOverviewMetrics() {
        launchApp(TalentVerseRoutes.PROFILE)

        composeRule.onNodeWithTag("open_admin_dashboard_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_dev_only_badge")
            .assertIsDisplayed()
            .assertTextContains("DEVELOPMENT ONLY")
        composeRule.onNodeWithTag("admin_dev_notice_banner")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("admin_overview_list")
            .performScrollToNode(hasTestTag("admin_kpi_users"))
        composeRule.onNodeWithTag("admin_kpi_users")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("admin_kpi_total_competitions")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("admin_overview_list")
            .performScrollToNode(hasTestTag("admin_kpi_active_competitions"))
        composeRule.onNodeWithTag("admin_kpi_active_competitions")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("admin_kpi_total_submissions")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("admin_overview_list")
            .performScrollToNode(hasTestTag("admin_kpi_pending_submissions"))
        composeRule.onNodeWithTag("admin_kpi_pending_submissions")
            .assertIsDisplayed()
    }

    @Test
    fun adminCreatesPublishedFreeCompetitionWithRecognitionAndItAppearsInExploreAndDetails() {
        val vm = launchApp(TalentVerseRoutes.ADMIN_DASHBOARD)

        // Open Competition Editor
        composeRule.onNodeWithTag("admin_header_create_button").performClick()
        composeRule.waitForIdle()

        // Fill Basic Info
        composeRule.onNodeWithTag("admin_editor_title_input")
            .performTextInput("Solaris Vocal Gala")
        composeRule.onNodeWithTag("admin_editor_description_input")
            .performTextInput("Showcase solo vocals inspired by golden dusk and warm acoustic resonance.")
        composeRule.onNodeWithTag("admin_editor_list")
            .performScrollToNode(hasTestTag("admin_editor_cat_singing"))
        composeRule.onNodeWithTag("admin_editor_cat_singing").performClick()

        // Topic
        composeRule.onNodeWithTag("admin_editor_list")
            .performScrollToNode(hasTestTag("admin_editor_topic_input"))
        composeRule.onNodeWithTag("admin_editor_topic_input")
            .performTextInput("Songs of Dusk")

        // Verify Free Entry Notice & set Max Slots
        composeRule.onNodeWithTag("admin_editor_list")
            .performScrollToNode(hasTestTag("admin_editor_free_entry_notice"))
        composeRule.onNodeWithTag("admin_editor_free_entry_notice").assertIsDisplayed()

        composeRule.onNodeWithTag("admin_editor_list")
            .performScrollToNode(hasTestTag("admin_editor_slots_input"))
        composeRule.onNodeWithTag("admin_editor_slots_input").performTextClearance()
        composeRule.onNodeWithTag("admin_editor_slots_input").performTextInput("75")

        // Set Recognition & Certificate Highlight
        composeRule.onNodeWithTag("admin_editor_list")
            .performScrollToNode(hasTestTag("admin_editor_recognition_input"))
        composeRule.onNodeWithTag("admin_editor_recognition_input").performTextClearance()
        composeRule.onNodeWithTag("admin_editor_recognition_input")
            .performTextInput("Golden Vocal Laureate Certificate")

        // Publish Competition
        composeRule.onNodeWithTag("admin_editor_publish_button").performClick()
        composeRule.waitForIdle()

        val created = vm.uiState.value.publishedCompetitions.firstOrNull {
            it.title == "Solaris Vocal Gala"
        }
        assertTrue("Newly published competition should exist in shared state", created != null)

        // Open Preview Details directly from Admin Events tab
        composeRule.onNodeWithTag("admin_tab_competitions").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_competitions_list")
            .performScrollToNode(hasTestTag("admin_comp_card_${created!!.id}"))
        composeRule.onNodeWithTag("admin_competitions_list")
            .performTouchInput { swipeUp(startY = bottom * 0.75f, endY = bottom * 0.35f) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_comp_preview_${created.id}").performClick()
        composeRule.waitForIdle()

        // Verify participant Competition Details renders FREE ENTRY and the custom recognition highlight
        composeRule.onNodeWithTag("detail_scroll_content")
            .performScrollToNode(hasTestTag("detail_entry_fee"))
        composeRule.onNodeWithTag("detail_entry_fee")
            .assertTextContains("FREE ENTRY", substring = true)

        composeRule.onNodeWithTag("detail_scroll_content")
            .performScrollToNode(hasTestTag("detail_recognition_card"))
        composeRule.onNodeWithTag("detail_recognition_1")
            .assertIsDisplayed()
            .assertTextContains("Golden Vocal Laureate Certificate", substring = true)
    }

    @Test
    fun adminCreatesAndDeletesDraftCompetition() {
        val vm = launchApp(TalentVerseRoutes.ADMIN_DASHBOARD)

        composeRule.onNodeWithTag("admin_header_create_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_editor_title_input")
            .performTextInput("Unreleased Storytelling Draft")
        composeRule.onNodeWithTag("admin_editor_save_draft_button").performClick()
        composeRule.waitForIdle()

        val draft = vm.uiState.value.competitions.firstOrNull {
            it.title == "Unreleased Storytelling Draft" && !it.isPublished
        }
        assertTrue("Draft competition should be saved", draft != null)

        // Switch to Events tab -> Drafts filter -> Delete Draft
        composeRule.onNodeWithTag("admin_tab_competitions").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_pub_filter_drafts").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_competitions_list")
            .performScrollToNode(hasTestTag("admin_comp_card_${draft!!.id}"))
        composeRule.onNodeWithTag("admin_competitions_list")
            .performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_comp_delete_${draft.id}")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_confirm_delete_button").performClick()
        composeRule.waitForIdle()

        assertTrue(
            "Deleted draft should no longer exist",
            vm.uiState.value.competitions.none { it.id == draft.id }
        )
    }

    @Test
    fun adminSubmissionReviewRejectsWithReasonAndReflectsInParticipantMySubmissions() {
        val vm = launchApp(TalentVerseRoutes.PROFILE)
        val firstSubmission = vm.uiState.value.submissions.first()

        // Enter Admin Dashboard -> Entries tab
        composeRule.onNodeWithTag("open_admin_dashboard_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_tab_submissions").performClick()
        composeRule.waitForIdle()

        // Scroll so the first submission card and its action row are fully in view
        composeRule.onNodeWithTag("admin_submissions_list")
            .performScrollToNode(hasTestTag("admin_sub_card_${firstSubmission.id}"))
        composeRule.onNodeWithTag("admin_submissions_list")
            .performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_sub_reject_${firstSubmission.id}").performClick()
        composeRule.waitForIdle()

        // Enter rejection reason and confirm
        composeRule.onNodeWithTag("admin_reject_reason_input")
            .performTextInput("Please re-upload with clearer lighting.")
        composeRule.onNodeWithTag("admin_confirm_reject_button").performClick()
        composeRule.waitForIdle()

        // Verify admin card shows Rejected status & reason
        composeRule.onNodeWithTag("admin_sub_status_${firstSubmission.id}", useUnmergedTree = true)
            .assertTextContains("Rejected")
        composeRule.onNodeWithTag("admin_sub_rejection_reason_${firstSubmission.id}", useUnmergedTree = true)
            .assertTextContains("Please re-upload with clearer lighting.", substring = true)

        // Navigate back to Participant Profile -> My Submissions tab
        composeRule.onNodeWithTag("admin_back_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_scroll_list")
            .performScrollToNode(hasTestTag("profile_tab_submissions"))
        composeRule.onNodeWithTag("profile_tab_submissions").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_scroll_list")
            .performScrollToNode(hasTestTag("my_submission_card_${firstSubmission.competitionId}"))
        composeRule.onNodeWithTag("my_submission_status_${firstSubmission.competitionId}", useUnmergedTree = true)
            .assertTextContains("Rejected")
        composeRule.onNodeWithTag(
            "my_submission_rejection_reason_${firstSubmission.competitionId}",
            useUnmergedTree = true
        ).assertTextContains("Please re-upload with clearer lighting.", substring = true)
    }
}
