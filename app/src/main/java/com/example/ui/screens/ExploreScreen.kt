package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdPlacementId
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionStatus
import com.example.data.model.CompetitionsLoadState
import com.example.ui.components.CompetitionListCard
import com.example.ui.components.TalentVerseNativeAdSlot
import com.example.ui.components.categoryAccentColor
import com.example.ui.components.categoryIcon
import com.example.viewmodel.TalentVerseUiState

@Composable
fun ExploreScreen(
    uiState: TalentVerseUiState,
    onQueryChange: (String) -> Unit,
    onSelectCategory: (CompetitionCategory?) -> Unit,
    onSelectStatus: (CompetitionStatus?) -> Unit,
    onClearFilters: () -> Unit,
    onRetryLoad: () -> Unit,
    onOpenCompetition: (Competition) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onToggleReminder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val filters = uiState.exploreFilters
    val results = uiState.filteredExploreCompetitions
    val hasActiveFilter = filters.query.isNotBlank() ||
        filters.selectedCategory != null ||
        filters.selectedStatus != null

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("explore_scroll_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "DISCOVER ARENAS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(id = R.string.explore_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                OutlinedTextField(
                    value = filters.query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explore_search_input"),
                    placeholder = {
                        Text(
                            text = stringResource(id = R.string.explore_search_hint),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (filters.query.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChange("") },
                                modifier = Modifier.testTag("explore_clear_search")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )
            }
        }

        // Category Filter Row
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = filters.selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("All Categories") },
                        modifier = Modifier.testTag("filter_cat_all"),
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
                items(CompetitionCategory.entries) { category ->
                    val selected = filters.selectedCategory == category
                    val accent = categoryAccentColor(category)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(if (selected) null else category) },
                        label = { Text(category.title) },
                        leadingIcon = {
                            Icon(
                                imageVector = categoryIcon(category),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("filter_cat_${category.name.lowercase()}"),
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.22f),
                            selectedLabelColor = accent,
                            selectedLeadingIconColor = accent
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            selectedBorderColor = accent
                        )
                    )
                }
            }
        }

        // Status Filter Row + Results Counter
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = filters.selectedStatus == null,
                            onClick = { onSelectStatus(null) },
                            label = { Text("All Status") },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    items(CompetitionStatus.entries) { status ->
                        val selected = filters.selectedStatus == status
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectStatus(if (selected) null else status) },
                            label = { Text(status.label) },
                            modifier = Modifier.testTag("filter_status_${status.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${results.size} ${if (results.size == 1) "competition" else "competitions"} found",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (hasActiveFilter) {
                        TextButton(
                            onClick = onClearFilters,
                            modifier = Modifier.testTag("explore_reset_filters")
                        ) {
                            Text("Reset filters")
                        }
                    }
                }
            }
        }

        when (val loadState = uiState.competitionsLoadState) {
            is CompetitionsLoadState.Loading -> {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .testTag("explore_loading_state"),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Loading competitions…",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            is CompetitionsLoadState.Error -> {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .testTag("explore_error_state"),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Unable to load competitions",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = loadState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(onClick = onRetryLoad) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("  Retry")
                            }
                        }
                    }
                }
            }

            is CompetitionsLoadState.Empty,
            is CompetitionsLoadState.Ready -> {
                if (results.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .testTag("explore_empty_state"),
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = if (hasActiveFilter) {
                                        "No matching competitions"
                                    } else {
                                        "No competitions available"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (hasActiveFilter) {
                                        "Try adjusting your search keywords or clearing the active category filters."
                                    } else {
                                        "Check back soon for new creative arenas across Drawing, Singing, Storytelling, and Voiceover."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                if (hasActiveFilter) {
                                    OutlinedButton(onClick = onClearFilters) {
                                        Text("Show All Competitions")
                                    }
                                } else {
                                    OutlinedButton(onClick = onRetryLoad) {
                                        Text("Refresh")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val firstBatch = results.take(2)
                    val remainingBatch = results.drop(2)
                    items(firstBatch, key = { it.id }) { competition ->
                        CompetitionListCard(
                            competition = competition,
                            isBookmarked = competition.id in uiState.bookmarkedIds,
                            isReminded = competition.id in uiState.remindedIds,
                            onClick = { onOpenCompetition(competition) },
                            onToggleBookmark = { onToggleBookmark(competition.id) },
                            onToggleReminder = { onToggleReminder(competition.id) },
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                    item(key = "explore_native_ad_slot") {
                        TalentVerseNativeAdSlot(
                            adConfig = uiState.adNetworkConfig,
                            placementId = AdPlacementId.EXPLORE_NATIVE_FEED,
                            membershipTier = uiState.profile.membershipTier,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                    items(remainingBatch, key = { it.id }) { competition ->
                        CompetitionListCard(
                            competition = competition,
                            isBookmarked = competition.id in uiState.bookmarkedIds,
                            isReminded = competition.id in uiState.remindedIds,
                            onClick = { onOpenCompetition(competition) },
                            onToggleBookmark = { onToggleBookmark(competition.id) },
                            onToggleReminder = { onToggleReminder(competition.id) },
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                }
            }
        }
    }
}
