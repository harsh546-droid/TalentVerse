package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdPlacementId
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.MembershipTier
import com.example.data.model.PublicArtistProfile
import com.example.data.model.WinnerEntry
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CompetitionListCard
import com.example.ui.components.FeaturedCompetitionCard
import com.example.ui.components.MyCompetitionRegistrationCard
import com.example.ui.components.PremiumMemberBadge
import com.example.ui.components.PremiumVisibilityCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TalentVerseBannerAdSlot
import com.example.ui.components.categoryAccentColor
import com.example.ui.components.categoryIcon
import com.example.ui.theme.TalentVerseThemeExtras
import com.example.viewmodel.TalentVerseUiState

@Composable
fun HomeScreen(
    uiState: TalentVerseUiState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenExplore: (CompetitionCategory?) -> Unit,
    onOpenCompetition: (Competition) -> Unit,
    onOpenWinnersGallery: () -> Unit,
    onToggleBookmark: (String) -> Unit,
    onToggleReminder: (String) -> Unit,
    onOpenMyCompetitions: () -> Unit = {},
    onOpenSubmission: (String) -> Unit = {},
    onOpenMySubmissions: () -> Unit = {},
    onLikeArtwork: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val firstName = uiState.profile.displayName.substringBefore(" ")
    var inspectedArtist by remember { mutableStateOf<PublicArtistProfile?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("home_scroll_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Welcome Header & Quick Actions
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_talentverse_logo_1797047404542),
                            contentDescription = stringResource(id = R.string.app_name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Column {
                            Text(
                                text = stringResource(id = R.string.home_welcome_eyebrow),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "TalentVerse",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            IconButton(
                                onClick = onToggleTheme,
                                modifier = Modifier.testTag("home_theme_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                    contentDescription = stringResource(id = R.string.action_toggle_theme),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            IconButton(
                                onClick = onOpenNotifications,
                                modifier = Modifier.testTag("home_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (uiState.unreadNotificationsCount > 0) {
                                            Badge(
                                                modifier = Modifier.testTag("home_notifications_badge"),
                                                containerColor = MaterialTheme.colorScheme.secondary,
                                                contentColor = MaterialTheme.colorScheme.onSecondary
                                            ) {
                                                Text(text = uiState.unreadNotificationsCount.toString())
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Notifications,
                                        contentDescription = stringResource(id = R.string.nav_notifications),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Editorial Welcome Hero Banner
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.10f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Welcome back, $firstName",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = stringResource(id = R.string.home_welcome_title),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(id = R.string.tagline),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { onOpenExplore(null) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("home_hero_explore_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Text(
                                        text = "Explore Competitions",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Featured Competitions Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = stringResource(id = R.string.home_featured),
                    subtitle = "Open creative spotlights curated this season",
                    actionLabel = stringResource(id = R.string.action_view_all),
                    onActionClick = { onOpenExplore(null) },
                    actionTestTag = "home_featured_view_all",
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(uiState.featuredCompetitions, key = { it.id }) { comp ->
                        FeaturedCompetitionCard(
                            competition = comp,
                            isBookmarked = comp.id in uiState.bookmarkedIds,
                            onClick = { onOpenCompetition(comp) },
                            onToggleBookmark = { onToggleBookmark(comp.id) }
                        )
                    }
                }
            }
        }

        // My Competitions Quick Overview (Joined & Confirmed)
        if (uiState.registrations.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeader(
                        title = stringResource(id = R.string.my_competitions_title),
                        subtitle = "Your active registrations & passes",
                        actionLabel = stringResource(id = R.string.action_view_all),
                        onActionClick = onOpenMyCompetitions,
                        actionTestTag = "home_my_competitions_view_all"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        uiState.registrations.take(2).forEach { registration ->
                            val linkedComp = uiState.competitionById(registration.competitionId)
                            val existingSub = uiState.submissionFor(registration.competitionId)
                            val canSubmit = linkedComp != null &&
                                existingSub == null &&
                                linkedComp.canAcceptSubmissions(System.currentTimeMillis())
                            MyCompetitionRegistrationCard(
                                registration = registration,
                                canSubmitEntry = canSubmit,
                                onOpenDetails = { linkedComp?.let(onOpenCompetition) },
                                onSubmitEntry = { onOpenSubmission(registration.competitionId) }
                            )
                        }
                    }
                }
            }
        }

        // Clearly Distinguished AdMob-Ready Banner Ad Slot
        item(key = "home_ad_banner") {
            TalentVerseBannerAdSlot(
                adConfig = uiState.adNetworkConfig,
                placementId = AdPlacementId.HOME_FEED_BANNER,
                membershipTier = uiState.profile.membershipTier,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // Competition Categories 2x2 Grid
        item {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeader(
                    title = stringResource(id = R.string.home_categories),
                    subtitle = "Choose your creative arena"
                )
                val categories = CompetitionCategory.entries
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (rowIndex in categories.indices step 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val first = categories[rowIndex]
                            val firstCount = uiState.competitions.count { it.category == first }
                            CategoryTileCard(
                                category = first,
                                count = firstCount,
                                onClick = { onOpenExplore(first) },
                                modifier = Modifier.weight(1f)
                            )
                            if (rowIndex + 1 < categories.size) {
                                val second = categories[rowIndex + 1]
                                val secondCount = uiState.competitions.count { it.category == second }
                                CategoryTileCard(
                                    category = second,
                                    count = secondCount,
                                    onClick = { onOpenExplore(second) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Upcoming Competitions
        item {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeader(
                    title = stringResource(id = R.string.home_upcoming),
                    subtitle = "Set reminders before submissions open",
                    actionLabel = "See All",
                    onActionClick = { onOpenExplore(null) }
                )
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    uiState.upcomingCompetitions.take(3).forEach { competition ->
                        CompetitionListCard(
                            competition = competition,
                            isBookmarked = competition.id in uiState.bookmarkedIds,
                            isReminded = competition.id in uiState.remindedIds,
                            onClick = { onOpenCompetition(competition) },
                            onToggleBookmark = { onToggleBookmark(competition.id) },
                            onToggleReminder = { onToggleReminder(competition.id) }
                        )
                    }
                }
            }
        }

        // Recent Winners Showcase
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = stringResource(id = R.string.home_recent_winners),
                    subtitle = "Standout artistry from Season 4",
                    actionLabel = "Gallery",
                    onActionClick = onOpenWinnersGallery,
                    actionTestTag = "home_winners_view_all",
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(uiState.winners.take(4), key = { it.id }) { winner ->
                        HomeWinnerPreviewCard(
                            winner = winner,
                            onClick = onOpenWinnersGallery
                        )
                    }
                }
            }
        }

        // Featured Artists & Premium Highlights
        item(key = "home_featured_artists") {
            HomeFeaturedArtistsSection(
                artists = uiState.featuredArtists,
                onInspectArtist = { inspectedArtist = it }
            )
        }

        // Trending & Featured Artwork Showcase (Single-Like Enforced)
        item(key = "home_trending_artworks") {
            HomeTrendingArtworkSection(
                artworks = uiState.trendingAndFeaturedArtworks,
                likedArtworkIds = uiState.likedArtworkIds,
                onLikeArtwork = onLikeArtwork,
                onInspectArtistById = { artistId ->
                    inspectedArtist = uiState.artistById(artistId) ?: uiState.publicArtists.firstOrNull()
                }
            )
        }

        // Live Community Activity Feed
        item(key = "home_activity_feed") {
            HomeActivityFeedSection(
                feedItems = uiState.activityFeed,
                onFeedItemClick = { feedItem ->
                    when {
                        feedItem.targetArtistId != null -> {
                            inspectedArtist = uiState.artistById(feedItem.targetArtistId)
                        }
                        feedItem.opensWinnersGallery -> onOpenWinnersGallery()
                        feedItem.opensProfileSubmissions -> onOpenMySubmissions()
                        feedItem.targetCompetitionId != null -> {
                            uiState.competitionById(feedItem.targetCompetitionId)?.let(onOpenCompetition)
                        }
                    }
                }
            )
        }

        // Bottom Explore CTA Banner
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("home_bottom_explore_cta")
                    .clickable { onOpenExplore(null) },
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ready to share your craft?",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Browse all ${uiState.competitions.size} competitions across 4 creative disciplines.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = stringResource(id = R.string.action_explore_all),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }

    if (inspectedArtist != null) {
        val currentArtist = uiState.artistById(inspectedArtist!!.id) ?: inspectedArtist!!
        PublicArtistProfileSheet(
            artist = currentArtist,
            onDismiss = { inspectedArtist = null },
            onExploreCategory = { category -> onOpenExplore(category) }
        )
    }
}

@Composable
private fun CategoryTileCard(
    category: CompetitionCategory,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = categoryAccentColor(category)
    Card(
        modifier = modifier
            .height(132.dp)
            .testTag("category_tile_${category.name.lowercase()}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = 0.12f), Color.Transparent)
                    )
                )
                .padding(14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.16f)
                    ) {
                        Box(
                            modifier = Modifier.size(38.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = categoryIcon(category),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = "$count live",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }

                Column {
                    Text(
                        text = category.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = category.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeWinnerPreviewCard(
    winner: WinnerEntry,
    onClick: () -> Unit
) {
    val extras = TalentVerseThemeExtras.colors
    val isPremium = winner.membershipTier == MembershipTier.PREMIUM
    val medalColor = when (winner.rank) {
        1 -> extras.medalGold
        2 -> extras.medalSilver
        else -> extras.medalBronze
    }

    val previewContent: @Composable () -> Unit = {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp)
            ) {
                Image(
                    painter = painterResource(id = winner.imageRes),
                    contentDescription = winner.entryTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0x220B0D14), Color(0xCC0B0D14))
                            )
                        )
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    shape = CircleShape,
                    color = Color(0xCC0E111A),
                    border = BorderStroke(1.dp, medalColor.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = medalColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "#${winner.rank} Place",
                            style = MaterialTheme.typography.labelSmall,
                            color = medalColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (isPremium) {
                    PremiumMemberBadge(
                        compact = true,
                        onDarkMedia = true,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                            .testTag("home_winner_premium_badge_${winner.id}")
                    )
                }
                CategoryBadge(
                    category = winner.category,
                    onDarkMedia = true,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                )
            }
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = winner.entryTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${winner.winnerName} • ${winner.city}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (isPremium) {
        PremiumVisibilityCard(
            modifier = Modifier
                .width(236.dp)
                .testTag("home_winner_${winner.id}"),
            cornerRadius = 20.dp,
            onClick = onClick
        ) {
            previewContent()
        }
    } else {
        Card(
            modifier = Modifier
                .width(236.dp)
                .testTag("home_winner_${winner.id}")
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            previewContent()
        }
    }
}
