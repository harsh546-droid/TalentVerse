package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.AdNetworkConfig
import com.example.data.model.Competition
import com.example.data.model.CompetitionRegistration
import com.example.data.model.MembershipTier
import com.example.data.model.UserSubmission
import com.example.ui.components.categoryAccentColor

@Composable
fun SingingCompetitionDetailScreen(
    competition: Competition,
    isBookmarked: Boolean,
    isReminded: Boolean,
    existingRegistration: CompetitionRegistration? = null,
    existingSubmission: UserSubmission? = null,
    adNetworkConfig: AdNetworkConfig = AdNetworkConfig(),
    membershipTier: MembershipTier = MembershipTier.FREE,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleReminder: () -> Unit,
    onOpenRegistration: (String) -> Unit = {},
    onOpenSubmission: (String) -> Unit,
    onOpenWinnersGallery: () -> Unit = {}
) {
    val accent = categoryAccentColor(competition.category)
    val checklistItems = remember {
        listOf(
            "Vocal warm-up & hydration completed",
            "Recording in a quiet room with balanced backing track",
            "Live unprocessed vocal take (no auto-tune)",
            "Runtime trimmed cleanly between 1:30 and 3:00 minutes"
        )
    }
    val checkedMap = remember {
        mutableStateMapOf(
            0 to true,
            1 to false,
            2 to false,
            3 to false
        )
    }
    val completedCount = checkedMap.values.count { it }

    CompetitionDetailScaffold(
        competition = competition,
        primaryActionLabel = "Submit Performance",
        isBookmarked = isBookmarked,
        isReminded = isReminded,
        existingRegistration = existingRegistration,
        existingSubmission = existingSubmission,
        adNetworkConfig = adNetworkConfig,
        membershipTier = membershipTier,
        onBack = onBack,
        onToggleBookmark = onToggleBookmark,
        onToggleReminder = onToggleReminder,
        onOpenRegistration = onOpenRegistration,
        onOpenSubmission = onOpenSubmission,
        onOpenWinnersGallery = onOpenWinnersGallery
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.32f))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Soundcheck Readiness",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "$completedCount/${checklistItems.size} ready",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                if (!competition.vocalKeyOrGenre.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = "Stage Format: ${competition.vocalKeyOrGenre}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }

                checklistItems.forEachIndexed { index, label ->
                    val isChecked = checkedMap[index] == true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { checkedMap[index] = !isChecked }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isChecked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                            contentDescription = label,
                            tint = if (isChecked) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isChecked) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}
