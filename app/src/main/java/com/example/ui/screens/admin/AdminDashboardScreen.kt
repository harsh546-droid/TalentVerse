package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdPlacementId
import com.example.data.model.AdminActionResult
import com.example.data.model.AdminCompetitionSaveResult
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.SubmissionStatus
import com.example.viewmodel.TalentVerseUiState
import kotlinx.coroutines.launch

@Composable
fun AdminDashboardScreen(
    uiState: TalentVerseUiState,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onBack: () -> Unit,
    onCreateCompetition: () -> Unit,
    onEditCompetition: (String) -> Unit,
    onPreviewCompetition: (Competition) -> Unit,
    onSetCompetitionPublished: suspend (String, Boolean) -> AdminCompetitionSaveResult,
    onDeleteDraftCompetition: suspend (String) -> AdminActionResult,
    onReviewSubmission: suspend (String, SubmissionStatus, String?) -> AdminActionResult,
    onSetGlobalAdsEnabled: (Boolean) -> Unit = {},
    onSetAdPlacementEnabled: (AdPlacementId, Boolean) -> Unit = { _, _ -> },
    onPublishPlatformAnnouncement: suspend (String, String) -> AdminActionResult = { _, _ ->
        AdminActionResult.Error("Broadcast unavailable")
    },
    onSendCompetitionAnnouncement: suspend (String, String, String) -> AdminActionResult = { _, _, _ ->
        AdminActionResult.Error("Broadcast unavailable")
    },
    onPublishWinnerAnnouncement: suspend (String, String, String, String) -> AdminActionResult = { _, _, _, _ ->
        AdminActionResult.Error("Broadcast unavailable")
    },
    onSetArtistFeatured: suspend (String, Boolean) -> AdminActionResult = { _, _ ->
        AdminActionResult.Error("Spotlight unavailable")
    },
    onSetArtworkFeatured: suspend (String, Boolean) -> AdminActionResult = { _, _ ->
        AdminActionResult.Error("Spotlight unavailable")
    },
    onIssueCertificate: suspend (String, String, String?, String?, String, String) -> AdminActionResult = { _, _, _, _, _, _ ->
        AdminActionResult.Error("Certificate management unavailable")
    },
    onSetCertificateRevoked: suspend (String, Boolean) -> AdminActionResult = { _, _ ->
        AdminActionResult.Error("Certificate management unavailable")
    },
    onUpsertLeaderboardEntry: suspend (
        String,
        String,
        String,
        CompetitionCategory,
        Double,
        Int
    ) -> AdminActionResult = { _, _, _, _, _, _ ->
        AdminActionResult.Error("Leaderboard management unavailable")
    },
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val metrics = uiState.adminMetrics
    val access = uiState.adminAccess

    fun showMessage(msg: String) {
        coroutineScope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            )
        },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("admin_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(id = R.string.action_back)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.admin_dashboard_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFF59E0B).copy(alpha = 0.20f),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = access.badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF59E0B),
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .testTag("admin_dev_only_badge")
                                )
                            }
                            Text(
                                text = if (uiState.authenticatedUser != null && access.isAdminEnabled) {
                                    "Verified Cloud Admin"
                                } else {
                                    "Local Prototype"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("admin_theme_toggle")
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = stringResource(id = R.string.action_toggle_theme),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        IconButton(
                            onClick = onCreateCompetition,
                            modifier = Modifier.testTag("admin_header_create_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Create new competition",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }

                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 12.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.testTag("admin_tab_overview"),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Dashboard,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text("Overview", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.testTag("admin_tab_competitions"),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Events (${metrics.totalCompetitions})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        modifier = Modifier.testTag("admin_tab_submissions"),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FactCheck,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Entries (${metrics.totalSubmissions})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        modifier = Modifier.testTag("admin_tab_users"),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Groups,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Users (${uiState.adminUsers.size})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    )
                    Tab(
                        selected = selectedTab == 4,
                        onClick = { selectedTab = 4 },
                        modifier = Modifier.testTag("admin_tab_ads"),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Campaign,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Ads & Plans",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    )
                    Tab(
                        selected = selectedTab == 5,
                        onClick = { selectedTab = 5 },
                        modifier = Modifier.testTag("admin_tab_broadcasts"),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Broadcasts",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> AdminOverviewTab(
                    uiState = uiState,
                    onCreateCompetition = onCreateCompetition,
                    onOpenCompetitionsTab = { selectedTab = 1 },
                    onOpenSubmissionsTab = { selectedTab = 2 },
                    onOpenAdsAndPlansTab = { selectedTab = 4 },
                    onEditCompetition = onEditCompetition,
                    onPreviewCompetition = onPreviewCompetition,
                    onIssueCertificate = { uid, compId, subId, title, badge ->
                        coroutineScope.launch {
                            when (val res = onIssueCertificate(uid, compId, subId, null, title, badge)) {
                                is AdminActionResult.Success -> showMessage(res.message)
                                is AdminActionResult.Error -> showMessage(res.message)
                            }
                        }
                    },
                    onSetCertificateRevoked = { certId, revoked ->
                        coroutineScope.launch {
                            when (val res = onSetCertificateRevoked(certId, revoked)) {
                                is AdminActionResult.Success -> showMessage(res.message)
                                is AdminActionResult.Error -> showMessage(res.message)
                            }
                        }
                    }
                )

                1 -> AdminCompetitionsTab(
                    competitions = uiState.competitions,
                    onCreateCompetition = onCreateCompetition,
                    onEditCompetition = onEditCompetition,
                    onPreviewCompetition = onPreviewCompetition,
                    onTogglePublish = { comp ->
                        coroutineScope.launch {
                            when (val result = onSetCompetitionPublished(comp.id, !comp.isPublished)) {
                                is AdminCompetitionSaveResult.Success -> {
                                    val label = if (result.competition.isPublished) {
                                        "Published \"${result.competition.title}\" — now visible in Explore."
                                    } else {
                                        "Unpublished \"${result.competition.title}\" — moved to Drafts."
                                    }
                                    showMessage(label)
                                }
                                is AdminCompetitionSaveResult.ValidationFailed -> {
                                    val firstIssue = listOfNotNull(
                                        result.errors.titleError,
                                        result.errors.descriptionError,
                                        result.errors.topicError,
                                        result.errors.maxSlotsError,
                                        result.errors.registrationDeadlineError,
                                        result.errors.submissionDeadlineError,
                                        result.errors.rulesError
                                    ).firstOrNull() ?: "Complete required fields before publishing."
                                    showMessage(firstIssue)
                                }
                                is AdminCompetitionSaveResult.Error -> showMessage(result.message)
                            }
                        }
                    },
                    onDeleteDraft = { comp ->
                        coroutineScope.launch {
                            when (val result = onDeleteDraftCompetition(comp.id)) {
                                is AdminActionResult.Success -> showMessage(result.message)
                                is AdminActionResult.Error -> showMessage(result.message)
                            }
                        }
                    }
                )

                2 -> AdminSubmissionsTab(
                    submissions = uiState.effectiveAdminSubmissions,
                    competitions = uiState.competitions,
                    onReviewSubmission = { submissionId, newStatus, reason ->
                        coroutineScope.launch {
                            when (val result = onReviewSubmission(submissionId, newStatus, reason)) {
                                is AdminActionResult.Success -> showMessage(result.message)
                                is AdminActionResult.Error -> showMessage(result.message)
                            }
                        }
                    }
                )

                3 -> AdminUsersTab(
                    users = uiState.adminUsers
                )

                4 -> AdminAdsAndMembershipTab(
                    adConfig = uiState.adNetworkConfig,
                    premiumStats = metrics.premiumStats,
                    onSetGlobalAdsEnabled = { enabled ->
                        onSetGlobalAdsEnabled(enabled)
                        showMessage(
                            if (enabled) "Advertisement placements enabled globally."
                            else "All advertisement placements paused globally."
                        )
                    },
                    onSetAdPlacementEnabled = { placementId, enabled ->
                        onSetAdPlacementEnabled(placementId, enabled)
                        showMessage(
                            if (enabled) "${placementId.displayTitle} enabled."
                            else "${placementId.displayTitle} paused."
                        )
                    }
                )

                else -> AdminBroadcastAndSpotlightsTab(
                    competitions = uiState.competitions,
                    artists = uiState.publicArtists,
                    artworks = uiState.communityArtworks,
                    pushStatus = uiState.pushNotificationStatus,
                    onPublishPlatformAnnouncement = { title, message ->
                        coroutineScope.launch {
                            when (val res = onPublishPlatformAnnouncement(title, message)) {
                                is AdminActionResult.Success -> showMessage(res.message)
                                is AdminActionResult.Error -> showMessage(res.message)
                            }
                        }
                    },
                    onSendCompetitionAnnouncement = { compId, title, message ->
                        coroutineScope.launch {
                            when (val res = onSendCompetitionAnnouncement(compId, title, message)) {
                                is AdminActionResult.Success -> showMessage(res.message)
                                is AdminActionResult.Error -> showMessage(res.message)
                            }
                        }
                    },
                    onPublishWinnerAnnouncement = { compId, winnerName, entryTitle, summary ->
                        coroutineScope.launch {
                            when (val res = onPublishWinnerAnnouncement(compId, winnerName, entryTitle, summary)) {
                                is AdminActionResult.Success -> showMessage(res.message)
                                is AdminActionResult.Error -> showMessage(res.message)
                            }
                        }
                    },
                    onSetArtistFeatured = { artistId, featured ->
                        coroutineScope.launch {
                            when (val res = onSetArtistFeatured(artistId, featured)) {
                                is AdminActionResult.Success -> showMessage(res.message)
                                is AdminActionResult.Error -> showMessage(res.message)
                            }
                        }
                    },
                    onSetArtworkFeatured = { artworkId, featured ->
                        coroutineScope.launch {
                            when (val res = onSetArtworkFeatured(artworkId, featured)) {
                                is AdminActionResult.Success -> showMessage(res.message)
                                is AdminActionResult.Error -> showMessage(res.message)
                            }
                        }
                    },
                    onUpsertLeaderboardEntry = { uid, name, handle, category, score, wins ->
                        coroutineScope.launch {
                            when (val res = onUpsertLeaderboardEntry(uid, name, handle, category, score, wins)) {
                                is AdminActionResult.Success -> showMessage(res.message)
                                is AdminActionResult.Error -> showMessage(res.message)
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
internal fun DevelopmentPrototypeNoticeCard(
    badgeLabel: String,
    noticeText: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_dev_notice_banner"),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFFF59E0B).copy(alpha = 0.12f),
        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.40f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFFF59E0B).copy(alpha = 0.22f)
            ) {
                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "$badgeLabel • Prototype Admin Access",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = noticeText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
