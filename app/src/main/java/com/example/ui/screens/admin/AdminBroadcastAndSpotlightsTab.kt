package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Leaderboard
import com.example.data.model.CommunityArtworkItem
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.MembershipTier
import com.example.data.model.PublicArtistProfile
import com.example.data.model.PushNotificationStatus
import com.example.ui.components.PremiumMemberBadge

@Composable
fun AdminBroadcastAndSpotlightsTab(
    competitions: List<Competition>,
    artists: List<PublicArtistProfile>,
    artworks: List<CommunityArtworkItem>,
    pushStatus: PushNotificationStatus,
    onPublishPlatformAnnouncement: (title: String, message: String) -> Unit,
    onSendCompetitionAnnouncement: (competitionId: String, title: String, message: String) -> Unit,
    onPublishWinnerAnnouncement: (competitionId: String, winnerName: String, entryTitle: String, summary: String) -> Unit,
    onSetArtistFeatured: (artistId: String, featured: Boolean) -> Unit,
    onSetArtworkFeatured: (artworkId: String, featured: Boolean) -> Unit,
    onUpsertLeaderboardEntry: (
        userId: String,
        creatorName: String,
        creatorHandle: String,
        category: CompetitionCategory,
        score: Double,
        competitionsWon: Int
    ) -> Unit = { _, _, _, _, _, _ -> }
) {
    var platformTitle by remember { mutableStateOf("") }
    var platformMessage by remember { mutableStateOf("") }

    val publishedComps = remember(competitions) {
        competitions.filter { it.isPublished }.ifEmpty { competitions }
    }
    var selectedCompIdForAlert by remember(publishedComps) {
        mutableStateOf(publishedComps.firstOrNull()?.id.orEmpty())
    }
    var compAlertTitle by remember { mutableStateOf("") }
    var compAlertMessage by remember { mutableStateOf("") }

    var selectedCompIdForWinner by remember(publishedComps) {
        mutableStateOf(publishedComps.firstOrNull()?.id.orEmpty())
    }
    var winnerName by remember { mutableStateOf("") }
    var winnerEntryTitle by remember { mutableStateOf("") }
    var winnerSummary by remember { mutableStateOf("") }

    var lbUserId by remember { mutableStateOf("") }
    var lbCreatorName by remember { mutableStateOf("") }
    var lbCreatorHandle by remember { mutableStateOf("") }
    var lbCategory by remember { mutableStateOf(CompetitionCategory.DRAWING) }
    var lbScoreText by remember { mutableStateOf("") }
    var lbWinsText by remember { mutableStateOf("1") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_broadcasts_scroll_list"),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Prototype vs Production FCM Architecture Notice
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_fcm_readiness_card"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudQueue,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = pushStatus.bannerTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${pushStatus.bannerDetail} (${pushStatus.subscribedFcmTopics.size} active notification topics).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 1. Publish Platform Announcement
        item {
            AdminSectionCard(
                icon = Icons.Rounded.Campaign,
                title = "Publish Platform Announcement",
                subtitle = "Broadcast an important community update to the Notification Center."
            ) {
                OutlinedTextField(
                    value = platformTitle,
                    onValueChange = { platformTitle = it },
                    label = { Text("Announcement Title") },
                    placeholder = { Text("e.g., Season 5 Community Guidelines") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_platform_announce_title")
                )
                OutlinedTextField(
                    value = platformMessage,
                    onValueChange = { platformMessage = it },
                    label = { Text("Announcement Message") },
                    placeholder = { Text("Write a concise announcement for creators...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_platform_announce_message")
                )
                Button(
                    onClick = {
                        onPublishPlatformAnnouncement(platformTitle, platformMessage)
                        if (platformTitle.trim().length >= 4 && platformMessage.trim().length >= 10) {
                            platformTitle = ""
                            platformMessage = ""
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_publish_platform_announce_btn")
                ) {
                    Text("Publish Platform Announcement")
                }
            }
        }

        // 2. Send Competition Announcement
        item {
            AdminSectionCard(
                icon = Icons.Rounded.NotificationsActive,
                title = "Send Competition Announcement",
                subtitle = "Alert creators with a direct link to a specific competition."
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(publishedComps.take(6), key = { it.id }) { comp ->
                        FilterChip(
                            selected = selectedCompIdForAlert == comp.id,
                            onClick = { selectedCompIdForAlert = comp.id },
                            label = {
                                Text(
                                    text = comp.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = compAlertTitle,
                    onValueChange = { compAlertTitle = it },
                    label = { Text("Alert Headline (optional)") },
                    placeholder = { Text("Leave blank to use competition title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_comp_announce_title")
                )
                OutlinedTextField(
                    value = compAlertMessage,
                    onValueChange = { compAlertMessage = it },
                    label = { Text("Competition Update Message") },
                    placeholder = { Text("e.g., Submission rubric and prompt updated!") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_comp_announce_message")
                )
                Button(
                    onClick = {
                        onSendCompetitionAnnouncement(
                            selectedCompIdForAlert,
                            compAlertTitle,
                            compAlertMessage
                        )
                        if (compAlertMessage.trim().length >= 8) {
                            compAlertTitle = ""
                            compAlertMessage = ""
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_send_comp_announce_btn")
                ) {
                    Text("Send Competition Announcement")
                }
            }
        }

        // 3. Publish Winner Announcement
        item {
            AdminSectionCard(
                icon = Icons.Rounded.EmojiEvents,
                title = "Publish Winner Announcement",
                subtitle = "Announce a competition winner to the Hall of Fame, Activity Feed, and Notification Center."
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(publishedComps.take(6), key = { "win_${it.id}" }) { comp ->
                        FilterChip(
                            selected = selectedCompIdForWinner == comp.id,
                            onClick = { selectedCompIdForWinner = comp.id },
                            label = {
                                Text(
                                    text = comp.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = winnerName,
                    onValueChange = { winnerName = it },
                    label = { Text("Winner Full Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_winner_name_input")
                )
                OutlinedTextField(
                    value = winnerEntryTitle,
                    onValueChange = { winnerEntryTitle = it },
                    label = { Text("Winning Work Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_winner_entry_input")
                )
                OutlinedTextField(
                    value = winnerSummary,
                    onValueChange = { winnerSummary = it },
                    label = { Text("Jury Citation (optional)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_winner_summary_input")
                )
                Button(
                    onClick = {
                        onPublishWinnerAnnouncement(
                            selectedCompIdForWinner,
                            winnerName,
                            winnerEntryTitle,
                            winnerSummary
                        )
                        if (winnerName.trim().length >= 2 && winnerEntryTitle.trim().length >= 3) {
                            winnerName = ""
                            winnerEntryTitle = ""
                            winnerSummary = ""
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_publish_winner_btn")
                ) {
                    Text("Publish Winner Announcement")
                }
            }
        }

        // 3b. Record Verified Performance Leaderboard Score
        item {
            AdminSectionCard(
                icon = Icons.Rounded.Leaderboard,
                title = "Record Leaderboard Score",
                subtitle = "Publish merit-based jury scores to Firestore. Rankings are computed purely by performance—never membership tier."
            ) {
                OutlinedTextField(
                    value = lbUserId,
                    onValueChange = { lbUserId = it },
                    label = { Text("Creator Firebase UID") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_leaderboard_uid_input")
                )
                OutlinedTextField(
                    value = lbCreatorName,
                    onValueChange = { lbCreatorName = it },
                    label = { Text("Creator Display Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_leaderboard_name_input")
                )
                OutlinedTextField(
                    value = lbCreatorHandle,
                    onValueChange = { lbCreatorHandle = it },
                    label = { Text("Creator Handle (optional)") },
                    placeholder = { Text("@creator") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_leaderboard_handle_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CompetitionCategory.entries, key = { "lb_cat_${it.name}" }) { cat ->
                        FilterChip(
                            selected = lbCategory == cat,
                            onClick = { lbCategory = cat },
                            label = { Text(cat.shortTitle) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = lbScoreText,
                        onValueChange = { lbScoreText = it },
                        label = { Text("Jury Score") },
                        placeholder = { Text("e.g., 96.5") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_leaderboard_score_input")
                    )
                    OutlinedTextField(
                        value = lbWinsText,
                        onValueChange = { lbWinsText = it },
                        label = { Text("Wins") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_leaderboard_wins_input")
                    )
                }
                Button(
                    onClick = {
                        val parsedScore = lbScoreText.trim().toDoubleOrNull() ?: -1.0
                        val parsedWins = lbWinsText.trim().toIntOrNull() ?: 0
                        onUpsertLeaderboardEntry(
                            lbUserId,
                            lbCreatorName,
                            lbCreatorHandle,
                            lbCategory,
                            parsedScore,
                            parsedWins
                        )
                        if (lbUserId.isNotBlank() && lbCreatorName.trim().length >= 2 && parsedScore >= 0.0) {
                            lbUserId = ""
                            lbCreatorName = ""
                            lbCreatorHandle = ""
                            lbScoreText = ""
                            lbWinsText = "1"
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("admin_publish_leaderboard_btn")
                ) {
                    Text("Save Performance Score")
                }
            }
        }

        // 4. Manage Featured Artists
        item {
            AdminSectionCard(
                icon = Icons.Rounded.Star,
                title = "Manage Featured Artists",
                subtitle = "Toggle which artists appear in the Home Featured Artists spotlight."
            ) {
                artists.forEach { artist ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = artist.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (artist.membershipTier == MembershipTier.PREMIUM) {
                                        PremiumMemberBadge(compact = true)
                                    }
                                }
                                Text(
                                    text = "${artist.username} • ${artist.primaryDiscipline.shortTitle}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = artist.isFeatured,
                                onCheckedChange = { enabled -> onSetArtistFeatured(artist.id, enabled) },
                                modifier = Modifier.testTag("admin_feature_artist_switch_${artist.id}")
                            )
                        }
                    }
                }
            }
        }

        // 5. Feature Selected Artwork
        item {
            AdminSectionCard(
                icon = Icons.Rounded.Brush,
                title = "Feature Selected Artwork",
                subtitle = "Pin standout community artwork to the top of the Home Activity Feed."
            ) {
                artworks.forEach { art ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = art.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${art.artistName} • ${art.likeCount} likes • ${art.timestampLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = art.isFeatured,
                                onCheckedChange = { enabled -> onSetArtworkFeatured(art.id, enabled) },
                                modifier = Modifier.testTag("admin_feature_artwork_switch_${art.id}")
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun AdminSectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}
