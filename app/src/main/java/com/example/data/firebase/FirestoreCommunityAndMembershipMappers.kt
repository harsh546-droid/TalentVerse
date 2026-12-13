package com.example.data.firebase

import com.example.data.model.AppNotification
import com.example.data.model.CategoryPerformanceBreakdown
import com.example.data.model.CommunityArtworkItem
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionRegistration
import com.example.data.model.CreatorAnalyticsSnapshot
import com.example.data.model.CreatorProfile
import com.example.data.model.LeaderboardEntry
import com.example.data.model.LeaderboardRanker
import com.example.data.model.MembershipHistoryEntry
import com.example.data.model.MembershipLifecycleStatus
import com.example.data.model.MembershipStatusSummary
import com.example.data.model.MembershipTier
import com.example.data.model.NotificationType
import com.example.data.model.PublicArtistProfile
import com.example.data.model.SubmissionStatus
import com.example.data.model.UserSubmission
import com.example.data.model.WinnerEntry
import com.google.firebase.firestore.FieldValue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Pure mappers and validated Firestore payload builders for Phase 6 collections:
 * - `/winners/{winnerId}`
 * - `/leaderboard/{entryId}`
 * - `/notifications/{notificationId}`
 * - `/artworks/{artworkId}` & `/artworks/{artworkId}/likes/{likerUid}`
 * - `/memberships/{userId}` & `/memberships/{userId}/history/{historyId}`
 *
 * All payload keys strictly match `firestore.rules` `hasValid*Keys()` and `isValid*()` helpers 1:1.
 */
object FirestoreCommunityAndMembershipMappers {

    // =========================================================================
    // 1. Winners & Hall of Fame
    // =========================================================================

    fun toDomainWinner(
        doc: FirestoreWinnerDocument,
        competitionTitlesById: Map<String, String> = emptyMap()
    ): WinnerEntry {
        val category = doc.resolvedCategory()
        val parsedRank = doc.rank?.toInt()?.coerceIn(1, 100)
            ?: parseRankFromPlacement(doc.placement)
        val resolvedCompTitle = doc.competitionTitle?.trim()?.takeIf { it.isNotBlank() }
            ?: competitionTitlesById[doc.competitionId]
            ?: "TalentVerse Competition"
        val resolvedCitation = doc.judgeCitation?.trim()?.takeIf { it.isNotBlank() }
            ?: doc.summary.trim().ifBlank { "Official TalentVerse jury recognition." }
        return WinnerEntry(
            id = doc.id,
            rank = parsedRank,
            competitionTitle = resolvedCompTitle,
            category = category,
            winnerName = doc.creatorName.trim().ifBlank { "TalentVerse Winner" },
            winnerHandle = normalizeHandle(doc.creatorHandle, doc.creatorName),
            city = doc.city?.trim()?.takeIf { it.isNotBlank() } ?: "Global Community",
            entryTitle = doc.title.trim().ifBlank { "Winning Entry" },
            entrySummary = doc.summary.trim().ifBlank { "Official competition winner entry." },
            judgeCitation = resolvedCitation,
            imageRes = category.defaultBannerRes,
            applauseCount = doc.applauseCount.coerceAtLeast(0L).toInt(),
            seasonLabel = doc.seasonLabel.trim().ifBlank { "Season 5" },
            membershipTier = doc.resolvedMembershipTier(),
            juryScore = doc.juryScore?.coerceIn(0.0, 1000000.0) ?: 95.0,
            userId = doc.userId.takeIf { it.isNotBlank() },
            competitionId = doc.competitionId.takeIf { it.isNotBlank() },
            imageUrl = doc.imageUrl?.trim()?.takeIf { it.startsWith("https://") },
            createdAtEpochMillis = doc.createdAt?.toDate()?.time ?: 0L
        )
    }

