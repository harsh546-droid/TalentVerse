package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CompetitionCategory
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MembershipTier
import com.example.ui.components.CategoryBadge
import com.example.ui.components.PremiumAvatarFrame
import com.example.ui.components.PremiumMemberBadge
import com.example.ui.components.PremiumVisibilityCard
import com.example.ui.components.categoryAccentColor
import com.example.ui.components.rememberPremiumVisualPalette
import com.example.ui.theme.TalentVerseThemeExtras
import java.util.Locale

/**
 * Top-3 leaderboard showcase ordered strictly by genuine competition score.
 * Highlights Premium creators with luminous framing and badge without ever altering rank positions.
 */
@Composable
fun LeaderboardTopPodium(
    entries: List<LeaderboardEntry>,
    onInspectEntry: (LeaderboardEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    if (entries.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "TOP PERFORMERS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            entries.take(3).forEach { entry ->
                PodiumCreatorTile(
                    entry = entry,
                    onClick = { onInspectEntry(entry) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PodiumCreatorTile(
    entry: LeaderboardEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = TalentVerseThemeExtras.colors
    val accent = categoryAccentColor(entry.category)
    val isPremium = entry.membershipTier == MembershipTier.PREMIUM
    val medalColor = when (entry.rank) {
        1 -> extras.medalGold
        2 -> extras.medalSilver
        else -> extras.medalBronze
    }

    val tileContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = medalColor.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, medalColor.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = medalColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "#${entry.rank}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = medalColor
                    )
                }
            }

            PremiumAvatarFrame(
                displayName = entry.creatorName,
                isPremium = isPremium,
                accentColor = accent,
                size = 46.dp
            )

            Text(
                text = entry.creatorName.substringBefore(" "),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            Text(
                text = entry.username,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            if (isPremium) {
                PremiumMemberBadge(
                    compact = true,
                    modifier = Modifier.testTag("leaderboard_podium_premium_badge_${entry.id}")
                )
            } else {
                Spacer(modifier = Modifier.height(18.dp))
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    text = formatLeaderboardScore(entry.competitionScore),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }

    if (isPremium) {
        PremiumVisibilityCard(
            modifier = modifier.testTag("leaderboard_podium_card_${entry.id}"),
            cornerRadius = 18.dp,
            onClick = onClick
        ) {
            tileContent()
        }
    } else {
        Card(
            modifier = modifier
                .testTag("leaderboard_podium_card_${entry.id}")
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = BorderStroke(
                width = if (entry.rank == 1) 1.2.dp else 1.dp,
                color = if (entry.rank == 1) medalColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            tileContent()
        }
    }
}

/**
 * Single ranked Leaderboard row.
 * - Premium members receive an elevated luminous card background, subtle corner glow, metallic border,
 *   crowned avatar ring, and a clearly visible Premium badge directly beside their username.
 * - Free members receive a crisp, readable Material 3 card.
 * - Both use identical score/rank presentation so rankings are strictly performance-driven.
 */
@Composable
fun LeaderboardRankRow(
    entry: LeaderboardEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = TalentVerseThemeExtras.colors
    val accent = categoryAccentColor(entry.category)
    val isPremium = entry.membershipTier == MembershipTier.PREMIUM
    val premiumPalette = rememberPremiumVisualPalette()
    val rankColor = when (entry.rank) {
        1 -> extras.medalGold
        2 -> extras.medalSilver
        3 -> extras.medalBronze
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val rowBody: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Rank Indicator
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (entry.rank <= 3) {
                    rankColor.copy(alpha = 0.16f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                border = if (entry.rank <= 3) {
                    BorderStroke(1.dp, rankColor.copy(alpha = 0.55f))
                } else {
                    null
                },
                modifier = Modifier.size(width = 40.dp, height = 40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "#${entry.rank}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (entry.rank <= 3) rankColor else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("leaderboard_rank_${entry.id}")
                    )
                }
            }

            // Creator Avatar Frame
            PremiumAvatarFrame(
                displayName = entry.creatorName,
                isPremium = isPremium,
                accentColor = accent,
                size = 44.dp
            )

            // Creator Identity, Username + Premium Badge, and Category Stats
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = entry.creatorName,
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
                        text = entry.username,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isPremium) premiumPalette.accentGold else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isPremium) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPremium) {
                        PremiumMemberBadge(
                            compact = true,
                            modifier = Modifier.testTag("leaderboard_premium_badge_${entry.id}")
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.category.shortTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "• ${entry.winsCount} wins • ${entry.competitionsEntered} entries",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Genuine Performance Score Column
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = formatLeaderboardScore(entry.competitionScore),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isPremium) premiumPalette.accentGold else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("leaderboard_score_${entry.id}")
                )
                Text(
                    text = "Jury Score",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (isPremium) {
        PremiumVisibilityCard(
            modifier = modifier.testTag("leaderboard_row_${entry.id}"),
            cornerRadius = 18.dp,
            onClick = onClick
        ) {
            rowBody()
        }
    } else {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .testTag("leaderboard_row_${entry.id}")
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            rowBody()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardCreatorBottomSheet(
    entry: LeaderboardEntry,
    onDismiss: () -> Unit,
    onExploreCategory: (CompetitionCategory) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = categoryAccentColor(entry.category)
    val isPremium = entry.membershipTier == MembershipTier.PREMIUM
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val fairGreen = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            val headerContent: @Composable () -> Unit = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    PremiumAvatarFrame(
                        displayName = entry.creatorName,
                        isPremium = isPremium,
                        accentColor = accent,
                        size = 56.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = entry.creatorName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${entry.username} • ${entry.city}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isPremium) {
                                PremiumMemberBadge(compact = true)
                            }
                        }
                    }
                }
            }

            if (isPremium) {
                PremiumVisibilityCard(cornerRadius = 20.dp) {
                    headerContent()
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    headerContent()
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryBadge(category = entry.category)
                Text(
                    text = "Rank #${entry.rank} • ${formatLeaderboardScore(entry.competitionScore)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LeaderboardStatTile(
                    label = "Competitions",
                    value = "${entry.competitionsEntered}",
                    modifier = Modifier.weight(1f)
                )
                LeaderboardStatTile(
                    label = "Wins",
                    value = "${entry.winsCount}",
                    modifier = Modifier.weight(1f)
                )
                LeaderboardStatTile(
                    label = "Certificates",
                    value = "${entry.certificatesCount}",
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MilitaryTech,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "SIGNATURE WORK",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = entry.signatureWorkTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = fairGreen.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, fairGreen.copy(alpha = 0.30f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isPremium) Icons.Rounded.WorkspacePremium else Icons.Rounded.Balance,
                        contentDescription = null,
                        tint = fairGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Rank #${entry.rank} is earned purely through verified competition scores. Premium membership provides visual styling only.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = {
                    onDismiss()
                    onExploreCategory(entry.category)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Explore ${entry.category.shortTitle} Competitions")
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun LeaderboardStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

internal fun formatLeaderboardScore(score: Double): String =
    String.format(Locale.US, "%.1f pts", score)
