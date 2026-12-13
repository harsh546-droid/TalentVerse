package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.data.model.AdNetworkConfig
import com.example.data.model.Competition
import com.example.data.model.CompetitionRegistration
import com.example.data.model.MembershipTier
import com.example.data.model.UserSubmission
import com.example.ui.components.categoryAccentColor

@Composable
fun VoiceoverCompetitionDetailScreen(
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
    val clipboardManager = LocalClipboardManager.current
    var copiedScript by remember { mutableStateOf(false) }

    val scriptText = competition.sampleScript
        ?: "“Step closer to the microphone—every silence carries as much meaning as the words around it.”"

    CompetitionDetailScaffold(
        competition = competition,
        primaryActionLabel = "Submit Voice Reel",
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
            border = BorderStroke(1.dp, accent.copy(alpha = 0.34f))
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
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Audition Script Booth",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "~25 sec read",
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = accent.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "[CALM • MEASURED • SLIGHT MYSTERY]",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                        Text(
                            text = scriptText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(scriptText))
                        copiedScript = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = if (copiedScript) Icons.Rounded.Done else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (copiedScript) "Script Copied" else "Copy Audition Script",
                        color = accent
                    )
                }
            }
        }
    }
}
