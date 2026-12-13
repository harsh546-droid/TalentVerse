package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.admin.InMemoryCompetitionStore
import com.example.data.model.MembershipTier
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
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BusinessModelUpgradeRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun launchApp(startDestination: String): TalentVerseViewModel {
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
    fun premiumMembershipScreenShowsPricingFairPlayGuaranteeAndHonestPlayBillingDialog() {
        val vm = launchApp(TalentVerseRoutes.PROFILE)

        // Open Premium Membership screen from Profile
        composeRule.onNodeWithTag("profile_scroll_list")
            .performScrollToNode(hasTestTag("open_premium_membership_card"))
        composeRule.onNodeWithTag("open_premium_membership_card").performClick()
        composeRule.waitForIdle()

        // Verify ₹29/month pricing, current Free tier, and Fair Competition Guarantee
        composeRule.onNodeWithTag("premium_price_label")
            .assertIsDisplayed()
            .assertTextContains("₹29/month", substring = true)
        composeRule.onNodeWithTag("premium_current_tier_label")
            .assertTextContains("Free Member", substring = true)

        composeRule.onNodeWithTag("premium_scroll_list")
            .performScrollToNode(hasTestTag("premium_fair_play_card"))
        composeRule.onNodeWithTag("premium_fair_play_card").assertIsDisplayed()

        composeRule.onNodeWithTag("premium_scroll_list")
            .performScrollToNode(hasTestTag("premium_free_plan_card"))
        composeRule.onNodeWithTag("premium_free_plan_card").assertIsDisplayed()

        composeRule.onNodeWithTag("premium_scroll_list")
            .performScrollToNode(hasTestTag("premium_paid_plan_card"))
        composeRule.onNodeWithTag("premium_paid_plan_card").assertIsDisplayed()

        composeRule.onNodeWithTag("premium_scroll_list")
            .performScrollToNode(hasTestTag("premium_themes_preview"))
        composeRule.onNodeWithTag("premium_themes_preview").assertIsDisplayed()

        composeRule.onNodeWithTag("premium_scroll_list")
            .performScrollToNode(hasTestTag("premium_analytics_preview"))
        composeRule.onNodeWithTag("premium_analytics_preview").assertIsDisplayed()

        composeRule.onNodeWithTag("premium_scroll_list")
            .performScrollToNode(hasTestTag("premium_ads_notice_card"))
        composeRule.onNodeWithTag("premium_ads_notice_card").assertIsDisplayed()

        // Tap Subscribe -> shows honest Google Play Billing dialog, never fakes Premium activation
        composeRule.onNodeWithTag("premium_subscribe_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("premium_billing_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("premium_billing_dialog_ok").performClick()
        composeRule.waitForIdle()

        assertEquals(MembershipTier.FREE, vm.uiState.value.profile.membershipTier)
    }

    @Test
    fun profileSupportsCustomizationPortfolioGalleriesAndCertificatesTab() {
        launchApp(TalentVerseRoutes.PROFILE)

        // Open Edit Profile dialog and customize username & bio
        composeRule.onNodeWithTag("profile_edit_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_edit_username_input").performTextClearance()
        composeRule.onNodeWithTag("profile_edit_username_input").performTextInput("maya_creates")
        composeRule.onNodeWithTag("profile_edit_bio_input").performTextClearance()
        composeRule.onNodeWithTag("profile_edit_bio_input")
            .performTextInput("Illustrator, acoustic vocalist, and audio storyteller.")
        composeRule.onNodeWithTag("profile_edit_save_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_username_label")
            .assertTextContains("@maya_creates", substring = true)
        composeRule.onNodeWithTag("profile_bio_text")
            .assertTextContains("Illustrator, acoustic vocalist", substring = true)

        // Open Portfolio tab (Artwork Gallery + Audio Portfolio)
        composeRule.onNodeWithTag("profile_scroll_list")
            .performScrollToNode(hasTestTag("profile_tab_submissions"))
        composeRule.onNodeWithTag("profile_tab_submissions").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_scroll_list")
            .performScrollToNode(hasTestTag("profile_artwork_gallery_section"))
        composeRule.onNodeWithTag("profile_artwork_gallery_section").assertIsDisplayed()

        composeRule.onNodeWithTag("profile_scroll_list")
            .performScrollToNode(hasTestTag("profile_audio_portfolio_section"))
        composeRule.onNodeWithTag("profile_audio_portfolio_section").assertIsDisplayed()

        // Open Achievements & Certificates tab
        composeRule.onNodeWithTag("profile_scroll_list")
            .performScrollToNode(hasTestTag("profile_tab_awards"))
        composeRule.onNodeWithTag("profile_tab_awards").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_scroll_list")
            .performScrollToNode(hasTestTag("profile_awards_section_header"))
        composeRule.onNodeWithTag("profile_awards_section_header").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_scroll_list")
            .performScrollToNode(hasTestTag("certificate_card_cert_s4_draw"))
        composeRule.onNodeWithTag("certificate_card_cert_s4_draw").assertIsDisplayed()
    }

    @Test
    fun adminAdsAndUsersTabsDisplayStatsAndGlobalAdToggleHidesHomeBannerSlot() {
        val vm = launchApp(TalentVerseRoutes.HOME)

        // 1. Home displays the AdMob-ready banner slot by default
        composeRule.onNodeWithTag("home_scroll_list")
            .performScrollToNode(hasTestTag("ad_slot_home_feed_banner"))
        composeRule.onNodeWithTag("ad_slot_home_feed_banner").assertIsDisplayed()

        // 2. Navigate to Profile -> Admin Dashboard
        composeRule.onNodeWithTag("nav_profile").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_admin_dashboard_button").performClick()
        composeRule.waitForIdle()

        // 3. Overview displays Premium Membership Statistics card & Active Ad Slots KPI
        composeRule.onNodeWithTag("admin_overview_list")
            .performScrollToNode(hasTestTag("admin_kpi_ads_active"))
        composeRule.onNodeWithTag("admin_kpi_ads_active").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_overview_list")
            .performScrollToNode(hasTestTag("admin_premium_stats_card"))
        composeRule.onNodeWithTag("admin_premium_stats_card").assertIsDisplayed()

        // 4. Switch to Users tab and verify creator directory renders
        composeRule.onNodeWithTag("admin_tab_users")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_users_list")
            .performScrollToNode(hasTestTag("admin_user_card_user_device_primary"))
        composeRule.onNodeWithTag("admin_user_card_user_device_primary").assertIsDisplayed()

        // 5. Switch to Ads & Plans tab and pause ads globally
        composeRule.onNodeWithTag("admin_tab_ads")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_membership_overview_card").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_ads_and_plans_list")
            .performScrollToNode(hasTestTag("admin_ads_global_toggle"))
        composeRule.onNodeWithTag("admin_ads_global_toggle").performClick()
        composeRule.waitForIdle()

        assertFalse(vm.uiState.value.adNetworkConfig.adsGloballyEnabled)

        // 6. Navigate back to Home -> ad banner slot is no longer rendered
        composeRule.onNodeWithTag("admin_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_home").performClick()
        composeRule.waitForIdle()

        val homeAdNodes = composeRule.onAllNodesWithTag("ad_slot_home_feed_banner").fetchSemanticsNodes()
        assertEquals(0, homeAdNodes.size)
    }
}
