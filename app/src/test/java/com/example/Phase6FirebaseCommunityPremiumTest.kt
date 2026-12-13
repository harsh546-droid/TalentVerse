package com.example

import com.example.data.firebase.FirestoreArtworkDocument
import com.example.data.firebase.FirestoreCommunityAndMembershipMappers
import com.example.data.firebase.FirestoreLeaderboardDocument
import com.example.data.firebase.FirestoreMembershipDocument
import com.example.data.firebase.FirestoreMembershipHistoryDocument
import com.example.data.firebase.FirestoreNotificationDocument
import com.example.data.firebase.FirestoreWinnerDocument
import com.example.data.model.AchievementCertificate
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionRegistration
import com.example.data.model.CompetitionStatus
import com.example.data.model.CreatorProfile
import com.example.data.model.MembershipLifecycleStatus
import com.example.data.model.MembershipTier
import com.example.data.model.NotificationPreferences
import com.example.data.model.NotificationType
import com.example.data.model.ProfileThemePreset
import com.example.data.model.SubmissionStatus
import com.example.data.model.UserSubmission
import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase6FirebaseCommunityPremiumTest {

    // =========================================================================
    // 1. Winners & Hall of Fame
    // =========================================================================

    @Test
    fun winnerDocument_mapsFullDetailsAndAwardMetadata() {
        val ts = Timestamp(Date(1_760_000_000_000L))
        val doc = FirestoreWinnerDocument(
            id = "win_01",
            competitionId = "comp_watercolor",
            competitionTitle = "Monsoon Watercolor Challenge",
            userId = "uid_alice",
            creatorName = "Aarav Sen",
            creatorHandle = "aarav_art",
            city = "Bengaluru, IN",
            title = "Lanterns After Rain",
            category = "DRAWING",
            placement = "1st Place",
            rank = 1L,
            seasonLabel = "Season 5",
            summary = "Atmospheric gouache study of rain-washed lanterns.",
            judgeCitation = "Masterful wet-on-wet light control.",
            juryScore = 98.4,
            membershipTier = "PREMIUM",
            bannerPreset = "DRAWING",
            imageUrl = "https://storage.googleapis.com/talentverse/win_01.jpg",
            applauseCount = 142L,
            published = true,
            declaredBy = "admin_uid_1",
            createdAt = ts,
            updatedAt = ts
        )

        val winner = FirestoreCommunityAndMembershipMappers.toDomainWinner(doc)
        assertEquals("win_01", winner.id)
        assertEquals(1, winner.rank)
        assertEquals("Monsoon Watercolor Challenge", winner.competitionTitle)
        assertEquals("Aarav Sen", winner.winnerName)
        assertEquals("@aarav_art", winner.winnerHandle)
        assertEquals("Bengaluru, IN", winner.city)
        assertEquals("Masterful wet-on-wet light control.", winner.judgeCitation)
        assertEquals(98.4, winner.juryScore, 0.001)
        assertEquals(MembershipTier.PREMIUM, winner.membershipTier)
        assertEquals("https://storage.googleapis.com/talentverse/win_01.jpg", winner.imageUrl)
        assertEquals(142, winner.applauseCount)
    }

    @Test
    fun winnerCreatePayload_includesAllRequiredFirestoreRulesKeys() {
        val comp = sampleCompetition("comp_sing_1", CompetitionCategory.SINGING)
        val payload = FirestoreCommunityAndMembershipMappers.toWinnerCreatePayload(
            competition = comp,
            winnerUserId = "uid_maya",
            creatorName = "Maya Iyer",
            creatorHandle = "@mayasings",
            entryTitle = "Midnight Raga",
            summary = "Expressive acoustic vocal phrasing.",
            declaredByAdminUid = "admin_001",
            juryScore = 97.2,
            membershipTier = MembershipTier.FREE
        )

        assertEquals("comp_sing_1", payload["competitionId"])
        assertEquals("uid_maya", payload["userId"])
        assertEquals("SINGING", payload["category"])
        assertEquals("admin_001", payload["declaredBy"])
        assertEquals(true, payload["published"])
        assertEquals(0, payload["applauseCount"])
        assertTrue(payload.containsKey("createdAt"))
        assertTrue(payload.containsKey("updatedAt"))
    }

    // =========================================================================
    // 2. Leaderboard (Strictly Performance-Based; Zero Premium Advantage)
    // =========================================================================

    @Test
    fun leaderboardRanking_ranksStrictlyByPerformanceAndNeverGivesPremiumAdvantage() {
        val docs = listOf(
            FirestoreLeaderboardDocument(
                id = "lb_premium_lower",
                userId = "uid_premium",
                creatorName = "Premium Creator",
                creatorHandle = "@prem_creator",
                category = "DRAWING",
                score = 92.5,
                competitionsWon = 1L,
                membershipTier = "PREMIUM",
                publicVisible = true
            ),
            FirestoreLeaderboardDocument(
                id = "lb_free_higher",
                userId = "uid_free",
                creatorName = "Free Champion",
                creatorHandle = "@free_champ",
                category = "DRAWING",
                score = 98.8,
                competitionsWon = 3L,
                membershipTier = "FREE",
                publicVisible = true
            ),
            FirestoreLeaderboardDocument(
                id = "lb_hidden_draft",
                userId = "uid_hidden",
                creatorName = "Hidden Draft",
                creatorHandle = "@hidden",
                category = "DRAWING",
                score = 999.0,
                competitionsWon = 99L,
                membershipTier = "PREMIUM",
                publicVisible = false
            )
        )

        val ranked = FirestoreCommunityAndMembershipMappers.rankCloudLeaderboard(docs)
        assertEquals(2, ranked.size)
        // Free Champion (98.8) MUST outrank Premium Creator (92.5)
        assertEquals("uid_free", ranked[0].userId)
        assertEquals(1, ranked[0].rank)
        assertEquals(MembershipTier.FREE, ranked[0].membershipTier)

        // Premium Creator gets visual badge metadata only, rank #2
        assertEquals("uid_premium", ranked[1].userId)
        assertEquals(2, ranked[1].rank)
        assertEquals(MembershipTier.PREMIUM, ranked[1].membershipTier)
    }

    // =========================================================================
    // 3. Notifications (6 Categories, Read/Unread, Preferences)
    // =========================================================================

    @Test
    fun notifications_mapAllSixCoreCategoriesAndRespectPreferences() {
        val now = 1_760_000_600_000L
        val fiveMinutesAgo = Timestamp(Date(now - 5 * 60 * 1000L))
        val types = listOf(
            NotificationType.REGISTRATION,
            NotificationType.SUBMISSION,
            NotificationType.NEW_COMPETITION,
            NotificationType.DEADLINE,
            NotificationType.WINNER,
            NotificationType.CERTIFICATE
        )

        val mapped = types.mapIndexed { idx, type ->
            FirestoreCommunityAndMembershipMappers.toDomainNotification(
                doc = FirestoreNotificationDocument(
                    id = "notif_$idx",
                    userId = "uid_alice",
                    type = type.name,
                    title = "Event ${type.displayLabel}",
                    message = "Cloud notification body for ${type.name}",
                    unread = idx % 2 == 0,
                    opensWinnersGallery = type == NotificationType.WINNER,
                    createdAt = fiveMinutesAgo,
                    updatedAt = fiveMinutesAgo
                ),
                nowMillis = now
            )
        }

        assertEquals(6, mapped.size)
        assertEquals("5m ago", mapped.first().timestampLabel)
        assertEquals(3, mapped.count { it.isUnread })

        val prefs = NotificationPreferences(
            deadlineReminders = false,
            winnerAndCertificates = true
        )
        assertFalse(prefs.isEnabledFor(NotificationType.DEADLINE))
        assertTrue(prefs.isEnabledFor(NotificationType.WINNER))
        assertTrue(prefs.isEnabledFor(NotificationType.CERTIFICATE))
    }

    // =========================================================================
    // 4. Activity Feed Artworks, Public Artist Derivation & Like Receipts
    // =========================================================================

    @Test
    fun activityFeed_derivesArtistsFromRealCloudRecordsAndBuildsAtomicLikeReceipt() {
        val now = 1_760_000_000_000L
        val artDoc = FirestoreArtworkDocument(
            id = "art_01",
            userId = "uid_kiran",
            artistName = "Kiran Rao",
            artistHandle = "@kiran_draws",
            artistTier = "PREMIUM",
            title = "Neon Rain Street",
            competitionTitle = "Urban Ink Challenge",
            category = "DRAWING",
            bannerPreset = "DRAWING",
            imageUrl = "https://storage.googleapis.com/talentverse/art_01.png",
            likeCount = 18L,
            featured = true,
            trending = true,
            published = true,
            createdAt = Timestamp(Date(now - 2 * 60 * 60 * 1000L)),
            updatedAt = Timestamp(Date(now - 2 * 60 * 60 * 1000L))
        )

        val artwork = FirestoreCommunityAndMembershipMappers.toDomainArtwork(artDoc, now)
        assertEquals("art_01", artwork.id)
        assertEquals("https://storage.googleapis.com/talentverse/art_01.png", artwork.imageUrl)
        assertEquals("2h ago", artwork.timestampLabel)
        assertEquals(18, artwork.likeCount)
        assertTrue(artwork.isFeatured)
        assertTrue(artwork.isTrending)

        val artists = FirestoreCommunityAndMembershipMappers.derivePublicArtistsFromCloud(
            leaderboard = emptyList(),
            winners = emptyList(),
            artworks = listOf(artwork)
        )
        assertEquals(1, artists.size)
        assertEquals("uid_kiran", artists.first().id)
        assertEquals("Neon Rain Street", artists.first().featuredWorkTitle)
        assertEquals("https://storage.googleapis.com/talentverse/art_01.png", artists.first().featuredWorkImageUrl)

        val receipt = FirestoreCommunityAndMembershipMappers.toArtworkLikeReceiptPayload(
            userId = "uid_bob",
            artworkId = "art_01"
        )
        assertEquals("uid_bob", receipt["userId"])
        assertEquals("art_01", receipt["artworkId"])
        assertNotNull(receipt["createdAt"])
    }

    // =========================================================================
    // 5. Premium Membership Lifecycle (₹29/month) & Creator Analytics
    // =========================================================================

    @Test
    fun premiumMembership_evaluatesActiveExpiredCancelledAndNullStatesAccurately() {
        val now = 1_760_000_000_000L
        val pastStart = Timestamp(Date(now - 10L * 24 * 60 * 60 * 1000L))
        val futureExpiry = Timestamp(Date(now + 20L * 24 * 60 * 60 * 1000L))
        val pastExpiry = Timestamp(Date(now - 2L * 24 * 60 * 60 * 1000L))

        // 1. Null doc -> Free / Inactive
        val freeSummary = FirestoreCommunityAndMembershipMappers.toMembershipStatusSummary(
            doc = null,
            historyDocs = emptyList(),
            nowMillis = now
        )
        assertEquals(MembershipTier.FREE, freeSummary.effectiveTier)
        assertEquals(MembershipLifecycleStatus.INACTIVE, freeSummary.lifecycleStatus)
        assertFalse(freeSummary.isActivePremium)

        // 2. Active non-expired Premium with billing history -> Unlocked
        val activeSummary = FirestoreCommunityAndMembershipMappers.toMembershipStatusSummary(
            doc = FirestoreMembershipDocument(
                id = "uid_alice",
                userId = "uid_alice",
                tier = "PREMIUM",
                status = "ACTIVE",
                monthlyPriceInr = 29L,
                autoRenew = true,
                startedAt = pastStart,
                expiresAt = futureExpiry,
                createdAt = pastStart
            ),
            historyDocs = listOf(
                FirestoreMembershipHistoryDocument(
                    id = "h_1",
                    userId = "uid_alice",
                    eventType = "RENEWAL",
                    status = "ACTIVE",
                    amountDisplay = "₹29",
                    periodStart = pastStart,
                    periodEnd = futureExpiry,
                    createdAt = pastStart
                )
            ),
            nowMillis = now
        )
        assertEquals(MembershipTier.PREMIUM, activeSummary.effectiveTier)
        assertEquals(MembershipLifecycleStatus.ACTIVE, activeSummary.lifecycleStatus)
        assertTrue(activeSummary.isActivePremium)
        assertEquals("₹29/month", activeSummary.priceDisplay)
        assertEquals(1, activeSummary.history.size)
        assertNotNull(activeSummary.startedAtLabel)
        assertNotNull(activeSummary.expiresAtLabel)

        // 3. Expired timestamp even if status field still says ACTIVE -> Downgraded to FREE / EXPIRED
        val expiredSummary = FirestoreCommunityAndMembershipMappers.toMembershipStatusSummary(
            doc = FirestoreMembershipDocument(
                id = "uid_alice",
                userId = "uid_alice",
                tier = "PREMIUM",
                status = "ACTIVE",
                startedAt = pastStart,
                expiresAt = pastExpiry,
                createdAt = pastStart
            ),
            historyDocs = emptyList(),
            nowMillis = now
        )
        assertEquals(MembershipTier.FREE, expiredSummary.effectiveTier)
        assertEquals(MembershipLifecycleStatus.EXPIRED, expiredSummary.lifecycleStatus)
        assertFalse(expiredSummary.isActivePremium)

        // 4. Cancelled membership -> FREE / CANCELLED
        val cancelledSummary = FirestoreCommunityAndMembershipMappers.toMembershipStatusSummary(
            doc = FirestoreMembershipDocument(
                id = "uid_alice",
                userId = "uid_alice",
                tier = "PREMIUM",
                status = "CANCELLED",
                startedAt = pastStart,
                expiresAt = futureExpiry
            ),
            historyDocs = emptyList(),
            nowMillis = now
        )
        assertEquals(MembershipTier.FREE, cancelledSummary.effectiveTier)
        assertEquals(MembershipLifecycleStatus.CANCELLED, cancelledSummary.lifecycleStatus)
        assertFalse(cancelledSummary.isActivePremium)
    }

    @Test
    fun creatorAnalytics_computesRealMetricsFromFirestoreRecords() {
        val profile = CreatorProfile(
            displayName = "Aarav Sen",
            handle = "@aarav",
            bio = "Creator",
            city = "Pune",
            primaryDiscipline = CompetitionCategory.DRAWING,
            joinedLabel = "Member since 2026",
            membershipTier = MembershipTier.PREMIUM,
            selectedProfileTheme = ProfileThemePreset.MIDNIGHT_AURORA,
            certificates = listOf(
                AchievementCertificate(
                    id = "c1",
                    title = "Verified Winner",
                    competitionTitle = "Monsoon Watercolor",
                    category = CompetitionCategory.DRAWING,
                    issuedDateLabel = "Nov 2026",
                    badgeLabel = "1st Place",
                    verificationCode = "TV-CERT-001",
                    isRevoked = false
                ),
                AchievementCertificate(
                    id = "c2",
                    title = "Revoked Entry",
                    competitionTitle = "Old Event",
                    category = CompetitionCategory.SINGING,
                    issuedDateLabel = "Oct 2026",
                    badgeLabel = "Revoked",
                    verificationCode = "TV-CERT-002",
                    isRevoked = true
                )
            )
        )
        val submissions = listOf(
            UserSubmission(
                id = "s1",
                competitionId = "comp_1",
                competitionTitle = "Monsoon Watercolor",
                category = CompetitionCategory.DRAWING,
                entryTitle = "Lanterns",
                submittedAtLabel = "Nov 1",
                status = SubmissionStatus.APPROVED,
                creatorNotes = "Note"
            ),
            UserSubmission(
                id = "s2",
                competitionId = "comp_2",
                competitionTitle = "Acoustic Nights",
                category = CompetitionCategory.SINGING,
                entryTitle = "Rain Song",
                submittedAtLabel = "Nov 2",
                status = SubmissionStatus.PENDING_REVIEW,
                creatorNotes = "Note"
            )
        )
        val artwork = FirestoreCommunityAndMembershipMappers.toDomainArtwork(
            FirestoreArtworkDocument(
                id = "art_1",
                userId = "uid_aarav",
                artistName = "Aarav Sen",
                artistHandle = "@aarav",
                title = "Lanterns",
                category = "DRAWING",
                bannerPreset = "DRAWING",
                likeCount = 27L,
                published = true
            )
        )
        val leaderboard = FirestoreCommunityAndMembershipMappers.rankCloudLeaderboard(
            listOf(
                FirestoreLeaderboardDocument(
                    id = "lb_1",
                    userId = "uid_aarav",
                    creatorName = "Aarav Sen",
                    creatorHandle = "@aarav",
                    category = "DRAWING",
                    score = 96.5,
                    competitionsWon = 1L,
                    publicVisible = true
                )
            )
        )

        val snapshot = FirestoreCommunityAndMembershipMappers.computeCreatorAnalytics(
            userId = "uid_aarav",
            profile = profile,
            registrations = listOf(
                CompetitionRegistration(
                    registrationId = "r1",
                    competitionId = "comp_1",
                    competitionName = "Monsoon Watercolor",
                    competitionCategory = CompetitionCategory.DRAWING,
                    competitionTopic = "Rain",
                    participantName = "Aarav Sen",
                    emailAddress = "aarav@example.com",
                    phoneNumber = "+919876543210",
                    submissionDeadline = "Nov 10",
                    registrationDateLabel = "Nov 1",
                    registeredAtEpochMillis = 1_760_000_000_000L
                )
            ),
            submissions = submissions,
            artworks = listOf(artwork),
            leaderboard = leaderboard
        )

        assertEquals(1, snapshot.totalRegistrations)
        assertEquals(2, snapshot.totalSubmissions)
        assertEquals(1, snapshot.approvedSubmissions)
        assertEquals(1, snapshot.pendingSubmissions)
        assertEquals(50, snapshot.approvalRatePercent)
        assertEquals(1, snapshot.totalCertificates) // excludes revoked certificate
        assertEquals(27, snapshot.totalCommunityLikes)
        assertEquals(1, snapshot.bestLeaderboardRank)
        assertEquals(96.5, snapshot.bestLeaderboardScore ?: 0.0, 0.001)
        assertEquals(2, snapshot.categoryBreakdown.size)
        assertNull(
            FirestoreCommunityAndMembershipMappers.computeCreatorAnalytics(
                userId = "uid_nobody",
                profile = profile.copy(handle = "@nobody"),
                registrations = emptyList(),
                submissions = emptyList(),
                artworks = emptyList(),
                leaderboard = emptyList()
            ).bestLeaderboardRank
        )
    }

    private fun sampleCompetition(id: String, category: CompetitionCategory): Competition =
        Competition(
            id = id,
            title = "TalentVerse Showcase",
            subtitle = "Creative challenge",
            category = category,
            description = "Open free creative competition for TalentVerse creators.",
            topic = "Original Expression",
            registrationDeadline = "Dec 20, 2026",
            submissionDeadline = "Dec 28, 2026",
            totalSlots = 100,
            availableSlots = 60,
            status = CompetitionStatus.REGISTRATION_OPEN,
            bannerImage = category.defaultBannerRes,
            recognitionHighlight = "Official Certificate",
            rules = listOf("Original work only"),
            eligibility = listOf("Open to all creators"),
            hostName = "TalentVerse Curators",
            deadlineLabel = "Dec 28, 2026",
            scheduleDateLabel = "Dec 2026",
            specs = emptyList(),
            judgingCriteria = emptyList(),
            tags = listOf("showcase")
        )
}
