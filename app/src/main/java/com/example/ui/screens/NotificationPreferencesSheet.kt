package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.NotificationPreferences
import com.example.data.model.PushNotificationStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationPreferencesSheet(
    preferences: NotificationPreferences,
    pushStatus: PushNotificationStatus,
    onUpdatePreferences: (NotificationPreferences) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("notification_preferences_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "NOTIFICATION PREFERENCES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Control Your Alerts",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Choose which in-app events generate notifications. Preferences automatically map to Firebase Cloud Messaging topics for future push delivery.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PreferenceToggleRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "New Competition Announcements",
                subtitle = "Alerts when new free competitions open or publish",
                checked = preferences.competitionAnnouncements,
                testTag = "pref_toggle_competitions",
                onCheckedChange = {
                    onUpdatePreferences(preferences.copy(competitionAnnouncements = it))
                }
            )
            PreferenceToggleRow(
                icon = Icons.Rounded.UploadFile,
                title = "Registrations & Submissions",
                subtitle = "Registration confirmations, upload receipts, and review outcomes",
                checked = preferences.registrationAndSubmissions,
                testTag = "pref_toggle_submissions",
                onCheckedChange = {
                    onUpdatePreferences(preferences.copy(registrationAndSubmissions = it))
                }
            )
            PreferenceToggleRow(
                icon = Icons.Rounded.Schedule,
                title = "Competition Deadline Reminders",
                subtitle = "Reminders you pin for upcoming registration and submission dates",
                checked = preferences.deadlineReminders,
                testTag = "pref_toggle_deadlines",
                onCheckedChange = {
                    onUpdatePreferences(preferences.copy(deadlineReminders = it))
                }
            )
            PreferenceToggleRow(
                icon = Icons.Rounded.EmojiEvents,
                title = "Winners & Certificates",
                subtitle = "Winner announcements and newly available verified certificates",
                checked = preferences.winnerAndCertificates,
                testTag = "pref_toggle_winners",
                onCheckedChange = {
                    onUpdatePreferences(preferences.copy(winnerAndCertificates = it))
                }
            )
            PreferenceToggleRow(
                icon = Icons.Rounded.WorkspacePremium,
                title = "Premium Membership Updates",
                subtitle = "Verified Google Play Billing subscription status updates",
                checked = preferences.premiumUpdates,
                testTag = "pref_toggle_premium",
                onCheckedChange = {
                    onUpdatePreferences(preferences.copy(premiumUpdates = it))
                }
            )
            PreferenceToggleRow(
                icon = Icons.Rounded.Campaign,
                title = "Platform Announcements",
                subtitle = "Important TalentVerse community notices and feature launches",
                checked = preferences.platformAnnouncements,
                testTag = "pref_toggle_platform",
                onCheckedChange = {
                    onUpdatePreferences(preferences.copy(platformAnnouncements = it))
                }
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                            text = "FCM Topic Readiness (${pushStatus.subscribedFcmTopics.size} active)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (pushStatus.subscribedFcmTopics.isEmpty()) {
                                "All push topics paused."
                            } else {
                                "Topics prepared: ${pushStatus.subscribedFcmTopics.joinToString(", ")}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun PreferenceToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
