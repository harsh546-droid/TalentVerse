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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AdPlacementId
import com.example.data.model.CompetitionCategory
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MembershipTier
import com.example.data.model.WinnerEntry
import com.example.ui.components.CategoryBadge
import com.example.ui.components.FairRankingNoticeBanner
import com.example.ui.components.PremiumAvatarFrame
import com.example.ui.components.PremiumMemberBadge
import com.example.ui.components.PremiumVisibilityCard
import com.example.ui.components.TalentVerseNativeAdSlot
import com.example.ui.components.categoryAccentColor
import com.example.ui.components.categoryIcon
import com.example.ui.components.rememberPremiumVisualPalette
import com.example.ui.theme.TalentVerseThemeExtras
import com.example.viewmodel.TalentVerseUiState

private enum class WinnersSectionTab {
    HALL_OF_FAME,
    LEADERBOARD
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WinnersGalleryScreen(
    uiState: TalentVerseUiState,
    onSelectCategory: (CompetitionCategory?) -> Unit,
    onToggleApplause: (String) -> Unit,
    onExploreCategory: (CompetitionCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by rememberSaveable { mutableStateOf(WinnersSectionTab.HALL_OF_FAME) }
    var inspectedWinner by remember { mutableStateOf<WinnerEntry?>(null) }
    var inspectedLeaderboardEntry by remember { mutableStateOf<LeaderboardEntry?>(null) }
    val winners = uiState.filteredWinners
    val leaderboard = uiState.filteredLeaderboard

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("winners_scroll_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (activeTab == WinnersSectionTab.HALL_OF_FAME) "HALL OF LAURELS" else "PERFORMANCE STANDINGS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (activeTab == WinnersSectionTab.HALL_OF_FAME) {
                        stringResource(id = R.string.winners_title)
                    } else {
                        "Creator Leaderboard"
                    },
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (activeTab == WinnersSectionTab.HALL_OF_FAME) {
                        stringResource(id = R.string.winners_subtitle)
                    } else {
                        "Merit-based seasonal rankings earned strictly through verified jury scores."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Hall of Fame / Leaderboard Segmented Switcher
        item {
            WinnersModeSwitcher(
                activeTab = activeTab,
                onSelectTab = { activeTab = it },
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // Category Filter Chips (shared across Hall of Fame and Leaderboard)
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = uiState.selectedWinnersCategory == null,
                        onClick = { onSelectCategory(null) },
                        label = {
                            Text(
                                if (activeTab == WinnersSectionTab.HALL_OF_FAME) "All Winners" else "All Categories"
                            )
                        },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("winners_filter_all")
                    )
                }
                items(CompetitionCategory.entries) { category ->
                    val selected = uiState.selectedWinnersCategory == category
                    val accent = categoryAccentColor(category)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(if (selected) null else category) },
                        label = { Text(category.shortTitle) },
                        leadingIcon = {
                            Icon(
                                imageVector = categoryIcon(category),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.22f),
                            selectedLabelColor = accent,
                            selectedLeadingIconColor = accent
                        ),
                        modifier = Modifier.testTag("winners_filter_${category.name.lowercase()}")
                    )
                }
            }
        }

