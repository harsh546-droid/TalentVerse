package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.admin.InMemoryCompetitionStore
import com.example.data.monetization.InMemoryAdConfigStore
import com.example.data.profile.InMemoryProfileStore
import com.example.data.registration.InMemoryRegistrationStore
import com.example.data.repository.SampleTalentVerseRepository
import com.example.data.submission.InMemorySubmissionStore
import com.example.navigation.TalentVerseApp
import com.example.navigation.TalentVerseRoutes
import com.example.ui.theme.TalentVerseTheme
import com.example.viewmodel.TalentVerseViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class PremiumVisibilityRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun launchWinnersScreen(darkTheme: Boolean): TalentVerseViewModel {
        val repo = SampleTalentVerseRepository(
            registrationStore = InMemoryRegistrationStore(),
            submissionStore = InMemorySubmissionStore(),
            competitionStore = InMemoryCompetitionStore(),
            profileStore = InMemoryProfileStore(),
            adConfigStore = InMemoryAdConfigStore()
        )
        val viewModel = TalentVerseViewModel(repo)
        composeRule.setContent {
            val state = viewModel.uiState.collectAsStateWithLifecycle().value
            TalentVerseTheme(darkTheme = darkTheme) {
                TalentVerseApp(
                    uiState = state,
                    isDarkTheme = darkTheme,
                    viewModel = viewModel,
                    startDestination = TalentVerseRoutes.WINNERS
                )
            }
        }
        composeRule.waitForIdle()
        return viewModel
    }

    @Test
    fun hallOfFameDisplaysPremiumBadgeOnlyOnPremiumWinnersAndPreservesApplause() {
        val viewModel = launchWinnersScreen(darkTheme = true)

        // Free winner (win_1) is rendered without a Premium badge
        composeRule.onNodeWithTag("winners_scroll_list")
            .performScrollToNode(hasTestTag("winner_card_win_1"))
        composeRule.onNodeWithTag("winner_card_win_1").assertIsDisplayed()
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("hof_premium_badge_win_1", useUnmergedTree = true).fetchSemanticsNodes().size
        )

        // Existing applause functionality works on Hall of Fame (win_1 starts pre-applauded)
        val initialApplause = viewModel.uiState.value.winners.first { it.id == "win_1" }.applauseCount
        composeRule.onNodeWithTag("applause_button_win_1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertEquals(
            initialApplause - 1,
            viewModel.uiState.value.winners.first { it.id == "win_1" }.applauseCount
        )
        composeRule.onNodeWithTag("applause_button_win_1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertEquals(
            initialApplause,
            viewModel.uiState.value.winners.first { it.id == "win_1" }.applauseCount
        )

        // Scroll to Premium winner (win_2) and confirm Premium badge is clearly visible
        composeRule.onNodeWithTag("winners_scroll_list")
            .performScrollToNode(hasTestTag("winner_card_win_2"))
        composeRule.onNodeWithTag("winner_card_win_2").assertIsDisplayed()
        composeRule.onNodeWithTag("hof_premium_badge_win_2", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun leaderboardShowsFairPlayBannerHighlightsPremiumMembersAndRanksStrictlyByScoreInDarkTheme() {
        launchWinnersScreen(darkTheme = true)

        // Switch to Leaderboard tab
        composeRule.onNodeWithTag("winners_tab_leaderboard").performClick()
        composeRule.waitForIdle()

        // Fair Play banner is prominently displayed
        composeRule.onNodeWithTag("leaderboard_fairness_banner").assertIsDisplayed()

        // Scroll to #1 Free creator (Meera Kulkarni, 98.4 pts)
        composeRule.onNodeWithTag("winners_scroll_list")
            .performScrollToNode(hasTestTag("leaderboard_row_lb_meera"))
        composeRule.onNodeWithTag("leaderboard_row_lb_meera").assertIsDisplayed()
        composeRule.onNodeWithTag("leaderboard_rank_lb_meera", useUnmergedTree = true).assertTextContains("#1")
        composeRule.onNodeWithTag("leaderboard_score_lb_meera", useUnmergedTree = true).assertTextContains("98.4", substring = true)
        assertEquals(
            0,
            composeRule.onAllNodesWithTag("leaderboard_premium_badge_lb_meera", useUnmergedTree = true).fetchSemanticsNodes().size
        )

        // Scroll to #2 Premium creator (Daniel Okafor, 97.2 pts) — highlighted with Premium badge beside username
        composeRule.onNodeWithTag("winners_scroll_list")
            .performScrollToNode(hasTestTag("leaderboard_row_lb_daniel"))
        composeRule.onNodeWithTag("leaderboard_row_lb_daniel").assertIsDisplayed()
        composeRule.onNodeWithTag("leaderboard_rank_lb_daniel", useUnmergedTree = true).assertTextContains("#2")
        composeRule.onNodeWithTag("leaderboard_score_lb_daniel", useUnmergedTree = true).assertTextContains("97.2", substring = true)
        composeRule.onNodeWithTag("leaderboard_premium_badge_lb_daniel", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun leaderboardAndHallOfFameRenderCleanlyInLightTheme() {
        launchWinnersScreen(darkTheme = false)

        // Hall of Fame Premium winner card renders in light theme
        composeRule.onNodeWithTag("winners_scroll_list")
            .performScrollToNode(hasTestTag("winner_card_win_2"))
        composeRule.onNodeWithTag("hof_premium_badge_win_2", useUnmergedTree = true).assertIsDisplayed()

        // Switch back up and open Leaderboard in light theme
        composeRule.onNodeWithTag("winners_scroll_list")
            .performScrollToNode(hasTestTag("winners_tab_leaderboard"))
        composeRule.onNodeWithTag("winners_tab_leaderboard").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("leaderboard_fairness_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("winners_scroll_list")
            .performScrollToNode(hasTestTag("leaderboard_row_lb_daniel"))
        composeRule.onNodeWithTag("leaderboard_premium_badge_lb_daniel", useUnmergedTree = true).assertIsDisplayed()
    }
}
