package com.example

import com.example.data.admin.InMemoryCompetitionStore
import com.example.data.model.AdPlacementId
import com.example.data.model.BillingPurchaseResult
import com.example.data.model.CompetitionCategory
import com.example.data.model.MembershipTier
import com.example.data.monetization.InMemoryAdConfigStore
import com.example.data.monetization.PlayBillingReadyMembershipManager
import com.example.data.profile.InMemoryProfileStore
import com.example.data.registration.InMemoryRegistrationStore
import com.example.data.repository.SampleTalentVerseRepository
import com.example.data.submission.InMemorySubmissionStore
import com.example.viewmodel.TalentVerseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BusinessModelUpgradeUnitTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun playBillingManagerNeverActivatesPremiumWithoutVerifiedCheckout() = runTest {
        val manager = PlayBillingReadyMembershipManager()
        val plan = manager.currentPlan()

        assertEquals("₹29/month", plan.priceDisplay)
        assertEquals(29, plan.monthlyPriceInr)
        assertEquals(MembershipTier.FREE, manager.verifiedTierForCurrentUser())
        assertTrue(plan.fairPlayGuarantee.contains("never provides judging advantages", ignoreCase = true))
        assertTrue(plan.adsNotice.contains("both Free and Premium", ignoreCase = true))

        val purchaseResult = manager.requestSubscriptionPurchase()
        assertTrue(purchaseResult is BillingPurchaseResult.BillingNotConnected)
        assertEquals(MembershipTier.FREE, manager.verifiedTierForCurrentUser())
    }

    @Test
    fun profileCustomizationPersistsUsernameBioInterestsAndAvatar() = runTest {
        val profileStore = InMemoryProfileStore()
        val repo = SampleTalentVerseRepository(
            registrationStore = InMemoryRegistrationStore(),
            submissionStore = InMemorySubmissionStore(),
            competitionStore = InMemoryCompetitionStore(),
            profileStore = profileStore,
            adConfigStore = InMemoryAdConfigStore()
        )
        val vm = TalentVerseViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        vm.updateProfile(
            displayName = "Aarav Kulkarni",
            bio = "Watercolor painter and acoustic vocalist sharing original works.",
            city = "Bengaluru, IN",
            primaryDiscipline = CompetitionCategory.DRAWING,
            username = "aarav_studio",
            creativeInterests = listOf("Watercolor", "Acoustic Singing", "Audio Fiction"),
            profileBannerTagline = "Painting sound and story"
        )
        vm.updateProfileAvatar("content://media/picker/avatar_42.jpg")

        val updated = vm.uiState.value.profile
        assertEquals("Aarav Kulkarni", updated.displayName)
        assertEquals("@aarav_studio", updated.handle)
        assertEquals("Bengaluru, IN", updated.city)
        assertEquals(listOf("Watercolor", "Acoustic Singing", "Audio Fiction"), updated.creativeInterests)
        assertEquals("Painting sound and story", updated.profileBannerTagline)
        assertEquals("content://media/picker/avatar_42.jpg", updated.avatarUri)
        assertTrue(updated.certificates.isNotEmpty())

        // Reload from same store to verify persistence
        val reloadedRepo = SampleTalentVerseRepository(profileStore = profileStore)
        val reloaded = reloadedRepo.profile.first()
        assertEquals("@aarav_studio", reloaded.handle)
        assertEquals("content://media/picker/avatar_42.jpg", reloaded.avatarUri)
        assertEquals(3, reloaded.creativeInterests.size)
    }

    @Test
    fun adNetworkConfigSupportsBothTiersAndPersistsAdminGlobalAndPlacementToggles() = runTest {
        val adStore = InMemoryAdConfigStore()
        val repo = SampleTalentVerseRepository(
            adConfigStore = adStore,
            profileStore = InMemoryProfileStore(),
            competitionStore = InMemoryCompetitionStore()
        )
        val vm = TalentVerseViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        val initialConfig = vm.uiState.value.adNetworkConfig
        assertTrue(initialConfig.adsGloballyEnabled)
        assertEquals(4, initialConfig.placements.size)
        // Ads are enabled for both Free and Premium tiers by default
        assertTrue(initialConfig.isPlacementActive(AdPlacementId.HOME_FEED_BANNER, MembershipTier.FREE))
        assertTrue(initialConfig.isPlacementActive(AdPlacementId.HOME_FEED_BANNER, MembershipTier.PREMIUM))
        assertEquals(4, vm.uiState.value.adminMetrics.activeAdPlacements)

        // Toggle single placement off
        vm.setAdPlacementEnabled(AdPlacementId.EXPLORE_NATIVE_FEED, false)
        assertFalse(vm.uiState.value.adNetworkConfig.isPlacementActive(AdPlacementId.EXPLORE_NATIVE_FEED, MembershipTier.FREE))
        assertTrue(vm.uiState.value.adNetworkConfig.isPlacementActive(AdPlacementId.HOME_FEED_BANNER, MembershipTier.FREE))
        assertEquals(3, vm.uiState.value.adminMetrics.activeAdPlacements)

        // Toggle global ads off -> all placements pause
        vm.setGlobalAdsEnabled(false)
        assertFalse(vm.uiState.value.adNetworkConfig.adsGloballyEnabled)
        assertEquals(0, vm.uiState.value.adminMetrics.activeAdPlacements)
        AdPlacementId.entries.forEach { placement ->
            assertFalse(vm.uiState.value.adNetworkConfig.isPlacementActive(placement, MembershipTier.FREE))
            assertFalse(vm.uiState.value.adNetworkConfig.isPlacementActive(placement, MembershipTier.PREMIUM))
        }

        // Reloading from same store preserves toggle state
        val reloadedRepo = SampleTalentVerseRepository(adConfigStore = adStore)
        assertFalse(reloadedRepo.adNetworkConfig.first().adsGloballyEnabled)
    }

    @Test
    fun adminMetricsReportZeroFakePremiumMembersAndRealFreeDirectoryCounts() = runTest {
        val repo = SampleTalentVerseRepository(
            registrationStore = InMemoryRegistrationStore(),
            submissionStore = InMemorySubmissionStore(),
            competitionStore = InMemoryCompetitionStore(),
            profileStore = InMemoryProfileStore(),
            adConfigStore = InMemoryAdConfigStore()
        )
        val vm = TalentVerseViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect {}
        }

        val state = vm.uiState.value
        val expectedPremium = state.adminUsers.count { it.membershipTier == MembershipTier.PREMIUM }
        val expectedFree = state.adminUsers.count { it.membershipTier == MembershipTier.FREE }
        assertEquals(expectedPremium, state.adminMetrics.premiumStats.totalPremiumMembers)
        assertEquals(expectedFree, state.adminMetrics.premiumStats.totalFreeMembers)
        assertEquals("₹29/month", state.adminMetrics.premiumStats.monthlyPriceDisplay)
        assertTrue(state.adminUsers.any { it.isCurrentDeviceProfile && it.membershipTier == MembershipTier.FREE })
    }
}
