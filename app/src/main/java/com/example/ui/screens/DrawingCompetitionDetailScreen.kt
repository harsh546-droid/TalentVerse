package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.example.data.model.AdNetworkConfig
import com.example.data.model.Competition
import com.example.data.model.CompetitionRegistration
import com.example.data.model.MembershipTier
import com.example.data.model.UserSubmission
import com.example.ui.components.categoryAccentColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrawingCompetitionDetailScreen(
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
    val mediums = competition.mediumOptions.ifEmpty {
        listOf("Acrylic", "Watercolor", "Oil", "Digital Paint", "Charcoal")
    }
    var selectedMedium by remember { mutableStateOf(mediums.first()) }

    val mediumTip = when (selectedMedium) {
        "Watercolor" -> "Capture cold-press paper grain in diffused window light so translucent washes stay true to life."
        "Digital Paint" -> "Export in sRGB at 300 DPI with subtle canvas texture to preserve fine brushwork depth."
        "Oil" -> "Avoid direct flash to prevent glare on wet or varnished impasto ridges—shoot at a slight angled light."
        "Charcoal", "Ink & Charcoal" -> "Keep contrast crisp without over-whitening the paper background so subtle midtone shading survives."
        else -> "Frame the artwork square to the lens and crop cleanly to the canvas edge before uploading."
    }

    CompetitionDetailScaffold(
        competition = competition,
        primaryActionLabel = "Submit Artwork",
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
            border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Atelier Medium Guide",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Tap a medium below to preview curator tips for presenting your piece:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    mediums.forEach { medium ->
                        val isSelected = medium == selectedMedium
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedMedium = medium },
                            label = { Text(medium) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.22f),
                                selectedLabelColor = accent
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.10f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = mediumTip,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
