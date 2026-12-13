package com.example

import com.example.data.admin.InMemoryCompetitionStore
import com.example.data.model.CompetitionCategory
import com.example.data.model.LeaderboardEntry
import com.example.data.model.LeaderboardRanker
import com.example.data.model.MembershipTier
import com.example.data.monetization.InMemoryAdConfigStore
import com.example.data.profile.InMemoryProfileStore
import com.example.data.registration.InMemoryRegistrationStore
import com.example.data.repository.SampleTalentVerseRepository
import com.example.data.submission.InMemorySubmissionStore
import com.example.viewmodel.TalentVerseViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PremiumVisibilityUnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createRepository(): SampleTalentVerseRepository = SampleTalentVerseRepository(
        registrationStore = InMemoryRegistrationStore(),
        submissionStore = InMemorySubmissionStore(),
        competitionStore = InMemoryCompetitionStore(),
        profileStore = InMemoryProfileStore(),
        adConfigStore = InMemoryAdConfigStore()
    )

    @Test
    fun leaderboardRankerNeverChangesRankWhenMembershipTierFlips() {
        val baseline = listOf(
            LeaderboardEntry(
                id = "creator_a",
                creatorName = "Aarav Patel",
                username = "@aarav",
                city = "Delhi, IN",
                category = CompetitionCategory.DRAWING,
                membershipTier = MembershipTier.FREE,
                competitionScore = 96.5,
                competitionsEntered = 5,
                winsCount = 2,
                certificatesCount = 4,
                signatureWorkTitle = "Monsoon Study"
            ),
            LeaderboardEntry(
                id = "creator_b",
                creatorName = "Maya Chen",
                username = "@maya",
                city = "Singapore",
                category = CompetitionCategory.SINGING,
                membershipTier = MembershipTier.PREMIUM,
                competitionScore = 94.0,
                competitionsEntered = 8,
                winsCount = 4,
                certificatesCount = 7,
                signatureWorkTitle = "Velvet Echo"
            ),
            LeaderboardEntry(
                id = "creator_c",
                creatorName = "Liam Brooks",
                username = "@liam",
                city = "Dublin, IE",
                category = CompetitionCategory.STORYTELLING,
                membershipTier = MembershipTier.FREE,
                competitionScore = 98.2,
                competitionsEntered = 4,
                winsCount = 1,
                certificatesCount = 3,
                signatureWorkTitle = "Clocktower Letters"
            )
        )

        val rankedBaseline = LeaderboardRanker.rankByPerformance(baseline)

        // Flip every entry's membership tier (Free <-> Premium)
        val flipped = baseline.map {
            it.copy(
                membershipTier = if (it.membershipTier == MembershipTier.FREE) {
                    MembershipTier.PREMIUM
                } else {
                    MembershipTier.FREE
                }
            )
        }
        val rankedFlipped = LeaderboardRanker.rankByPerformance(flipped)

        // Exact same ordering, ranks, and scores regardless of membership tier
        assertEquals(rankedBaseline.map { it.id }, rankedFlipped.map { it.id })
        assertEquals(rankedBaseline.map { it.rank }, rankedFlipped.map { it.rank })
        assertEquals(rankedBaseline.map { it.competitionScore }, rankedFlipped.map { it.competitionScore })

        // Verify highest genuine score ranks #1 even when Free, ahead of lower-scoring Premium member
        assertEquals("creator_c", rankedBaseline[0].id)
        assertEquals(1, rankedBaseline[0].rank)
        assertEquals("creator_a", rankedBaseline[1].id)
        assertEquals(2, rankedBaseline[1].rank)
        assertEquals("creator_b", rankedBaseline[2].id)
        assertEquals(3, rankedBaseline[2].rank)
    }

    @Test
    fun lowerScoringPremiumMemberNeverOutranksHigherScoringFreeMember() {
        val entries = listOf(
            LeaderboardEntry(
                id = "premium_low",
                creatorName = "Premium Creator",
                username = "@prem",
                city = "London, UK",
                category = CompetitionCategory.VOICEOVER,
                membershipTier = MembershipTier.PREMIUM,
                competitionScore = 91.5,
                competitionsEntered = 12,
                winsCount = 5,
                certificatesCount = 9,
                signatureWorkTitle = "Dramatic Reel"
            ),
            LeaderboardEntry(
                id = "free_high",
                creatorName = "Free Creator",
                username = "@free",
                city = "Pune, IN",
                category = CompetitionCategory.VOICEOVER,
                membershipTier = MembershipTier.FREE,
                competitionScore = 97.8,
                competitionsEntered = 2,
                winsCount = 1,
                certificatesCount = 2,
                signatureWorkTitle = "Clear Narration"
            )
        )

        val ranked = LeaderboardRanker.rankByPerformance(entries)

        assertEquals("free_high", ranked.first().id)
        assertEquals(1, ranked.first().rank)
        assertEquals(MembershipTier.FREE, ranked.first().membershipTier)

        assertEquals("premium_low", ranked.last().id)
        assertEquals(2, ranked.last().rank)
        assertEquals(MembershipTier.PREMIUM, ranked.last().membershipTier)
    }

    @Test
    fun seededHallOfFameAndLeaderboardIncludeBothTiersWithFairRankOrdering() = runTest {
        val repo = createRepository()
        val winners = repo.winners.first()
        val leaderboard = repo.leaderboardEntries.first()

        // Hall of Fame has both Free and Premium members
        assertTrue(winners.any { it.membershipTier == MembershipTier.FREE })
        assertTrue(winners.any { it.membershipTier == MembershipTier.PREMIUM })

        // Leaderboard has both Free and Premium members
        assertTrue(leaderboard.any { it.membershipTier == MembershipTier.FREE })
        assertTrue(leaderboard.any { it.membershipTier == MembershipTier.PREMIUM })

        // Strictly monotonic descending scores and consecutive 1..N ranks
        leaderboard.forEachIndexed { index, entry ->
            assertEquals(index + 1, entry.rank)
            if (index > 0) {
                assertTrue(
                    "Expected rank ${index} score >= rank ${index + 1} score",
                    leaderboard[index - 1].competitionScore >= entry.competitionScore
                )
            }
        }

        // Seeded #1 is Free (98.4) ranked above #2 Premium (97.2)
        assertEquals("lb_meera", leaderboard[0].id)
        assertEquals(MembershipTier.FREE, leaderboard[0].membershipTier)
        assertEquals("lb_daniel", leaderboard[1].id)
        assertEquals(MembershipTier.PREMIUM, leaderboard[1].membershipTier)
    }

    @Test
    fun categoryFilteringInViewModelReRanksStrictlyByGenuinePerformance() = runTest {
        val repo = createRepository()
        val viewModel = TalentVerseViewModel(repo)
        val initial = viewModel.uiState.first { it.leaderboardEntries.isNotEmpty() }
        assertEquals(8, initial.filteredLeaderboard.size)

        viewModel.selectWinnersCategory(CompetitionCategory.DRAWING)
        val drawingState = viewModel.uiState.first { it.selectedWinnersCategory == CompetitionCategory.DRAWING }
        val filtered = drawingState.filteredLeaderboard

        assertTrue(filtered.isNotEmpty())
        assertTrue(filtered.all { it.category == CompetitionCategory.DRAWING })
        filtered.forEachIndexed { idx, entry ->
            assertEquals(idx + 1, entry.rank)
            if (idx > 0) {
                assertTrue(filtered[idx - 1].competitionScore >= entry.competitionScore)
            }
        }
    }
}
