package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.data.registration.SharedPreferencesRegistrationStore
import com.example.data.repository.SampleTalentVerseRepository
import com.example.navigation.TalentVerseApp
import com.example.navigation.TalentVerseRoutes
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
class CompetitionRegistrationRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `complete free registration flow validates inputs, confirms registration, updates My Competitions, and blocks duplicates`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SharedPreferencesRegistrationStore(context).apply { clear() }
        val repo = SampleTalentVerseRepository(registrationStore = store)
        val viewModel = TalentVerseViewModel(repo)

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

        // 1. Open free Drawing competition from Home
        composeTestRule.onNodeWithTag("home_scroll_list")
            .performScrollToNode(hasTestTag("featured_card_comp_draw_gold"))
        composeTestRule.onNodeWithTag("featured_card_comp_draw_gold").performClick()
        composeTestRule.waitForIdle()

        // 2. Tap Join Competition -> opens Registration Screen
        composeTestRule.onNodeWithTag("detail_join_button")
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()

        // 3. Verify auto-populated competition details
        composeTestRule.onNodeWithTag("registration_comp_name")
            .assertTextContains("Chromatic Horizons Art Showcase")
        composeTestRule.onNodeWithTag("registration_comp_topic")
            .assertTextContains("Light Emerging From Shadow")
        composeTestRule.onNodeWithTag("registration_entry_fee")
            .assertTextContains("FREE", substring = true)

        // 4. Tap Confirm with empty fields -> inline validation errors shown
        composeTestRule.onNodeWithTag("registration_submit_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("registration_scroll_list")
            .performScrollToNode(hasTestTag("registration_name_input"))
        composeTestRule.onNodeWithTag("registration_name_error", useUnmergedTree = true)
            .assertIsDisplayed()

        // 5. Fill valid participant details and accept rules
        composeTestRule.onNodeWithTag("registration_name_input")
            .performTextInput("Ananya Rao")
        composeTestRule.onNodeWithTag("registration_scroll_list")
            .performScrollToNode(hasTestTag("registration_email_input"))
        composeTestRule.onNodeWithTag("registration_email_input")
            .performTextInput("ananya.rao@example.com")
        composeTestRule.onNodeWithTag("registration_scroll_list")
            .performScrollToNode(hasTestTag("registration_phone_input"))
        composeTestRule.onNodeWithTag("registration_phone_input")
            .performTextInput("+91 98765 11223")
        composeTestRule.onNodeWithTag("registration_scroll_list")
            .performScrollToNode(hasTestTag("registration_rules_checkbox"))
        composeTestRule.onNodeWithTag("registration_rules_checkbox").performClick()
        composeTestRule.waitForIdle()

        // 6. Submit free registration -> Registration Confirmation screen displayed
        composeTestRule.onNodeWithTag("registration_submit_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("registration_confirmation_view").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirmation_success_title")
            .assertTextContains("Registration Confirmed!")
        composeTestRule.onNodeWithTag("confirmation_registration_id")
            .assertTextContains("TV-2026-", substring = true)

        composeTestRule.onNodeWithTag("registration_confirmation_view")
            .performScrollToNode(hasTestTag("confirmation_competition_name"))
        composeTestRule.onNodeWithTag("confirmation_competition_name")
            .assertTextContains("Chromatic Horizons Art Showcase", substring = true)
        composeTestRule.onNodeWithTag("confirmation_participant_name")
            .assertTextContains("Ananya Rao", substring = true)

        composeTestRule.onNodeWithTag("registration_confirmation_view")
            .performScrollToNode(hasTestTag("confirmation_competition_topic"))
        composeTestRule.onNodeWithTag("confirmation_competition_topic")
            .assertTextContains("Light Emerging From Shadow", substring = true)
        composeTestRule.onNodeWithTag("confirmation_registration_date").assertIsDisplayed()

        // Slot decremented from 42 to 41
        assertEquals(41, viewModel.uiState.value.competitionById("comp_draw_gold")?.availableSlots)

        // 7. Navigate to My Competitions on Profile
        composeTestRule.onNodeWithTag("registration_confirmation_view")
            .performScrollToNode(hasTestTag("confirmation_my_competitions_button"))
        composeTestRule.onNodeWithTag("confirmation_my_competitions_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_scroll_list")
            .performScrollToNode(hasTestTag("my_competition_card_comp_draw_gold"))
        composeTestRule.onNodeWithTag("my_competition_title_comp_draw_gold", useUnmergedTree = true)
            .assertTextContains("Chromatic Horizons Art Showcase")
        composeTestRule.onNodeWithTag("my_competition_status_comp_draw_gold", useUnmergedTree = true)
            .assertTextContains("Confirmed", substring = true)
        composeTestRule.onNodeWithTag("my_competition_reg_id_comp_draw_gold", useUnmergedTree = true)
            .assertTextContains("TV-2026-", substring = true)

        // 8. Re-open comp_draw_gold -> shows Registered status and blocks duplicate registration
        composeTestRule.onNodeWithTag("my_competition_card_comp_draw_gold").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("detail_bottom_status_label")
            .assertTextContains("Registered", substring = true)
        composeTestRule.onNodeWithTag("detail_submit_entry_button").assertIsDisplayed()

        // Viewing registration pass shows Already Registered (duplicate prevention)
        composeTestRule.onNodeWithTag("detail_view_pass_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("registration_already_registered_view").assertIsDisplayed()

        // 9. Verify persistence survives app refresh (re-creating repository from SharedPreferences)
        val persistedAfterRestart = SharedPreferencesRegistrationStore(context).loadRegistrations()
        assertTrue(persistedAfterRestart != null && persistedAfterRestart.any { it.competitionId == "comp_draw_gold" })
    }

    @Test
    fun `voiceover competition displays FREE ENTRY and completes registration without payment barrier`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SharedPreferencesRegistrationStore(context).apply { clear() }
        val repo = SampleTalentVerseRepository(registrationStore = store)
        val viewModel = TalentVerseViewModel(repo)

        composeTestRule.setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TalentVerseTheme(darkTheme = false) {
                TalentVerseApp(
                    uiState = uiState,
                    isDarkTheme = false,
                    viewModel = viewModel,
                    startDestination = TalentVerseRoutes.EXPLORE
                )
            }
        }
        composeTestRule.waitForIdle()

        val initialRegistrations = viewModel.uiState.value.registrations.size

        composeTestRule.onNodeWithTag("explore_scroll_list")
            .performScrollToNode(hasTestTag("competition_card_comp_voice_echoes"))
        composeTestRule.onNodeWithTag("competition_card_comp_voice_echoes").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("detail_join_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("registration_entry_fee")
            .assertTextContains("FREE ENTRY", substring = true)
        composeTestRule.onNodeWithTag("registration_submit_button").assertIsEnabled()

        composeTestRule.onNodeWithTag("registration_scroll_list")
            .performScrollToNode(hasTestTag("registration_name_input"))
        composeTestRule.onNodeWithTag("registration_name_input").performTextInput("Rohan Verma")
        composeTestRule.onNodeWithTag("registration_scroll_list")
            .performScrollToNode(hasTestTag("registration_email_input"))
        composeTestRule.onNodeWithTag("registration_email_input").performTextInput("rohan@example.com")
        composeTestRule.onNodeWithTag("registration_scroll_list")
            .performScrollToNode(hasTestTag("registration_phone_input"))
        composeTestRule.onNodeWithTag("registration_phone_input").performTextInput("+91 98765 00112")
        composeTestRule.onNodeWithTag("registration_scroll_list")
            .performScrollToNode(hasTestTag("registration_rules_checkbox"))
        composeTestRule.onNodeWithTag("registration_rules_checkbox").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("registration_submit_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("registration_confirmation_view").assertIsDisplayed()
        assertEquals(initialRegistrations + 1, viewModel.uiState.value.registrations.size)
        assertEquals(31, viewModel.uiState.value.competitionById("comp_voice_echoes")?.availableSlots)
    }
}
