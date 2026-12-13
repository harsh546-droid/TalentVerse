package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Competition
import com.example.data.model.SubmissionStatus
import com.example.ui.components.CategoryBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.categoryAccentColor
import com.example.viewmodel.TalentVerseUiState

@Composable
internal fun AdminOverviewTab(
    uiState: TalentVerseUiState,
    onCreateCompetition: () -> Unit,
    onOpenCompetitionsTab: () -> Unit,
    onOpenSubmissionsTab: () -> Unit,
    onOpenAdsAndPlansTab: () -> Unit = {},
    onEditCompetition: (String) -> Unit,
    onPreviewCompetition: (Competition) -> Unit,
    onIssueCertificate: (String, String, String?, String, String) -> Unit = { _, _, _, _, _ -> },
    onSetCertificateRevoked: (String, Boolean) -> Unit = { _, _ -> }
) {
    val metrics = uiState.adminMetrics
    val access = uiState.adminAccess

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .testTag("admin_overview_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            DevelopmentPrototypeNoticeCard(
                badgeLabel = access.badgeLabel,
                noticeText = access.securityNotice
            )
        }

        // KPI Grid — Row 1: Registered Users & Total Competitions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AdminKpiCard(
                    title = "Registered Users",
                    value = metrics.totalRegisteredUsers.toString(),
                    subtitle = "${uiState.effectiveAdminRegistrations.size} active registrations",
                    icon = Icons.Rounded.Groups,
                    accent = MaterialTheme.colorScheme.primary,
                    valueTestTag = "admin_kpi_users",
                    modifier = Modifier.weight(1f)
                )
                AdminKpiCard(
                    title = "Total Competitions",
                    value = metrics.totalCompetitions.toString(),
                    subtitle = "${metrics.draftCompetitions} draft(s)",
                    icon = Icons.Rounded.EmojiEvents,
                    accent = MaterialTheme.colorScheme.tertiary,
                    valueTestTag = "admin_kpi_total_competitions",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // KPI Grid — Row 2: Active Competitions & Total Submissions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AdminKpiCard(
                    title = "Active Competitions",
                    value = metrics.activeCompetitions.toString(),
                    subtitle = "Open for entry",
                    icon = Icons.Rounded.PlayCircle,
                    accent = Color(0xFF4ADE80),
                    valueTestTag = "admin_kpi_active_competitions",
                    modifier = Modifier.weight(1f)
                )
                AdminKpiCard(
                    title = "Total Submissions",
                    value = metrics.totalSubmissions.toString(),
                    subtitle = "${metrics.approvedSubmissions} approved",
                    icon = Icons.Rounded.Inventory2,
                    accent = MaterialTheme.colorScheme.secondary,
                    valueTestTag = "admin_kpi_total_submissions",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // KPI Grid — Row 3: Pending Submissions & Review Summary
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AdminKpiCard(
                    title = "Pending Reviews",
                    value = metrics.pendingSubmissions.toString(),
                    subtitle = "Awaiting jury decision",
                    icon = Icons.Rounded.HourglassTop,
                    accent = Color(0xFFFBBF24),
                    valueTestTag = "admin_kpi_pending_submissions",
                    modifier = Modifier.weight(1f)
                )
                AdminKpiCard(
                    title = "Reviewed Entries",
                    value = (metrics.approvedSubmissions + metrics.rejectedSubmissions).toString(),
                    subtitle = "${metrics.rejectedSubmissions} rejected",
                    icon = Icons.Rounded.CheckCircle,
                    accent = Color(0xFF60A5FA),
                    valueTestTag = "admin_kpi_reviewed_submissions",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // KPI Grid — Row 4: Active Ad Placements & Verified Premium Members
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AdminKpiCard(
                    title = "Active Ad Slots",
                    value = "${metrics.activeAdPlacements}/${metrics.totalAdPlacements}",
                    subtitle = "Banner & Native • AdMob Ready",
                    icon = Icons.Rounded.Campaign,
                    accent = Color(0xFF38BDF8),
                    valueTestTag = "admin_kpi_ads_active",
                    modifier = Modifier.weight(1f)
                )
                AdminKpiCard(
                    title = "Premium Members",
                    value = metrics.premiumStats.totalPremiumMembers.toString(),
                    subtitle = "${metrics.premiumStats.monthlyPriceDisplay} • Play Billing Ready",
                    icon = Icons.Rounded.WorkspacePremium,
                    accent = Color(0xFFF59E0B),
                    valueTestTag = "admin_kpi_premium_members",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Premium Membership Statistics Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_premium_stats_card"),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Premium Membership Statistics",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TextButton(onClick = onOpenAdsAndPlansTab) {
                            Text("Ads & Plans")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Free Members",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = metrics.premiumStats.totalFreeMembers.toString(),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Verified Premium",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = metrics.premiumStats.totalPremiumMembers.toString(),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF59E0B)
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Plan Price",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = metrics.premiumStats.monthlyPriceDisplay,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Text(
                        text = "${metrics.premiumStats.billingStatusLabel} • Subscriptions activate only after verified Play Billing checkout.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Quick Actions Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onCreateCompetition,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("admin_overview_create_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Competition", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenSubmissionsTab,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("admin_overview_review_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FactCheck,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Review Entries", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Recently Created Competitions Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Recently Created Competitions",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("admin_recent_competitions_header")
                    )
                    Text(
                        text = "Shared live with participant Explore & Details screens",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onOpenCompetitionsTab) {
                    Text("Manage All")
                }
            }
        }

        items(metrics.recentlyCreatedCompetitions, key = { it.id }) { comp ->
            AdminRecentCompetitionRow(
                competition = comp,
                onEdit = { onEditCompetition(comp.id) },
                onPreview = { onPreviewCompetition(comp) }
            )
        }

        // Phase 5: Live Firestore Registrations
        item(key = "admin_live_registrations") {
            AdminRegistrationsSummaryCard(
                registrations = uiState.effectiveAdminRegistrations
            )
        }

        // Phase 5: Digital Certificates Management
        item(key = "admin_certificates_management") {
            AdminCertificatesManagementCard(
                certificates = uiState.adminCertificates,
                competitions = uiState.competitions,
                approvedSubmissions = uiState.effectiveAdminSubmissions.filter {
                    it.status == SubmissionStatus.APPROVED
                },
                onIssueCertificate = onIssueCertificate,
                onSetCertificateRevoked = onSetCertificateRevoked
            )
        }

        // Phase 5: Immutable Admin Audit Trail
        item(key = "admin_audit_trail") {
            AdminAuditTrailCard(
                auditLogs = uiState.adminAuditLogs
            )
        }
    }
}

@Composable
private fun AdminKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    valueTestTag: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.semantics(mergeDescendants = false) {},
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f)
                ) {
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag(valueTestTag)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminRecentCompetitionRow(
    competition: Competition,
    onEdit: () -> Unit,
    onPreview: () -> Unit
) {
    val accent = categoryAccentColor(competition.category)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_recent_comp_${competition.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryBadge(category = competition.category)
                    AdminPublishStatePill(isPublished = competition.isPublished)
                }
                Text(
                    text = competition.entryLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }

            Text(
                text = competition.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Slots: ${competition.registeredCount} occupied • ${competition.availableSlots} open / ${competition.totalSlots}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    status = competition.effectiveStatus,
                    isSlotsFull = competition.isSlotsFull
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onPreview,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preview", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
internal fun AdminPublishStatePill(
    isPublished: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = if (isPublished) {
        Color(0xFF1F6E4A).copy(alpha = 0.22f)
    } else {
        Color(0xFFF59E0B).copy(alpha = 0.18f)
    }
    val fg = if (isPublished) Color(0xFF4ADE80) else Color(0xFFFBBF24)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.4f))
    ) {
        Text(
            text = if (isPublished) "Published" else "Draft",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}
