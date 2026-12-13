package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Unpublished
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.ui.components.CategoryBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.categoryAccentColor

private enum class AdminPublishFilter(val label: String) {
    ALL("All"),
    PUBLISHED("Published"),
    DRAFTS("Drafts")
}

@Composable
internal fun AdminCompetitionsTab(
    competitions: List<Competition>,
    onCreateCompetition: () -> Unit,
    onEditCompetition: (String) -> Unit,
    onPreviewCompetition: (Competition) -> Unit,
    onTogglePublish: (Competition) -> Unit,
    onDeleteDraft: (Competition) -> Unit
) {
    var publishFilter by remember { mutableStateOf(AdminPublishFilter.ALL) }
    var categoryFilter by remember { mutableStateOf<CompetitionCategory?>(null) }
    var pendingDeleteComp by remember { mutableStateOf<Competition?>(null) }

    val filtered = remember(competitions, publishFilter, categoryFilter) {
        competitions.filter { comp ->
            val matchesPub = when (publishFilter) {
                AdminPublishFilter.ALL -> true
                AdminPublishFilter.PUBLISHED -> comp.isPublished
                AdminPublishFilter.DRAFTS -> !comp.isPublished
            }
            val matchesCat = categoryFilter == null || comp.category == categoryFilter
            matchesPub && matchesCat
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .testTag("admin_competitions_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Button(
                onClick = onCreateCompetition,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("admin_create_competition_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Create New Competition", style = MaterialTheme.typography.titleSmall)
            }
        }

        // Publish state filter chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AdminPublishFilter.entries) { filter ->
                    val count = when (filter) {
                        AdminPublishFilter.ALL -> competitions.size
                        AdminPublishFilter.PUBLISHED -> competitions.count { it.isPublished }
                        AdminPublishFilter.DRAFTS -> competitions.count { !it.isPublished }
                    }
                    FilterChip(
                        selected = publishFilter == filter,
                        onClick = { publishFilter = filter },
                        label = { Text("${filter.label} ($count)") },
                        modifier = Modifier.testTag("admin_pub_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        // Category filter chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = categoryFilter == null,
                        onClick = { categoryFilter = null },
                        label = { Text("All Categories") }
                    )
                }
                items(CompetitionCategory.entries) { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                        label = { Text(cat.shortTitle) },
                        modifier = Modifier.testTag("admin_cat_filter_${cat.name.lowercase()}")
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No competitions match these filters",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Create a new competition or reset filters to see all events.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { comp ->
                AdminCompetitionManageCard(
                    competition = comp,
                    onEdit = { onEditCompetition(comp.id) },
                    onPreview = { onPreviewCompetition(comp) },
                    onTogglePublish = { onTogglePublish(comp) },
                    onRequestDelete = { pendingDeleteComp = comp }
                )
            }
        }
    }

    val toDelete = pendingDeleteComp
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteComp = null },
            title = { Text("Delete Draft Competition?") },
            text = {
                Text("This permanently removes the unpublished draft \"${toDelete.title}\". Existing participant data will not be affected.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteDraft(toDelete)
                        pendingDeleteComp = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("admin_confirm_delete_button")
                ) {
                    Text("Delete Draft")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteComp = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AdminCompetitionManageCard(
    competition: Competition,
    onEdit: () -> Unit,
    onPreview: () -> Unit,
    onTogglePublish: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val accent = categoryAccentColor(competition.category)
    val occupied = competition.registeredCount
    val available = competition.availableSlots
    val total = competition.totalSlots.coerceAtLeast(1)
    val fillRatio = (occupied.toFloat() / total.toFloat()).coerceIn(0f, 1f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_comp_card_${competition.id}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    if (!competition.bannerImageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = competition.bannerImageUrl,
                            contentDescription = competition.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(id = competition.bannerImage),
                            contentDescription = competition.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AdminPublishStatePill(
                            isPublished = competition.isPublished,
                            modifier = Modifier.testTag("admin_comp_publish_badge_${competition.id}")
                        )
                        StatusPill(
                            status = competition.effectiveStatus,
                            isSlotsFull = competition.isSlotsFull
                        )
                    }
                    Text(
                        text = competition.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("admin_comp_title_${competition.id}")
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategoryBadge(category = competition.category)
                        Text(
                            text = competition.entryLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.testTag("admin_comp_fee_${competition.id}")
                        )
                    }
                }
            }

            // Slots progress & metrics
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Occupied: $occupied • Available: $available",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("admin_comp_slots_${competition.id}")
                    )
                    Text(
                        text = "Max: ${competition.totalSlots}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                LinearProgressIndicator(
                    progress = { fillRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = accent,
                    trackColor = accent.copy(alpha = 0.16f),
                    strokeCap = StrokeCap.Round
                )
            }

            // Recognition & certificate summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = competition.recognitionHighlight,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Action Controls Row 1: Edit + Publish/Unpublish
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_comp_edit_${competition.id}"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit")
                }

                Button(
                    onClick = onTogglePublish,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_comp_toggle_publish_${competition.id}"),
                    shape = RoundedCornerShape(12.dp),
                    colors = if (competition.isPublished) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color(0xFF0E111A)
                        )
                    }
                ) {
                    Icon(
                        imageVector = if (competition.isPublished) Icons.Rounded.Unpublished else Icons.Rounded.Public,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (competition.isPublished) "Unpublish" else "Publish")
                }
            }

            // Action Controls Row 2: Preview + Delete Draft (for drafts only)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPreview,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_comp_preview_${competition.id}"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preview Details")
                }

                if (!competition.isPublished) {
                    OutlinedButton(
                        onClick = onRequestDelete,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("admin_comp_delete_${competition.id}"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Draft", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
