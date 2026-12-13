package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.admin.InMemoryCompetitionStore
import com.example.data.auth.AuthUiState
import com.example.data.auth.AuthenticatedUser
import com.example.data.auth.FirestoreUserProfile
import com.example.data.auth.UserProfileCloudRepository
import com.example.data.feed.InMemoryActivityFeedStore
import com.example.data.model.CompetitionCategory
import com.example.data.monetization.InMemoryAdConfigStore
import com.example.data.notifications.InMemoryNotificationStore
import com.example.data.profile.InMemoryProfileStore
import com.example.data.registration.InMemoryRegistrationStore
import com.example.data.repository.SampleTalentVerseRepository
import com.example.data.submission.InMemorySubmissionStore
import com.example.navigation.TalentVerseApp
import com.example.navigation.TalentVerseRoutes
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.TalentVerseTheme
import com.example.viewmodel.TalentVerseViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class FirebaseAuthPhase2RobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeCloudProfileRepo(initial: FirestoreUserProfile? = null) : UserProfileCloudRepository {
        val flow = MutableStateFlow(initial)
        var lastUpdatedUserId: String? = null
        var lastUpdatedDisplayName: String? = null

        override suspend fun syncUserProfileOnSignIn(user: AuthenticatedUser): Result<FirestoreUserProfile> {
            val profile = FirestoreUserProfile(
                id = user.uid,
                userId = user.uid,
                displayName = user.displayName,
                handle = "@creator",
                email = user.email,
                photoUrl = user.photoUrl
            )
            flow.value = profile
            return Result.success(profile)
        }

        override fun observeUserProfile(userId: String): Flow<FirestoreUserProfile?> = flow

        override suspend fun updateProfileDetails(
            userId: String,
            displayName: String,
            handle: String,
            bio: String,
            city: String,
            primaryDiscipline: CompetitionCategory,
            profileBannerTagline: String,
            creativeInterests: List<String>
        ): Result<Unit> {
            lastUpdatedUserId = userId
            lastUpdatedDisplayName = displayName
            flow.value = (flow.value ?: FirestoreUserProfile(id = userId, userId = userId)).copy(
                displayName = displayName,
                handle = handle,
                bio = bio,
                city = city,
                primaryDiscipline = primaryDiscipline.name,
                profileBannerTagline = profileBannerTagline,
                creativeInterests = creativeInterests
            )
            return Result.success(Unit)
        }
    }

    @Test
    fun authScreenShowsContinueWithGoogleLoadingAndGracefulErrorStates() {
        var state by mutableStateOf<AuthUiState>(AuthUiState.Unauthenticated())
        var clickCount = 0

        composeRule.setContent {
            TalentVerseTheme(darkTheme = true) {
                AuthScreen(
                    authState = state,
                    onContinueWithGoogle = { clickCount++ },
                    onDismissMessage = { state = AuthUiState.Unauthenticated() }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_screen_root").assertIsDisplayed()
        composeRule.onNodeWithTag("continue_with_google_button").assertIsDisplayed().performClick()
        assertEquals(1, clickCount)

        // Loading state disables button and displays progress indicator
        state = AuthUiState.Unauthenticated(isSigningIn = true)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("continue_with_google_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("auth_loading_indicator", useUnmergedTree = true).assertIsDisplayed()

        // Graceful cancellation banner
        state = AuthUiState.Unauthenticated(
            infoMessage = "Sign-in was cancelled. Tap Continue with Google whenever you're ready."
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_status_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Sign-in was cancelled", substring = true).assertIsDisplayed()

        // Error state
        state = AuthUiState.Unauthenticated(
            errorMessage = "Google Sign-In failed. Please check your internet connection."
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_status_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Google Sign-In failed", substring = true).assertIsDisplayed()
    }

    @Test
    fun profileScreenShowsAuthenticatedUidAndTriggersSignOutConfirmation() {
        val authUser = AuthenticatedUser(
            uid = "firebase_uid_987654321",
            displayName = "Meera Kapoor",
            email = "meera@talentverse.test",
            photoUrl = null
        )
        val cloudProfile = FirestoreUserProfile(
            id = authUser.uid,
            userId = authUser.uid,
            displayName = "Meera Kapoor",
            handle = "@meera.arts",
            email = authUser.email,
            bio = "Watercolor artist on TalentVerse",
            city = "Pune, IN",
            primaryDiscipline = CompetitionCategory.DRAWING.name,
            profileBannerTagline = "Painting light & rhythm",
            creativeInterests = listOf("Watercolor & Ink")
        )
        val cloudRepo = FakeCloudProfileRepo(cloudProfile)
        val localRepo = SampleTalentVerseRepository(
            registrationStore = InMemoryRegistrationStore(),
            submissionStore = InMemorySubmissionStore(),
            competitionStore = InMemoryCompetitionStore(),
            profileStore = InMemoryProfileStore(),
            adConfigStore = InMemoryAdConfigStore(),
            notificationStore = InMemoryNotificationStore(),
            activityFeedStore = InMemoryActivityFeedStore()
        )
        val vm = TalentVerseViewModel(
            repository = localRepo,
            authenticatedUser = authUser,
            initialCloudProfile = cloudProfile,
            cloudProfileRepository = cloudRepo
        )
        var signedOut = false

        composeRule.setContent {
            val uiState = vm.uiState.collectAsStateWithLifecycle().value
            TalentVerseTheme(darkTheme = true) {
                TalentVerseApp(
                    uiState = uiState,
                    isDarkTheme = true,
                    viewModel = vm,
                    startDestination = TalentVerseRoutes.PROFILE,
                    onSignOut = { signedOut = true }
                )
            }
        }
        composeRule.waitForIdle()

        // Cloud profile data merged and account card visible
        composeRule.onNodeWithTag("profile_account_card").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_account_email_uid", useUnmergedTree = true)
            .assertTextContains("meera@talentverse.test", substring = true)

        // Update profile syncs to cloud repository under authenticated UID
        vm.updateProfile(
            displayName = "Meera K.",
            bio = "Updated studio bio",
            city = "Pune, IN",
            primaryDiscipline = CompetitionCategory.SINGING,
            username = "@meera.sings"
        )
        composeRule.waitForIdle()
        assertEquals(authUser.uid, cloudRepo.lastUpdatedUserId)
        assertEquals("Meera K.", cloudRepo.lastUpdatedDisplayName)

        // Sign Out button opens confirmation dialog and triggers sign-out callback
        composeRule.onNodeWithTag("profile_sign_out_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_sign_out_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(signedOut)
    }
}
