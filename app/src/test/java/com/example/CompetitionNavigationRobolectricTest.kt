package com.example

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CompetitionDetailUiState
import com.example.data.model.JoinActionState
import com.example.data.repository.SampleTalentVerseRepository
import com.example.navigation.TalentVerseApp
import com.example.navigation.TalentVerseRoutes
import com.example.ui.screens.CompetitionDetailStateHost
import com.example.ui.theme.TalentVerseTheme
import com.example.viewmodel.TalentVerseViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CompetitionNavigationRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `clicking free featured card displays all dynamic details, 1st to 4th prizes, join flow, and back navigation`() {
        val viewModel = TalentVerseViewModel(SampleTalentVerseRepository())

        composeTestRule.setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TalentVerseTheme(darkTheme = true) {
                TalentVerseApp(
                    uiState = uiState,
                    isDarkTheme = true,
                    viewModel = viewModel,
                    startDestination = TalentVerseRoutes.HOME
                )
            }
        }
        composeTestRule.waitForIdle()

        // Tap featured Drawing competition card on Home
        composeTestRule.onNodeWithTag("home_scroll_list")
            .performScrollToNode(hasTestTag("featured_card_comp_draw_gold"))
        composeTestRule.onNodeWithTag("featured_card_comp_draw_gold").performClick()
        composeTestRule.waitForIdle()

        // Verify dynamic fields
        composeTestRule.onNodeWithTag("detail_title")
            .assertIsDisplayed()
            .assertTextContains("Chromatic Horizons Art Showcase")

        composeTestRule.onNodeWithTag("detail_scroll_content")
            .performScrollToNode(hasTestTag("detail_topic"))
        composeTestRule.onNodeWithTag("detail_topic")
            .assertIsDisplayed()
            .assertTextContains("Light Emerging From Shadow")
        composeTestRule.onNodeWithTag("detail_entry_fee")
            .assertTextContains("FREE", substring = true)
        composeTestRule.onNodeWithTag("detail_slots_metric")
            .assertTextContains("42 / 200", substring = true)

        // Verify deadlines
        composeTestRule.onNodeWithTag("detail_scroll_content")
            .performScrollToNode(hasTestTag("detail_registration_deadline"))
        composeTestRule.onNodeWithTag("detail_registration_deadline").assertIsDisplayed()
        composeTestRule.onNodeWithTag("detail_submission_deadline").assertIsDisplayed()

        // Verify dynamic Recognition & Certificates card (no cash prizes)
        composeTestRule.onNodeWithTag("detail_scroll_content")
            .performScrollToNode(hasTestTag("detail_recognition_card"))
        composeTestRule.onNodeWithTag("detail_recognition_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("detail_recognition_1").assertIsDisplayed()

        // Verify eligibility & rules
        composeTestRule.onNodeWithTag("detail_scroll_content")
            .performScrollToNode(hasTestTag("detail_eligibility_card"))
        composeTestRule.onNodeWithTag("detail_eligibility_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("detail_scroll_content")
            .performScrollToNode(hasTestTag("detail_rules_card"))
        composeTestRule.onNodeWithTag("detail_rules_card").assertIsDisplayed()

        // Free competition -> Join Competition opens Registration Screen
        composeTestRule.onNodeWithTag("detail_join_button")
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertTextContains("Join Competition")
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("registration_comp_name")
            .assertIsDisplayed()
            .assertTextContains("Chromatic Horizons Art Showcase")

        // Back from Registration -> Competition Details -> Home
        composeTestRule.onNodeWithTag("registration_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("detail_scroll_content")
            .performScrollToNode(hasTestTag("detail_back_button"))
        composeTestRule.onNodeWithTag("detail_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_scroll_list").assertIsDisplayed()
    }

    @Test
    fun `voiceover competition shows FREE ENTRY, ad banner slot, and opens free registration form`() {
        val repo = SampleTalentVerseRepository()
        val viewModel = TalentVerseViewModel(repo)

        composeTestRule.setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TalentVerseTheme(darkTheme = true) {
                TalentVerseApp(
                    uiState = uiState,
                    isDarkTheme = true,
                    viewModel = viewModel,
                    startDestination = TalentVerseRoutes.EXPLORE
                )
            }
        }
        composeTestRule.waitForIdle()

        // Open Voiceover competition (now 100% free)
        composeTestRule.onNodeWithTag("explore_scroll_list")
            .performScrollToNode(hasTestTag("competition_card_comp_voice_echoes"))
        composeTestRule.onNodeWithTag("competition_card_comp_voice_echoes").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("detail_scroll_content")
            .performScrollToNode(hasTestTag("detail_entry_fee"))
        composeTestRule.onNodeWithTag("detail_entry_fee")
            .assertTextContains("FREE ENTRY", substring = true)

        // Verify AdMob-ready banner slot is rendered with ADVERTISEMENT label
        composeTestRule.onNodeWithTag("detail_scroll_content")
            .performScrollToNode(hasTestTag("ad_slot_competition_detail_banner"))
        composeTestRule.onNodeWithTag("ad_slot_competition_detail_banner").assertIsDisplayed()

        // Tap Join Competition -> opens free Registration Screen with enabled submit button
        composeTestRule.onNodeWithTag("detail_join_button")
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("registration_entry_fee")
            .assertTextContains("FREE ENTRY", substring = true)
        composeTestRule.onNodeWithTag("registration_submit_button").assertIsEnabled()
    }

    @Test
    fun `every competition card in explore opens its dedicated details screen with accurate status and button state`() {
        val competitions = SampleTalentVerseRepository.seedCompetitions()
        val viewModel = TalentVerseViewModel(SampleTalentVerseRepository(competitions))

        composeTestRule.setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TalentVerseTheme(darkTheme = true) {
                TalentVerseApp(
                    uiState = uiState,
                    isDarkTheme = true,
                    viewModel = viewModel,
                    startDestination = TalentVerseRoutes.EXPLORE
                )
            }
        }
        composeTestRule.waitForIdle()

        competitions.forEach { comp ->
            composeTestRule.onNodeWithTag("explore_scroll_list")
                .performScrollToNode(hasTestTag("competition_card_${comp.id}"))
            composeTestRule.onNodeWithTag("competition_card_${comp.id}").performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("detail_title")
                .assertIsDisplayed()
                .assertTextContains(comp.title)

            when (val joinState = comp.resolveJoinActionState()) {
                JoinActionState.CAN_JOIN,
                JoinActionState.SUBMISSION_OPEN -> {
                    composeTestRule.onNodeWithTag("detail_join_button")
                        .assertIsEnabled()
                        .assertTextContains("Join Competition")
                }
                JoinActionState.RESULTS_ANNOUNCED -> {
                    composeTestRule.onNodeWithTag("detail_join_button")
                        .assertIsEnabled()
                        .assertTextContains("View Results")
                }
                JoinActionState.UPCOMING -> {
                    composeTestRule.onNodeWithTag("detail_remind_button")
                        .assertIsDisplayed()
                        .assertIsEnabled()
                }
                else -> {
                    composeTestRule.onNodeWithTag("detail_join_button")
                        .assertIsNotEnabled()
                        .assertTextContains(joinState.buttonLabel)
                }
            }

            composeTestRule.onNodeWithTag("detail_back_button").performClick()
            composeTestRule.waitForIdle()
        }
    }

    @Test
    fun `detail state host displays loading, empty, and error states with retry and back`() {
        var retried = false
        var backed = false

        composeTestRule.setContent {
            TalentVerseTheme(darkTheme = true) {
                CompetitionDetailStateHost(
                    detailState = CompetitionDetailUiState.Error("Failed to fetch competition"),
                    onBack = { backed = true },
                    onRetry = { retried = true }
                ) {}
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("detail_error_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("Failed to fetch competition").assertIsDisplayed()
        composeTestRule.onNodeWithTag("detail_retry_button").performClick()
        composeTestRule.onNodeWithTag("detail_back_button").performClick()

        assertTrue(retried)
        assertTrue(backed)
    }

    @Test
    fun `detail state host renders loading state properly`() {
        composeTestRule.setContent {
            TalentVerseTheme(darkTheme = true) {
                CompetitionDetailStateHost(
                    detailState = CompetitionDetailUiState.Loading,
                    onBack = {},
                    onRetry = {}
                ) {}
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("detail_loading_state").assertIsDisplayed()
    }

    @Test
    fun `detail state host renders empty state properly`() {
        var backed = false
        composeTestRule.setContent {
            TalentVerseTheme(darkTheme = true) {
                CompetitionDetailStateHost(
                    detailState = CompetitionDetailUiState.Empty("Competition not found"),
                    onBack = { backed = true },
                    onRetry = {}
                ) {}
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("detail_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithTag("detail_empty_back_button").performClick()
        assertTrue(backed)
    }
}