    fun toWinnerCreatePayload(
        competition: Competition,
        winnerUserId: String,
        creatorName: String,
        creatorHandle: String,
        entryTitle: String,
        summary: String,
        declaredByAdminUid: String,
        placement: String = "1st Place",
        rank: Int = 1,
        seasonLabel: String = "Season 5",
        city: String? = null,
        judgeCitation: String? = null,
        juryScore: Double? = null,
        membershipTier: MembershipTier = MembershipTier.FREE,
        submissionId: String? = null,
        imageUrl: String? = null,
        published: Boolean = true
    ): Map<String, Any> {
        val safeName = creatorName.trim().ifBlank { "TalentVerse Winner" }.take(80)
        val safeHandle = normalizeHandle(creatorHandle, safeName).take(40)
        val safeTitle = entryTitle.trim().ifBlank { "Winning Entry" }.take(120)
        val safeSummary = summary.trim().take(600)
        val safePlacement = placement.trim().ifBlank { "1st Place" }.take(60)
        val safeSeason = seasonLabel.trim().ifBlank { "Season 5" }.take(40)
        val safeCompTitle = competition.title.trim().take(140)
        val safeImageUrl = imageUrl?.trim()?.takeIf { it.startsWith("https://") && it.length in 8..1024 }
        val safeCitation = judgeCitation?.trim()?.takeIf { it.isNotBlank() }?.take(600)
        val safeCity = city?.trim()?.takeIf { it.isNotBlank() }?.take(120)
        val safeSubmissionId = submissionId?.trim()?.takeIf { it.matches(VALID_ID_REGEX) }

        return buildMap {
            put("competitionId", competition.id)
            if (safeCompTitle.isNotBlank()) put("competitionTitle", safeCompTitle)
            if (safeSubmissionId != null) put("submissionId", safeSubmissionId)
            put("userId", winnerUserId.trim())
            put("creatorName", safeName)
            put("creatorHandle", safeHandle)
            if (safeCity != null) put("city", safeCity)
            put("title", safeTitle)
            put("category", competition.category.name)
            put("placement", safePlacement)
            put("rank", rank.coerceIn(1, 100))
            put("seasonLabel", safeSeason)
            put("summary", safeSummary)
            if (safeCitation != null) put("judgeCitation", safeCitation)
            if (juryScore != null) put("juryScore", juryScore.coerceIn(0.0, 1000000.0))
            put("membershipTier", membershipTier.name)
            put("bannerPreset", competition.category.name)
            if (safeImageUrl != null) put("imageUrl", safeImageUrl)
            put("applauseCount", 0)
            put("published", published)
            put("declaredBy", declaredByAdminUid)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
    }

    // =========================================================================
    // 2. Leaderboard (Strictly Performance-Ranked — Never Boosted by Premium)
    // =========================================================================

    fun toDomainLeaderboardEntry(doc: FirestoreLeaderboardDocument): LeaderboardEntry {
        val category = doc.resolvedCategory()
        return LeaderboardEntry(
            id = doc.id,
            rank = 0,
            creatorName = doc.creatorName.trim().ifBlank { "TalentVerse Creator" },
            username = normalizeHandle(doc.creatorHandle, doc.creatorName),
            city = doc.city?.trim()?.takeIf { it.isNotBlank() } ?: "Global Community",
            category = category,
            membershipTier = doc.resolvedMembershipTier(),
            competitionScore = doc.score.coerceAtLeast(0.0),
            competitionsEntered = (doc.competitionsEntered ?: maxOf(doc.competitionsWon, 1L))
                .coerceAtLeast(0L).toInt(),
            winsCount = doc.competitionsWon.coerceAtLeast(0L).toInt(),
            certificatesCount = (doc.certificatesCount ?: doc.competitionsWon)
                .coerceAtLeast(0L).toInt(),
            signatureWorkTitle = doc.signatureWorkTitle?.trim()?.takeIf { it.isNotBlank() }
                ?: "${category.shortTitle} Showcase",
            userId = doc.userId.takeIf { it.isNotBlank() },
            seasonLabel = doc.seasonLabel.trim().ifBlank { "Season 5" }
        )
    }

    fun rankCloudLeaderboard(docs: List<FirestoreLeaderboardDocument>): List<LeaderboardEntry> {
        val visible = docs
            .filter { it.publicVisible }
            .map { toDomainLeaderboardEntry(it) }
        return LeaderboardRanker.rankByPerformance(visible)
    }

    fun toLeaderboardCreatePayload(
        userId: String,
        creatorName: String,
        creatorHandle: String,
        category: CompetitionCategory,
        score: Double,
        competitionsWon: Int,
        updatedByAdminUid: String,
        competitionsEntered: Int = maxOf(competitionsWon, 1),
        certificatesCount: Int = competitionsWon,
        city: String? = null,
        signatureWorkTitle: String? = null,
        membershipTier: MembershipTier = MembershipTier.FREE,
        seasonLabel: String = "Season 5",
        publicVisible: Boolean = true
    ): Map<String, Any> {
        val safeName = creatorName.trim().ifBlank { "TalentVerse Creator" }.take(80)
        val safeHandle = normalizeHandle(creatorHandle, safeName).take(40)
        val safeCity = city?.trim()?.takeIf { it.isNotBlank() }?.take(120)
        val safeWork = signatureWorkTitle?.trim()?.takeIf { it.isNotBlank() }?.take(140)
        return buildMap {
            put("userId", userId.trim())
            put("creatorName", safeName)
            put("creatorHandle", safeHandle)
            if (safeCity != null) put("city", safeCity)
            put("category", category.name)
            put("score", score.coerceIn(0.0, 1000000.0))
            put("competitionsEntered", competitionsEntered.coerceIn(0, 10000))
            put("competitionsWon", competitionsWon.coerceIn(0, 10000))
            put("certificatesCount", certificatesCount.coerceIn(0, 10000))
            if (safeWork != null) put("signatureWorkTitle", safeWork)
            put("membershipTier", membershipTier.name)
            put("seasonLabel", seasonLabel.trim().ifBlank { "Season 5" }.take(40))
            put("publicVisible", publicVisible)
            put("updatedBy", updatedByAdminUid)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
    }

    // =========================================================================
    // 3. Notifications (Strictly Recipient-Owned)
    // =========================================================================

    fun toDomainNotification(
        doc: FirestoreNotificationDocument,
        nowMillis: Long = System.currentTimeMillis()
    ): AppNotification {
        val createdMillis = doc.createdAt?.toDate()?.time ?: nowMillis
        val resolvedCategory = doc.targetCategory?.let { raw ->
            CompetitionCategory.entries.firstOrNull { it.name == raw }
        }
        val channelLabel = when (doc.deliveryChannel) {
            "FCM_PUSH" -> "Cloud Push (FCM)"
            else -> "Cloud Firestore"
        }
        return AppNotification(
            id = doc.id,
            type = doc.resolvedType(),
            title = doc.title.trim(),
            message = doc.message.trim(),
            timestampLabel = formatRelativeTimeLabel(createdMillis, nowMillis),
            isUnread = doc.unread,
            targetCompetitionId = doc.targetCompetitionId?.takeIf { it.isNotBlank() },
            targetCategory = resolvedCategory,
            opensWinnersGallery = doc.opensWinnersGallery,
            opensProfileTab = doc.opensProfileTab?.toInt()?.coerceIn(0, 3),
            opensPremiumScreen = doc.opensPremiumScreen,
            opensExploreScreen = doc.opensExploreScreen,
            createdAtEpochMillis = createdMillis,
            dateTimeLabel = formatDateTimeLabel(createdMillis),
            deliveryChannelLabel = channelLabel
        )
    }

    fun toNotificationCreatePayload(
        recipientUserId: String,
        type: NotificationType,
        title: String,
        message: String,
        targetCompetitionId: String? = null,
        targetCategory: CompetitionCategory? = null,
        opensWinnersGallery: Boolean = false,
        opensProfileTab: Int? = null,
        opensPremiumScreen: Boolean = false,
        opensExploreScreen: Boolean = false,
        deliveryChannel: String = "FIRESTORE_IN_APP"
    ): Map<String, Any> {
        val safeCompId = targetCompetitionId?.trim()?.takeIf { it.matches(VALID_ID_REGEX) }
        val safeChannel = if (deliveryChannel == "FCM_PUSH") "FCM_PUSH" else "FIRESTORE_IN_APP"
        return buildMap {
            put("userId", recipientUserId.trim())
            put("type", type.name)
            put("title", title.trim().ifBlank { type.displayLabel }.take(140))
            put("message", message.trim().ifBlank { type.displayLabel }.take(600))
            put("unread", true)
            if (safeCompId != null) put("targetCompetitionId", safeCompId)
            if (targetCategory != null) put("targetCategory", targetCategory.name)
            put("opensWinnersGallery", opensWinnersGallery)
            if (opensProfileTab != null) put("opensProfileTab", opensProfileTab.coerceIn(0, 3))
            put("opensPremiumScreen", opensPremiumScreen)
            put("opensExploreScreen", opensExploreScreen)
            put("deliveryChannel", safeChannel)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }
    }

    // =========================================================================
    // 4. Community Artworks & Activity Feed (Atomic Single-Like)
    // =========================================================================

    fun toDomainArtwork(
        doc: FirestoreArtworkDocument,
        nowMillis: Long = System.currentTimeMillis()
    ): CommunityArtworkItem {
        val category = doc.resolvedCategory()
        val createdMillis = doc.createdAt?.toDate()?.time ?: nowMillis
        val safeImageUrl = doc.imageUrl?.trim()?.takeIf { it.startsWith("https://") }
        return CommunityArtworkItem(
            id = doc.id,
            title = doc.title.trim().ifBlank { "Community Artwork" },
            description = doc.description?.trim()?.takeIf { it.isNotBlank() }
                ?: "Published creative entry from TalentVerse ${category.title}.",
            artistId = doc.userId.ifBlank { doc.id },
            artistName = doc.artistName.trim().ifBlank { "TalentVerse Creator" },
            artistUsername = normalizeHandle(doc.artistHandle, doc.artistName),
            artistTier = doc.resolvedArtistTier(),
            category = category,
            imageRes = category.defaultBannerRes,
            imageUrl = safeImageUrl,
            localFilePath = safeImageUrl,
            competitionTitle = doc.competitionTitle?.trim()?.takeIf { it.isNotBlank() }
                ?: "${category.title} Showcase",
            likeCount = doc.likeCount.coerceAtLeast(0L).toInt(),
            isFeatured = doc.featured,
            isTrending = doc.trending || doc.likeCount >= 10L,
            timestampLabel = formatRelativeTimeLabel(createdMillis, nowMillis),
            createdAtEpochMillis = createdMillis
        )
    }

    fun toArtworkLikeReceiptPayload(
        userId: String,
        artworkId: String
    ): Map<String, Any> = mapOf(
        "userId" to userId,
        "artworkId" to artworkId,
        "createdAt" to FieldValue.serverTimestamp()
    )

    /**
     * Derives Featured / Public Artist cards purely from real Firestore records
     * (Leaderboard, Winners, and Published Community Artworks) without synthetic profiles.
     */
    fun derivePublicArtistsFromCloud(
        leaderboard: List<LeaderboardEntry>,
        winners: List<WinnerEntry>,
        artworks: List<CommunityArtworkItem>
    ): List<PublicArtistProfile> {
        val byKey = linkedMapOf<String, PublicArtistProfile>()

        leaderboard.forEach { entry ->
            val key = entry.userId?.takeIf { it.isNotBlank() } ?: entry.username.lowercase(Locale.US)
            val matchingArtwork = artworks.firstOrNull {
                it.artistId == key || it.artistUsername.equals(entry.username, ignoreCase = true)
            }
            byKey[key] = PublicArtistProfile(
                id = key,
                displayName = entry.creatorName,
                username = entry.username,
                city = entry.city,
                bio = "Ranked #${entry.rank} in ${entry.category.title} with ${entry.winsCount} verified win(s).",
                primaryDiscipline = entry.category,
                membershipTier = entry.membershipTier,
                isFeatured = entry.rank in 1..3 || (matchingArtwork?.isFeatured == true),
                competitionsEntered = entry.competitionsEntered,
                winsCount = entry.winsCount,
                certificatesCount = entry.certificatesCount,
                juryScore = entry.competitionScore,
                creativeInterests = listOf(entry.category.title, entry.seasonLabel),
                featuredWorkTitle = matchingArtwork?.title ?: entry.signatureWorkTitle,
                featuredWorkImageRes = matchingArtwork?.imageRes ?: entry.category.defaultBannerRes,
                featuredWorkImageUrl = matchingArtwork?.imageUrl
            )
        }

        winners.forEach { winner ->
            val key = winner.userId?.takeIf { it.isNotBlank() } ?: winner.winnerHandle.lowercase(Locale.US)
            if (!byKey.containsKey(key)) {
                byKey[key] = PublicArtistProfile(
                    id = key,
                    displayName = winner.winnerName,
                    username = winner.winnerHandle,
                    city = winner.city,
                    bio = winner.judgeCitation,
                    primaryDiscipline = winner.category,
                    membershipTier = winner.membershipTier,
                    isFeatured = winner.rank == 1,
                    competitionsEntered = 1,
                    winsCount = 1,
                    certificatesCount = 1,
                    juryScore = winner.juryScore,
                    creativeInterests = listOf(winner.category.title, winner.seasonLabel),
                    featuredWorkTitle = winner.entryTitle,
                    featuredWorkImageRes = winner.imageRes,
                    featuredWorkImageUrl = winner.imageUrl
                )
            }
        }

        artworks.forEach { art ->
            val key = art.artistId.takeIf { it.isNotBlank() } ?: art.artistUsername.lowercase(Locale.US)
            if (!byKey.containsKey(key)) {
                byKey[key] = PublicArtistProfile(
                    id = key,
                    displayName = art.artistName,
                    username = art.artistUsername,
                    city = "TalentVerse Community",
                    bio = art.description,
                    primaryDiscipline = art.category,
                    membershipTier = art.artistTier,
                    isFeatured = art.isFeatured,
                    competitionsEntered = 1,
                    winsCount = 0,
                    certificatesCount = 0,
                    juryScore = 0.0,
                    creativeInterests = listOf(art.category.title),
                    featuredWorkTitle = art.title,
                    featuredWorkImageRes = art.imageRes,
                    featuredWorkImageUrl = art.imageUrl
                )
            }
        }

        return byKey.values.sortedWith(
            compareByDescending<PublicArtistProfile> { it.isFeatured }
                .thenByDescending { it.juryScore }
                .thenByDescending { it.winsCount }
                .thenBy { it.displayName.lowercase(Locale.US) }
        )
    }

    // =========================================================================
    // 5. Server-Verified Premium Membership & Creator Analytics
    // =========================================================================

    fun toMembershipHistoryEntry(doc: FirestoreMembershipHistoryDocument): MembershipHistoryEntry {
        val createdMillis = doc.createdAt?.toDate()?.time ?: 0L
        val status = parseLifecycleStatus(doc.status)
        val startMillis = doc.periodStart?.toDate()?.time
        val endMillis = doc.periodEnd?.toDate()?.time
        val periodLabel = if (startMillis != null && endMillis != null) {
            "${formatDateLabel(startMillis)} – ${formatDateLabel(endMillis)}"
        } else if (endMillis != null) {
            "Valid until ${formatDateLabel(endMillis)}"
        } else {
            null
        }
        val prettyEvent = doc.eventType
            .replace('_', ' ')
            .lowercase(Locale.US)
            .replaceFirstChar { it.titlecase(Locale.US) }
        return MembershipHistoryEntry(
            id = doc.id,
            eventType = prettyEvent,
            planId = doc.planId.ifBlank { "talentverse_premium_monthly" },
            amountDisplay = doc.amountDisplay?.takeIf { it.isNotBlank() } ?: "₹29/month",
            status = status,
            billingProviderLabel = formatBillingProvider(doc.billingProvider),
            eventDateLabel = if (createdMillis > 0L) formatDateLabel(createdMillis) else "Pending timestamp",
            periodRangeLabel = periodLabel,
            createdAtEpochMillis = createdMillis
        )
    }

    fun toMembershipStatusSummary(
        doc: FirestoreMembershipDocument?,
        historyDocs: List<FirestoreMembershipHistoryDocument>,
        nowMillis: Long = System.currentTimeMillis()
    ): MembershipStatusSummary {
        val mappedHistory = historyDocs
            .map { toMembershipHistoryEntry(it) }
            .sortedByDescending { it.createdAtEpochMillis }

        if (doc == null) {
            return MembershipStatusSummary(
                effectiveTier = MembershipTier.FREE,
                lifecycleStatus = MembershipLifecycleStatus.INACTIVE,
                isServerVerified = false,
                verificationNotice = "Free Plan active. Premium Membership (₹29/month) is optional and activated only after server-verified Google Play Billing confirmation.",
                history = mappedHistory
            )
        }

        val startedMillis = (doc.startedAt ?: doc.createdAt)?.toDate()?.time
        val expiresMillis = (doc.expiresAt ?: doc.currentPeriodEnd)?.toDate()?.time
        val rawStatus = parseLifecycleStatus(doc.status)
        val isExpiredByTime = expiresMillis != null && expiresMillis <= nowMillis

        val resolvedStatus = when {
            rawStatus == MembershipLifecycleStatus.ACTIVE && isExpiredByTime -> MembershipLifecycleStatus.EXPIRED
            else -> rawStatus
        }
        val effectiveTier = if (
            doc.resolvedTier() == MembershipTier.PREMIUM &&
            resolvedStatus == MembershipLifecycleStatus.ACTIVE
        ) {
            MembershipTier.PREMIUM
        } else {
            MembershipTier.FREE
        }

        val priceLabel = doc.monthlyPriceInr?.takeIf { it > 0L }?.let { "₹$it/month" } ?: "₹29/month"
        val notice = when (resolvedStatus) {
            MembershipLifecycleStatus.ACTIVE -> if (effectiveTier == MembershipTier.PREMIUM) {
                "Server-verified TalentVerse Premium is active. Visual profile perks, themes, and analytics are unlocked."
            } else {
                "Account verified on Free Plan."
            }
            MembershipLifecycleStatus.EXPIRED ->
                "Your previous Premium cycle expired${expiresMillis?.let { " on ${formatDateLabel(it)}" } ?: ""}. Exclusive themes have reverted to Classic Studio until renewed via Google Play Billing."
            MembershipLifecycleStatus.CANCELLED ->
                "Premium subscription is cancelled. All core competitions remain 100% free."
            MembershipLifecycleStatus.INACTIVE ->
                "Free Plan active. Premium Membership ($priceLabel) is verified strictly via backend Google Play Billing."
        }

        return MembershipStatusSummary(
            effectiveTier = effectiveTier,
            lifecycleStatus = resolvedStatus,
            planId = doc.planId.ifBlank { "talentverse_premium_monthly" },
            priceDisplay = priceLabel,
            billingProviderLabel = formatBillingProvider(doc.billingProvider),
            startedAtLabel = startedMillis?.let { formatDateLabel(it) },
            expiresAtLabel = expiresMillis?.let { formatDateLabel(it) },
            startedAtEpochMillis = startedMillis,
            expiresAtEpochMillis = expiresMillis,
            autoRenew = doc.autoRenew == true && resolvedStatus == MembershipLifecycleStatus.ACTIVE,
            isServerVerified = true,
            verificationNotice = notice,
            history = mappedHistory
        )
    }

    fun computeCreatorAnalytics(
        userId: String?,
        profile: CreatorProfile,
        registrations: List<CompetitionRegistration>,
        submissions: List<UserSubmission>,
        artworks: List<CommunityArtworkItem>,
        leaderboard: List<LeaderboardEntry>
    ): CreatorAnalyticsSnapshot {
        val approved = submissions.count {
            it.status == SubmissionStatus.APPROVED || it.status == SubmissionStatus.EVALUATED
        }
        val pending = submissions.count { it.status.isPending }
        val rejected = submissions.count { it.status == SubmissionStatus.REJECTED }
        val approvalRate = if (submissions.isEmpty()) 0 else ((approved * 100.0) / submissions.size).toInt()

        val ownArtworks = artworks.filter { art ->
            (userId != null && art.artistId == userId) ||
                art.artistUsername.equals(profile.handle, ignoreCase = true)
        }
        val totalLikes = ownArtworks.sumOf { it.likeCount }

        val ownLeaderboard = leaderboard.filter { entry ->
            (userId != null && entry.userId == userId) ||
                entry.username.equals(profile.handle, ignoreCase = true)
        }
        val bestEntry = ownLeaderboard.minByOrNull { it.rank.takeIf { r -> r > 0 } ?: Int.MAX_VALUE }

        val breakdown = CompetitionCategory.entries.map { category ->
            val inCategory = submissions.filter { it.category == category }
            CategoryPerformanceBreakdown(
                category = category,
                entriesCount = inCategory.size,
                approvedCount = inCategory.count {
                    it.status == SubmissionStatus.APPROVED || it.status == SubmissionStatus.EVALUATED
                }
            )
        }.filter { it.entriesCount > 0 }
            .sortedByDescending { it.entriesCount }

        val topCategory = breakdown.firstOrNull()?.category
            ?: registrations.groupingBy { it.competitionCategory }.eachCount().maxByOrNull { it.value }?.key

        return CreatorAnalyticsSnapshot(
            totalRegistrations = registrations.size,
            totalSubmissions = submissions.size,
            approvedSubmissions = approved,
            pendingSubmissions = pending,
            rejectedSubmissions = rejected,
            approvalRatePercent = approvalRate,
            totalCertificates = profile.certificates.count { !it.isRevoked },
            totalCommunityLikes = totalLikes,
            publishedArtworksCount = ownArtworks.size,
            bestLeaderboardRank = bestEntry?.rank?.takeIf { it > 0 },
            bestLeaderboardScore = bestEntry?.competitionScore,
            topDiscipline = topCategory,
            categoryBreakdown = breakdown
        )
    }

    // =========================================================================
    // Formatting & Parsing Helpers
    // =========================================================================

    private fun parseRankFromPlacement(placement: String): Int {
        val digits = Regex("\\d+").find(placement)?.value?.toIntOrNull()
        return (digits ?: 1).coerceIn(1, 100)
    }

    private fun parseLifecycleStatus(raw: String): MembershipLifecycleStatus =
        when (raw.uppercase(Locale.US)) {
            "ACTIVE" -> MembershipLifecycleStatus.ACTIVE
            "EXPIRED" -> MembershipLifecycleStatus.EXPIRED
            "CANCELLED", "CANCELED" -> MembershipLifecycleStatus.CANCELLED
            else -> MembershipLifecycleStatus.INACTIVE
        }

    private fun formatBillingProvider(raw: String): String = when (raw.uppercase(Locale.US)) {
        "GOOGLE_PLAY_BILLING" -> "Google Play Billing"
        else -> raw.ifBlank { "Google Play Billing" }
    }

    private fun normalizeHandle(rawHandle: String, fallbackName: String): String {
        val cleaned = rawHandle.trim().removePrefix("@").replace(Regex("\\s+"), "")
        return if (cleaned.isNotBlank()) {
            "@$cleaned"
        } else {
            val slug = fallbackName.lowercase(Locale.US).replace(Regex("[^a-z0-9._]"), "").ifBlank { "creator" }
            "@$slug"
        }
    }

    fun formatDateLabel(epochMillis: Long): String =
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(epochMillis))

    fun formatDateTimeLabel(epochMillis: Long): String =
        SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).format(Date(epochMillis))

    fun formatRelativeTimeLabel(eventMillis: Long, nowMillis: Long): String {
        val diff = (nowMillis - eventMillis).coerceAtLeast(0L)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
        val hours = TimeUnit.MILLISECONDS.toHours(diff)
        val days = TimeUnit.MILLISECONDS.toDays(diff)
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days < 7 -> "${days}d ago"
            else -> formatDateLabel(eventMillis)
        }
    }

    private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
}
