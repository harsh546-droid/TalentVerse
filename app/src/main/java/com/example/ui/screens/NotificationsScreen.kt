package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AppNotification
import com.example.data.model.NotificationPreferences
import com.example.data.model.NotificationType
import com.example.viewmodel.TalentVerseUiState

private enum class NotificationFilterTab {
    ALL,
    UNREAD,
    READ
}

@Composable
fun NotificationsScreen(
    uiState: TalentVerseUiState,
    onNotificationClick: (AppNotification) -> Unit,
    onMarkAllRead: () -> Unit,
    onDeleteNotification: (String) -> Unit = {},
    onUpdatePreferences: (NotificationPreferences) -> Unit = {},
    onPushPermissionGranted: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeFilter by rememberSaveable { mutableStateOf(NotificationFilterTab.ALL) }
    var showPreferencesSheet by rememberSaveable { mutableStateOf(false) }

    val requiresRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    var hasPostNotificationsPermission by remember(context) {
        mutableStateOf(
            !requiresRuntimePermission || ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedOnce by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPostNotificationsPermission = granted
        if (granted) {
            permissionDeniedOnce = false
            onPushPermissionGranted()
        } else {
            permissionDeniedOnce = true
        }
    }

    val unreadList = uiState.unreadNotifications
    val readList = uiState.readNotifications
    val pushStatus = uiState.pushNotificationStatus

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("notifications_scroll_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header with Unread Count, Mark All Read, and Preferences button
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 16.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "NOTIFICATION CENTER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.notifications_title),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (uiState.unreadNotificationsCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.testTag("notifications_header_unread_badge")
                                ) {
                                    Text(
                                        text = "${uiState.unreadNotificationsCount} new",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        IconButton(
                            onClick = { showPreferencesSheet = true },
                            modifier = Modifier.testTag("notifications_preferences_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Notification preferences",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Filter Chips + Mark All Read action
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = activeFilter == NotificationFilterTab.ALL,
                                onClick = { activeFilter = NotificationFilterTab.ALL },
                                label = { Text("All (${uiState.notifications.size})") },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("notifications_filter_all")
                            )
                        }
                        item {
                            FilterChip(
                                selected = activeFilter == NotificationFilterTab.UNREAD,
                                onClick = { activeFilter = NotificationFilterTab.UNREAD },
                                label = { Text("Unread (${unreadList.size})") },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                                ),
                                modifier = Modifier.testTag("notifications_filter_unread")
                            )
                        }
                        item {
                            FilterChip(
                                selected = activeFilter == NotificationFilterTab.READ,
                                onClick = { activeFilter = NotificationFilterTab.READ },
                                label = { Text("Read (${readList.size})") },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("notifications_filter_read")
                            )
                        }
                    }

                    if (uiState.unreadNotificationsCount > 0) {
                        TextButton(
                            onClick = onMarkAllRead,
                            modifier = Modifier.testTag("notifications_mark_all_read")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(stringResource(id = R.string.action_mark_all_read))
                        }
                    }
                }
            }
        }

        // Transparent FCM Push & Android 13+ Notification Permission Status
        item(key = "notifications_fcm_status") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("notifications_fcm_status_card"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (hasPostNotificationsPermission) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Rounded.CloudQueue
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = pushStatus.bannerTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = pushStatus.bannerDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (requiresRuntimePermission) {
                                Text(
                                    text = when {
                                        hasPostNotificationsPermission ->
                                            "System alert permission granted • Channels active for competitions, reviews, and winners."
                                        permissionDeniedOnce ->
                                            "System alert permission denied • In-app Firestore notifications remain active. You can enable OS alerts anytime in Android Settings."
                                        else ->
                                            "Enable Android 13+ notification alerts to receive system push banners when competitions, reviews, or winners are announced."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasPostNotificationsPermission) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }

                    if (requiresRuntimePermission && !hasPostNotificationsPermission) {
                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("notifications_request_permission_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Enable Push Alerts")
                        }
                    }
                }
            }
        }

        val visibleCount = when (activeFilter) {
            NotificationFilterTab.ALL -> uiState.notifications.size
            NotificationFilterTab.UNREAD -> unreadList.size
            NotificationFilterTab.READ -> readList.size
        }

        if (visibleCount == 0) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("notifications_empty_state"),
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
                            imageVector = Icons.Rounded.NotificationsNone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = when (activeFilter) {
                                NotificationFilterTab.UNREAD -> "You're all caught up—no unread notifications."
                                NotificationFilterTab.READ -> "No read notifications yet."
                                NotificationFilterTab.ALL -> stringResource(id = R.string.notifications_empty)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            // Separated UNREAD Section
            if ((activeFilter == NotificationFilterTab.ALL || activeFilter == NotificationFilterTab.UNREAD) &&
                unreadList.isNotEmpty()
            ) {
                item(key = "section_unread") {
                    Text(
                        text = "UNREAD (${unreadList.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 2.dp)
                            .testTag("notifications_unread_section_header")
                    )
                }
                items(unreadList, key = { it.id }) { item ->
                    NotificationCard(
                        notification = item,
                        onClick = { onNotificationClick(item) },
                        onDelete = { onDeleteNotification(item.id) },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }

            // Separated READ Section
            if ((activeFilter == NotificationFilterTab.ALL || activeFilter == NotificationFilterTab.READ) &&
                readList.isNotEmpty()
            ) {
                item(key = "section_read") {
                    Text(
                        text = "EARLIER • READ (${readList.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 2.dp)
                            .testTag("notifications_read_section_header")
                    )
                }
                items(readList, key = { it.id }) { item ->
                    NotificationCard(
                        notification = item,
                        onClick = { onNotificationClick(item) },
                        onDelete = { onDeleteNotification(item.id) },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }
    }

    if (showPreferencesSheet) {
        NotificationPreferencesSheet(
            preferences = uiState.notificationPreferences,
            pushStatus = pushStatus,
            onUpdatePreferences = onUpdatePreferences,
            onDismiss = { showPreferencesSheet = false }
        )
    }
}

@Composable
private fun NotificationCard(
    notification: AppNotification,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = notificationAccentColor(notification.type)
    val icon = notificationIcon(notification.type)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("notification_card_${notification.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (notification.isUnread) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        border = BorderStroke(
            width = if (notification.isUnread) 1.2.dp else 1.dp,
            color = if (notification.isUnread) {
                accent.copy(alpha = 0.50f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.16f)
            ) {
                Box(
                    modifier = Modifier.size(42.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = notification.type.displayLabel,
                        tint = accent,
                        modifier = Modifier.size(21.dp)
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
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = notification.type.displayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (notification.isUnread) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                }

                Text(
                    text = notification.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (notification.isUnread) FontWeight.Bold else FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = notification.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = notification.dateTimeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.testTag("notification_datetime_${notification.id}")
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_notification_${notification.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete notification",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun notificationAccentColor(type: NotificationType): Color = when (type) {
    NotificationType.NEW_COMPETITION -> MaterialTheme.colorScheme.primary
    NotificationType.REGISTRATION -> Color(0xFF10B981)
    NotificationType.SUBMISSION -> MaterialTheme.colorScheme.primary
    NotificationType.SUBMISSION_REVIEW -> Color(0xFF6366F1)
    NotificationType.DEADLINE -> MaterialTheme.colorScheme.secondary
    NotificationType.WINNER -> Color(0xFFF59E0B)
    NotificationType.CERTIFICATE -> Color(0xFF10B981)
    NotificationType.PREMIUM_MEMBERSHIP -> Color(0xFFE6B450)
    NotificationType.PLATFORM_ANNOUNCEMENT,
    NotificationType.ANNOUNCEMENT -> MaterialTheme.colorScheme.tertiary
}

private fun notificationIcon(type: NotificationType): ImageVector = when (type) {
    NotificationType.NEW_COMPETITION -> Icons.Rounded.AutoAwesome
    NotificationType.REGISTRATION -> Icons.Rounded.HowToReg
    NotificationType.SUBMISSION -> Icons.Rounded.UploadFile
    NotificationType.SUBMISSION_REVIEW -> Icons.Rounded.CheckCircle
    NotificationType.DEADLINE -> Icons.Rounded.Schedule
    NotificationType.WINNER -> Icons.Rounded.EmojiEvents
    NotificationType.CERTIFICATE -> Icons.Rounded.Verified
    NotificationType.PREMIUM_MEMBERSHIP -> Icons.Rounded.WorkspacePremium
    NotificationType.PLATFORM_ANNOUNCEMENT,
    NotificationType.ANNOUNCEMENT -> Icons.Rounded.Campaign
}