        if (activeTab == WinnersSectionTab.HALL_OF_FAME) {
            if (winners.isEmpty()) {
                item(key = "winners_empty_state") {
                    WinnersEmptyStateCard(
                        title = "No Winners Announced Yet",
                        message = "Verified competition winners and Hall of Fame laureates will appear here as soon as admins publish official jury results.",
                        actionLabel = "Explore Competitions",
                        onAction = {
                            onExploreCategory(uiState.selectedWinnersCategory ?: CompetitionCategory.DRAWING)
                        },
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .testTag("winners_empty_state_card")
                    )
                }
            } else {
                val leadWinners = winners.take(1)
                val remainingWinners = winners.drop(1)
                items(leadWinners, key = { it.id }) { entry ->
                    WinnerShowcaseCard(
                        winner = entry,
                        isApplauded = entry.id in uiState.applaudedWinnerIds,
                        onToggleApplause = { onToggleApplause(entry.id) },
                        onClick = { inspectedWinner = entry },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
                item(key = "winners_native_ad_slot") {
                    TalentVerseNativeAdSlot(
                        adConfig = uiState.adNetworkConfig,
                        placementId = AdPlacementId.WINNERS_NATIVE_FEED,
                        membershipTier = uiState.profile.membershipTier,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
                items(remainingWinners, key = { it.id }) { entry ->
                    WinnerShowcaseCard(
                        winner = entry,
                        isApplauded = entry.id in uiState.applaudedWinnerIds,
                        onToggleApplause = { onToggleApplause(entry.id) },
                        onClick = { inspectedWinner = entry },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        } else {
            item(key = "leaderboard_fairness_notice") {
                FairRankingNoticeBanner(
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
            if (leaderboard.isEmpty()) {
                item(key = "leaderboard_empty_state") {
                    WinnersEmptyStateCard(
                        title = "Leaderboard Standings Pending",
                        message = "Seasonal rankings are calculated strictly from verified competition jury scores and appear here once results are published.",
                        actionLabel = "Browse Competitions",
                        onAction = {
                            onExploreCategory(uiState.selectedWinnersCategory ?: CompetitionCategory.DRAWING)
                        },
                        modifier = Modifier
                            .padding(horizontal = 20.dp)
                            .testTag("leaderboard_empty_state_card")
                    )
                }
            } else {
                item(key = "leaderboard_top_podium") {
                    LeaderboardTopPodium(
                        entries = leaderboard.take(3),
                        onInspectEntry = { inspectedLeaderboardEntry = it },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
                item(key = "winners_native_ad_slot") {
                    TalentVerseNativeAdSlot(
                        adConfig = uiState.adNetworkConfig,
                        placementId = AdPlacementId.WINNERS_NATIVE_FEED,
                        membershipTier = uiState.profile.membershipTier,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
                item(key = "leaderboard_standings_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Complete Standings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Ranked Strictly by Score",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(leaderboard, key = { it.id }) { entry ->
                    LeaderboardRankRow(
                        entry = entry,
                        onClick = { inspectedLeaderboardEntry = entry },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }
    }

    if (inspectedWinner != null) {
        val current = winners.firstOrNull { it.id == inspectedWinner?.id } ?: inspectedWinner!!
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val accent = categoryAccentColor(current.category)
        val isApplauded = current.id in uiState.applaudedWinnerIds
        val isPremium = current.membershipTier == MembershipTier.PREMIUM

        ModalBottomSheet(
            onDismissRequest = { inspectedWinner = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box {
                    if (!current.imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = current.imageUrl,
                            contentDescription = current.entryTitle,
                            contentScale = ContentScale.Crop,
                            placeholder = painterResource(id = current.imageRes),
                            error = painterResource(id = current.imageRes),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(20.dp))
                        )
                    } else {
                        Image(
                            painter = painterResource(id = current.imageRes),
                            contentDescription = current.entryTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(20.dp))
                        )
                    }
                    if (isPremium) {
                        PremiumMemberBadge(
                            onDarkMedia = true,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryBadge(category = current.category)
                    Text(
                        text = "${current.seasonLabel} • ${formatLeaderboardScore(current.juryScore)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent
                    )
                }
                Text(
                    text = current.entryTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PremiumAvatarFrame(
                        displayName = current.winnerName,
                        isPremium = isPremium,
                        accentColor = accent,
                        size = 40.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = current.winnerName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (isPremium) {
                                PremiumMemberBadge(compact = true)
                            }
                        }
                        Text(
                            text = "${current.winnerHandle} • ${current.city}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = current.entrySummary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = accent.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "JURY CITATION",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                        Text(
                            text = current.judgeCitation,
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isApplauded) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .height(50.dp)
                            .clickable { onToggleApplause(current.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isApplauded) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Applaud winner",
                                tint = if (isApplauded) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${current.applauseCount}",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                    Button(
                        onClick = {
                            inspectedWinner = null
                            onExploreCategory(current.category)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Explore ${current.category.shortTitle}")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    if (inspectedLeaderboardEntry != null) {
        LeaderboardCreatorBottomSheet(
            entry = inspectedLeaderboardEntry!!,
            onDismiss = { inspectedLeaderboardEntry = null },
            onExploreCategory = onExploreCategory
        )
    }
}

@Composable
private fun WinnersModeSwitcher(
    activeTab: WinnersSectionTab,
    onSelectTab: (WinnersSectionTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WinnersTabButton(
                label = "Hall of Fame",
                icon = Icons.Rounded.EmojiEvents,
                selected = activeTab == WinnersSectionTab.HALL_OF_FAME,
                onClick = { onSelectTab(WinnersSectionTab.HALL_OF_FAME) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("winners_tab_hall_of_fame")
            )
            WinnersTabButton(
                label = "Leaderboard",
                icon = Icons.Rounded.Leaderboard,
                selected = activeTab == WinnersSectionTab.LEADERBOARD,
                onClick = { onSelectTab(WinnersSectionTab.LEADERBOARD) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("winners_tab_leaderboard")
            )
        }
    }
}

@Composable
private fun WinnersTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WinnerShowcaseCard(
    winner: WinnerEntry,
    isApplauded: Boolean,
    onToggleApplause: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = TalentVerseThemeExtras.colors
    val accent = categoryAccentColor(winner.category)
    val isPremium = winner.membershipTier == MembershipTier.PREMIUM
    val premiumPalette = rememberPremiumVisualPalette()
    val medalColor = when (winner.rank) {
        1 -> extras.medalGold
        2 -> extras.medalSilver
        else -> extras.medalBronze
    }

    val cardContent: @Composable () -> Unit = {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
            ) {
                if (!winner.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = winner.imageUrl,
                        contentDescription = winner.entryTitle,
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(id = winner.imageRes),
                        error = painterResource(id = winner.imageRes),
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = winner.imageRes),
                        contentDescription = winner.entryTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0x330B0D14), Color(0xDC0B0D14))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xCC0E111A),
                        border = BorderStroke(1.dp, medalColor.copy(alpha = 0.8f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = medalColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = when (winner.rank) {
                                    1 -> "1st Place • Grand Winner"
                                    2 -> "2nd Place • Runner-Up"
                                    else -> "3rd Place • Finalist"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = medalColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (isPremium) {
                        PremiumMemberBadge(
                            onDarkMedia = true,
                            modifier = Modifier.testTag("hof_premium_badge_${winner.id}")
                        )
                    } else {
                        CategoryBadge(category = winner.category, onDarkMedia = true)
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isPremium) {
                        CategoryBadge(category = winner.category, onDarkMedia = true)
                    }
                    Text(
                        text = winner.entryTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Distinctive Creator Profile Strip (with gold frame & badge for Premium Laureates)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PremiumAvatarFrame(
                        displayName = winner.winnerName,
                        isPremium = isPremium,
                        accentColor = accent,
                        size = 42.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = winner.winnerName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${winner.winnerHandle} • ${winner.city}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPremium) premiumPalette.accentGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isPremium) {
                                PremiumMemberBadge(compact = true)
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isPremium) {
                            premiumPalette.badgeBg
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        border = if (isPremium) {
                            BorderStroke(1.dp, premiumPalette.badgeBorder.copy(alpha = 0.6f))
                        } else {
                            null
                        }
                    ) {
                        Text(
                            text = formatLeaderboardScore(winner.juryScore),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isPremium) premiumPalette.badgeFg else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FormatQuote,
                        contentDescription = null,
                        tint = if (isPremium) premiumPalette.accentGold else medalColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = winner.judgeCitation,
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = winner.competitionTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isApplauded) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .testTag("applause_button_${winner.id}")
                            .clickable(onClick = onToggleApplause)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isApplauded) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Applaud ${winner.winnerName}",
                                tint = if (isApplauded) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${winner.applauseCount}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isApplauded) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (isPremium) {
        PremiumVisibilityCard(
            modifier = modifier.testTag("winner_card_${winner.id}"),
            cornerRadius = 22.dp,
            onClick = onClick
        ) {
            cardContent()
        }
    } else {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .testTag("winner_card_${winner.id}")
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = BorderStroke(
                width = if (winner.rank == 1) 1.2.dp else 1.dp,
                color = if (winner.rank == 1) medalColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            cardContent()
        }
    }
}

@Composable
private fun WinnersEmptyStateCard(
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}
