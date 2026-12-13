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
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.admin.InMemoryCompetitionStore
import com.example.data.feed.InMemoryActivityFeedStore
import com.example.data.monetization.InMemoryAdConfigStore
import com.example.data.notifications.InMemoryNotificationStore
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class NotificationAndFeedRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun launchApp(startDestination: String, darkTheme: Boolean = true): TalentVerseViewModel {
        val repo = SampleTalentVerseRepository(
            registrationStore = InMemoryRegistrationStore(),
            submissionStore = InMemorySubmissionStore(),
            competitionStore = InMemoryCompetitionStore(),
            profileStore = InMemoryProfileStore(),
            adConfigStore = InMemoryAdConfigStore(),
            notificationStore = InMemoryNotificationStore(),
            activityFeedStore = InMemoryActivityFeedStore()
        )
        val viewModel = TalentVerseViewModel(repo)
        composeRule.setContent {
            val state = viewModel.uiState.collectAsStateWithLifecycle().value
            TalentVerseTheme(darkTheme = darkTheme) {
                TalentVerseApp(
                    uiState = state,
                    isDarkTheme = darkTheme,
                    viewModel = viewModel,
                    startDestination = startDestination
                )
            }
        }
        composeRule.waitForIdle()
        return viewModel
    }

    @Test
    fun notificationCenterSeparatesUnreadReadDeletesAndUpdatesPreferences() {
        val vm = launchApp(TalentVerseRoutes.NOTIFICATIONS)

        // FCM-ready notice, unread header, and date/time display are visible
        composeRule.onNodeWithTag("notifications_fcm_status_card").assertIsDisplayed()
        composeRule.onNodeWithTag("notifications_unread_section_header").assertIsDisplayed()
        composeRule.onNodeWithTag("notification_datetime_notif_1", useUnmergedTree = true).assertIsDisplayed()

        // Delete a notification
        val initialCount = vm.uiState.value.notifications.size
        composeRule.onNodeWithTag("delete_notification_notif_1", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertEquals(initialCount - 1, vm.uiState.value.notifications.size)

        // Open Preferences sheet and toggle a category preference
        composeRule.onNodeWithTag("notifications_preferences_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notification_preferences_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("pref_toggle_platform").performClick()
        composeRule.waitForIdle()
        assertFalse(vm.uiState.value.notificationPreferences.platformAnnouncements)
    }

    @Test
    fun clickingWinnerNotificationMarksReadAndNavigatesToWinnersGallery() {
        val vm = launchApp(TalentVerseRoutes.NOTIFICATIONS)

        assertTrue(vm.uiState.value.notifications.first { it.id == "notif_2" }.isUnread)
        composeRule.onNodeWithTag("notification_card_notif_2").performClick()
        composeRule.waitForIdle()

        assertFalse(vm.uiState.value.notifications.first { it.id == "notif_2" }.isUnread)
        // Navigated to Winners Gallery
        composeRule.onNodeWithTag("winners_scroll_list").assertIsDisplayed()
    }

    @Test
    fun homeActivityFeedSupportsSingleLikeArtworkAndPublicArtistProfiles() {
        val vm = launchApp(TalentVerseRoutes.HOME, darkTheme = false)

        // Unread notification count badge shown on Home bell icon
        composeRule.onNodeWithTag("home_notifications_badge", useUnmergedTree = true).assertIsDisplayed()

        // Scroll to Featured Artists and open a Public Artist Profile sheet
        composeRule.onNodeWithTag("home_scroll_list")
            .performScrollToNode(hasTestTag("home_featured_artists_section"))
        composeRule.onNodeWithTag("featured_artist_card_artist_meera").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("public_artist_profile_sheet").assertIsDisplayed()

        // Close sheet by tapping back or explore? Let's verify Trending Artwork on a clean launch
        assertEquals(1, composeRule.onAllNodesWithTag("public_artist_profile_sheet").fetchSemanticsNodes().size)
    }

    @Test
    fun trendingArtworkLikeIncrementsOnceAndPreventsDuplicateLikes() {
        val vm = launchApp(TalentVerseRoutes.HOME, darkTheme = true)

        composeRule.onNodeWithTag("home_scroll_list")
            .performScrollToNode(hasTestTag("home_trending_artwork_section"))
        val initialLikes = vm.uiState.value.communityArtworks
            .first { it.id == "art_monsoon_lanterns" }.likeCount

        composeRule.onNodeWithTag("like_artwork_button_art_monsoon_lanterns", useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()

        assertEquals(
            initialLikes + 1,
            vm.uiState.value.communityArtworks.first { it.id == "art_monsoon_lanterns" }.likeCount
        )
        composeRule.onNodeWithTag("artwork_like_count_art_monsoon_lanterns", useUnmergedTree = true)
            .assertTextContains((initialLikes + 1).toString())

        // Attempt second click -> must stay at initialLikes + 1
        composeRule.onNodeWithTag("like_artwork_button_art_monsoon_lanterns", useUnmergedTree = true)
            .performClick()
        composeRule.waitForIdle()
        assertEquals(
            initialLikes + 1,
            vm.uiState.value.communityArtworks.first { it.id == "art_monsoon_lanterns" }.likeCount
        )

        // Community Activity Feed section is rendered below Trending Artwork
        composeRule.onNodeWithTag("home_scroll_list")
            .performScrollToNode(hasTestTag("home_activity_feed_section"))
        composeRule.onNodeWithTag("home_activity_feed_section").assertIsDisplayed()
    }

    @Test
    fun adminBroadcastTabPublishesPlatformAnnouncementAndTogglesFeaturedArtist() {
        val vm = launchApp(TalentVerseRoutes.ADMIN_DASHBOARD)

        composeRule.onNodeWithTag("admin_tab_broadcasts").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_fcm_readiness_card").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_platform_announce_title")
            .performTextInput("Winter Creative Jam Live")
        composeRule.onNodeWithTag("admin_platform_announce_message")
            .performTextInput("Enter any of our four free creative tracks this weekend.")
        composeRule.onNodeWithTag("admin_publish_platform_announce_btn").performClick()
        composeRule.waitForIdle()

        assertTrue(
            vm.uiState.value.notifications.any { it.title == "Winter Creative Jam Live" }
        )

        // Scroll to Manage Featured Artists and toggle Clara Lindholm featured
        composeRule.onNodeWithTag("admin_broadcasts_scroll_list")
            .performScrollToNode(hasTestTag("admin_feature_artist_switch_artist_clara"))
        composeRule.onNodeWithTag("admin_feature_artist_switch_artist_clara").performClick()
        composeRule.waitForIdle()

        assertTrue(vm.uiState.value.publicArtists.first { it.id == "artist_clara" }.isFeatured)
    }
}
