package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.admin.UserRole
import com.example.data.model.AchievementCertificate
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.MembershipTier
import com.example.data.model.ThemeMode
import com.example.data.model.UserSubmission
import androidx.compose.runtime.rememberCoroutineScope
import com.example.data.model.ProfileThemePreset
import com.example.ui.components.AdvancedProfileAnalyticsCard
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CompactSubmissionAudioPlayer
import com.example.ui.components.CompetitionListCard
import com.example.ui.components.ExclusiveProfileThemeSelectorCard
import com.example.ui.components.MyCompetitionRegistrationCard
import com.example.ui.components.MySubmissionCard
import com.example.ui.components.PremiumMemberBadge
import com.example.ui.components.categoryAccentColor
import com.example.ui.theme.TalentVerseThemeExtras
import com.example.viewmodel.TalentVerseUiState
import java.util.Locale
import kotlinx.coroutines.launch

private val CreativeInterestCatalog = listOf(
    "Watercolor & Ink",
    "Digital Illustration",
    "Oil & Acrylic",
    "Acoustic Vocals",
    "Classical & Fusion",
    "Spoken Stories",
    "Flash Fiction",
    "Character Voiceover",
    "Documentary Narration"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    uiState: TalentVerseUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onUpdateProfile: (
        displayName: String,
        bio: String,
        city: String,
        primaryDiscipline: CompetitionCategory,
        username: String?,
        creativeInterests: List<String>?,
        profileBannerTagline: String?
    ) -> Unit,
    onUpdateAvatar: (String?) -> Unit = {},
    onOpenPremiumMembership: () -> Unit = {},
    onOpenCompetition: (Competition) -> Unit,
    onToggleBookmark: (String) -> Unit,
    onToggleReminder: (String) -> Unit,
    onOpenExplore: () -> Unit,
    onSelectTab: (Int) -> Unit = {},
    onOpenSubmission: (String) -> Unit = {},
    onOpenAdminDashboard: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onSelectProfileTheme: suspend (ProfileThemePreset) -> Result<Unit> = { Result.success(Unit) },
    modifier: Modifier = Modifier
) {
    val profile = uiState.profile
    val isActivePremium = uiState.membershipStatus.isActivePremium ||
        profile.membershipTier == MembershipTier.PREMIUM
    val accent = if (isActivePremium && profile.selectedProfileTheme != ProfileThemePreset.CLASSIC_STUDIO) {
        Color(profile.selectedProfileTheme.accentHex)
    } else {
        categoryAccentColor(profile.primaryDiscipline)
    }
    val selectedTab = uiState.selectedProfileTab.coerceIn(0, 3)
    var showEditDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var themeFeedback by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    // Zero-permission Android Photo Picker for Profile Picture (Google Play compliant)
    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdateAvatar(uri.toString())
        }
    }

    val initials = remember(profile.displayName) {
        profile.displayName
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "TV" }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .testTag("profile_scroll_list"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Creator Header Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "PORTFOLIO & STUDIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(id = R.string.profile_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFF59E0B).copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f))
                        ) {
                            IconButton(
                                onClick = onOpenAdminDashboard,
                                modifier = Modifier.testTag("open_admin_dashboard_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = stringResource(id = R.string.admin_dashboard_title),
                                    tint = Color(0xFFF59E0B)
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            IconButton(
                                onClick = { showEditDialog = true },
                                modifier = Modifier.testTag("profile_edit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit profile",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Profile Picture with Zero-Permission Photo Picker
                            Box(
                                modifier = Modifier.size(76.dp),
                                contentAlignment = Alignment.BottomEnd
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(CircleShape)
                                        .background(
                                            brush = Brush.linearGradient(
                                                colors = listOf(
                                                    MaterialTheme.colorScheme.primary,
                                                    accent
                                                )
                                            )
                                        )
                                        .clickable {
                                            avatarPickerLauncher.launch(
                                                PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                )
                                            )
                                        }
                                        .testTag("profile_avatar_container"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!profile.avatarUri.isNullOrBlank()) {
                                        AsyncImage(
                                            model = profile.avatarUri,
                                            contentDescription = "${profile.displayName} profile picture",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            text = initials,
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.surfaceContainerLow),
                                    modifier = Modifier
                                        .size(28.dp)
                                        .testTag("profile_pick_avatar_button")
                                        .clickable {
                                            avatarPickerLauncher.launch(
                                                PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                )
                                            )
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.PhotoCamera,
                                            contentDescription = "Change profile picture",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = profile.displayName,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .testTag("profile_display_name")
                                    )
                                    if (isActivePremium) {
                                        PremiumMemberBadge(compact = true)
                                    }
                                }
                                Text(
                                    text = "${profile.handle} • ${profile.joinedLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("profile_username_label")
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = profile.city,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Primary Discipline + Membership Tier Badge Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryBadge(category = profile.primaryDiscipline)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (profile.membershipTier == MembershipTier.PREMIUM) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (profile.membershipTier == MembershipTier.PREMIUM) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier.testTag("profile_membership_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WorkspacePremium,
                                        contentDescription = null,
                                        tint = if (profile.membershipTier == MembershipTier.PREMIUM) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = profile.membershipTier.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        if (profile.profileBannerTagline.isNotBlank()) {
                            Text(
                                text = "“${profile.profileBannerTagline}”",
                                style = MaterialTheme.typography.labelLarge,
                                color = accent
                            )
                        }

                        Text(
                            text = profile.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("profile_bio_text")
                        )

                        // Creative Interests Chips
                        if (profile.creativeInterests.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "CREATIVE INTERESTS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.testTag("profile_interests_row")
                                ) {
                                    profile.creativeInterests.forEach { interest ->
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = accent.copy(alpha = 0.12f),
                                            border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
                                        ) {
                                            Text(
                                                text = interest,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Stats Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProfileStatPill(
                                value = uiState.registrations.size.toString(),
                                label = "Joined",
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatPill(
                                value = uiState.submissions.size.toString(),
                                label = "Portfolio",
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatPill(
                                value = profile.certificates.size.toString(),
                                label = "Awards",
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatPill(
                                value = uiState.bookmarkedIds.size.toString(),
                                label = "Saved",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Optional Premium Membership Card (₹29/month — Google Play Billing Ready)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_premium_membership_card")
                        .clickable(onClick = onOpenPremiumMembership),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                        ) {
                            Box(
                                modifier = Modifier.size(44.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(id = R.string.premium_membership_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        text = uiState.membershipPlan.priceDisplay,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Optional profile badge, exclusive themes & analytics • Zero judging advantage",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open Premium Membership",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Authenticated Account & Sign Out Card (or local prototype fallback)
                val authUser = uiState.authenticatedUser
                if (authUser != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_account_card"),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(id = R.string.profile_cloud_synced),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = buildString {
                                            if (!authUser.email.isNullOrBlank()) {
                                                append(authUser.email)
                                                append(" • ")
                                            }
                                            append("UID ")
                                            append(authUser.uid.take(8))
                                            append("…")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("profile_account_email_uid")
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showSignOutDialog = true },
                                    modifier = Modifier.testTag("profile_sign_out_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(id = R.string.profile_sign_out),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                            if (!uiState.cloudProfileSyncWarning.isNullOrBlank()) {
                                Text(
                                    text = uiState.cloudProfileSyncWarning,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                } else {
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudQueue,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.profile_cloud_ready),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Admin Dashboard Entry (Shown only for verified Admins or Development Prototype mode)
                if (uiState.adminAccess.role == UserRole.ADMIN) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_admin_dashboard_card")
                            .clickable(onClick = onOpenAdminDashboard),
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFFF59E0B).copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.42f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFF59E0B).copy(alpha = 0.20f)
                            ) {
                                Box(
                                    modifier = Modifier.size(40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = Color(0xFFF59E0B),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.admin_dashboard_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFFF59E0B).copy(alpha = 0.22f)
                                    ) {
                                        Text(
                                            text = uiState.adminAccess.badgeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFF59E0B),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(id = R.string.admin_dashboard_entry_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Open Admin Dashboard",
                                tint = Color(0xFFF59E0B)
                            )
                        }
                    }
                }
            }
        }

        // Appearance Theme Switcher
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Appearance Theme",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = uiState.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = ThemeMode.entries.size
                                ),
                                icon = {
                                    val icon = when (mode) {
                                        ThemeMode.DARK -> Icons.Rounded.DarkMode
                                        ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                        ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
                                    }
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                            ) {
                                Text(mode.label)
                            }
                        }
                    }
                }
            }
        }

        // Exclusive Profile Studio Themes (Server-verified Premium perks)
        item {
            ExclusiveProfileThemeSelectorCard(
                selectedTheme = profile.selectedProfileTheme,
                isActivePremium = isActivePremium,
                onSelectTheme = { preset ->
                    coroutineScope.launch {
                        val result = onSelectProfileTheme(preset)
                        themeFeedback = result.fold(
                            onSuccess = { "Profile theme updated to ${preset.displayName}." },
                            onFailure = { err ->
                                err.localizedMessage ?: "Upgrade to verified Premium to unlock this theme."
                            }
                        )
                    }
                },
                onOpenPremiumUpgrade = onOpenPremiumMembership,
                feedbackMessage = themeFeedback,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // Advanced Profile Analytics (Real Firestore metrics; locked until verified Premium)
        item {
            AdvancedProfileAnalyticsCard(
                analytics = uiState.creatorAnalytics,
                isActivePremium = isActivePremium,
                onOpenPremiumUpgrade = onOpenPremiumMembership,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // 4 Portfolio Tabs: Participation History, Portfolio (Artwork Gallery + Audio Portfolio), Awards & Certificates, Saved
        item {
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 20.dp,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { onSelectTab(0) },
                    text = {
                        Text(
                            text = "History (${uiState.registrations.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("profile_tab_my_competitions")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { onSelectTab(1) },
                    text = {
                        Text(
                            text = "Portfolio (${uiState.submissions.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("profile_tab_submissions")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { onSelectTab(2) },
                    text = {
                        Text(
                            text = "Awards (${profile.certificates.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("profile_tab_awards")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { onSelectTab(3) },
                    text = {
                        Text(
                            text = "Saved (${uiState.bookmarkedCompetitions.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("profile_tab_saved")
                )
            }
        }

        when (selectedTab) {
            // TAB 0: Competition Participation History
            0 -> {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.my_competitions_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.testTag("my_competitions_section_header")
                        )
                        Text(
                            text = "Competition participation history & active free passes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (uiState.registrations.isEmpty()) {
                    item {
                        ProfileEmptyCard(
                            title = "No competitions joined yet",
                            message = "Join any free competition to reserve your spot and build your participation history here.",
                            actionLabel = "Explore Competitions",
                            onAction = onOpenExplore
                        )
                    }
                } else {
                    items(uiState.registrations, key = { it.registrationId }) { registration ->
                        val linkedCompetition = uiState.competitionById(registration.competitionId)
                        val existingSub = uiState.submissionFor(registration.competitionId)
                        val canSubmit = linkedCompetition != null &&
                            existingSub == null &&
                            linkedCompetition.canAcceptSubmissions(System.currentTimeMillis())
                        MyCompetitionRegistrationCard(
                            registration = registration,
                            canSubmitEntry = canSubmit,
                            onOpenDetails = {
                                linkedCompetition?.let(onOpenCompetition)
                            },
                            onSubmitEntry = {
                                onOpenSubmission(registration.competitionId)
                            },
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                }
            }

            // TAB 1: Artwork Gallery + Audio Portfolio + My Submissions
            1 -> {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.my_submissions_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.testTag("my_submissions_section_header")
                        )
                        Text(
                            text = "Your artwork gallery, audio portfolio, and submitted entries",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Artwork Gallery Section
                item {
                    ArtworkGallerySection(
                        artworks = uiState.artworkGallerySubmissions,
                        onOpenCompetition = { sub ->
                            uiState.competitionById(sub.competitionId)?.let(onOpenCompetition)
                        },
                        onExploreDrawing = onOpenExplore
                    )
                }

                // Audio Portfolio Section
                item {
                    AudioPortfolioSection(
                        audioEntries = uiState.audioPortfolioSubmissions,
                        onOpenCompetition = { sub ->
                            uiState.competitionById(sub.competitionId)?.let(onOpenCompetition)
                        },
                        onExploreAudio = onOpenExplore
                    )
                }

                if (uiState.submissions.isNotEmpty()) {
                    item {
                        Text(
                            text = "All Submission Receipts (${uiState.submissions.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                    items(uiState.submissions, key = { it.id }) { submission ->
                        MySubmissionCard(
                            submission = submission,
                            onClick = {
                                uiState.competitionById(submission.competitionId)?.let(onOpenCompetition)
                            },
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                }
            }

            // TAB 2: Achievements & Certificates
            2 -> {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Achievements & Certificates",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.testTag("profile_awards_section_header")
                        )
                        Text(
                            text = "Verified digital honors earned from TalentVerse free competitions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (profile.certificates.isEmpty()) {
                    item {
                        ProfileEmptyCard(
                            title = "No certificates earned yet",
                            message = "Participate in free creative competitions to earn verified certificates and community badges.",
                            actionLabel = "Explore Competitions",
                            onAction = onOpenExplore
                        )
                    }
                } else {
                    items(profile.certificates, key = { it.id }) { cert ->
                        AchievementCertificateCard(
                            certificate = cert,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                }
            }

            // TAB 3: Saved Competitions
            else -> {
                val saved = uiState.bookmarkedCompetitions
                if (saved.isEmpty()) {
                    item {
                        ProfileEmptyCard(
                            title = "No saved competitions",
                            message = "Bookmark competitions you want to revisit later from Home or Explore.",
                            actionLabel = "Browse Competitions",
                            onAction = onOpenExplore
                        )
                    }
                } else {
                    items(saved, key = { it.id }) { comp ->
                        CompetitionListCard(
                            competition = comp,
                            isBookmarked = true,
                            isReminded = comp.id in uiState.remindedIds,
                            onClick = { onOpenCompetition(comp) },
                            onToggleBookmark = { onToggleBookmark(comp.id) },
                            onToggleReminder = { onToggleReminder(comp.id) },
                            modifier = Modifier.padding(horizontal = 20.dp)
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        var nameInput by remember { mutableStateOf(profile.displayName) }
        var usernameInput by remember { mutableStateOf(profile.handle.removePrefix("@")) }
        var cityInput by remember { mutableStateOf(profile.city) }
        var taglineInput by remember { mutableStateOf(profile.profileBannerTagline) }
        var bioInput by remember { mutableStateOf(profile.bio) }
        var disciplineInput by remember { mutableStateOf(profile.primaryDiscipline) }
        var selectedInterests by remember { mutableStateOf(profile.creativeInterests.toSet()) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Customize Creator Profile") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                avatarPickerLauncher.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Profile Photo")
                        }
                        if (!profile.avatarUri.isNullOrBlank()) {
                            TextButton(onClick = { onUpdateAvatar(null) }) {
                                Text("Remove")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_edit_name_input")
                    )
                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { usernameInput = it },
                        label = { Text("Username") },
                        prefix = { Text("@") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_edit_username_input")
                    )
                    OutlinedTextField(
                        value = cityInput,
                        onValueChange = { cityInput = it },
                        label = { Text("City") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_edit_city_input")
                    )
                    OutlinedTextField(
                        value = taglineInput,
                        onValueChange = { taglineInput = it },
                        label = { Text("Studio Tagline") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_edit_tagline_input")
                    )
                    OutlinedTextField(
                        value = bioInput,
                        onValueChange = { bioInput = it },
                        label = { Text("Creative Bio") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_edit_bio_input")
                    )

                    Text(
                        text = "Primary Discipline",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CompetitionCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = disciplineInput == cat,
                                onClick = { disciplineInput = cat },
                                label = { Text(cat.shortTitle) }
                            )
                        }
                    }

                    Text(
                        text = "Creative Interests (${selectedInterests.size} selected)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CreativeInterestCatalog.forEach { interest ->
                            val picked = interest in selectedInterests
                            val chipTag = "profile_interest_chip_${
                                interest.lowercase(Locale.US).replace("[^a-z0-9]+".toRegex(), "_")
                            }"
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedInterests = if (picked) {
                                        selectedInterests - interest
                                    } else {
                                        selectedInterests + interest
                                    }
                                },
                                label = { Text(interest) },
                                modifier = Modifier.testTag(chipTag),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(
                            nameInput,
                            bioInput,
                            cityInput,
                            disciplineInput,
                            usernameInput,
                            selectedInterests.toList(),
                            taglineInput
                        )
                        showEditDialog = false
                    },
                    modifier = Modifier.testTag("profile_edit_save_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = {
                Text(
                    text = stringResource(id = R.string.profile_sign_out_dialog_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(id = R.string.profile_sign_out_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button")
                ) {
                    Text(stringResource(id = R.string.profile_sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ArtworkGallerySection(
    artworks: List<UserSubmission>,
    onOpenCompetition: (UserSubmission) -> Unit,
    onExploreDrawing: () -> Unit
) {
    val drawingAccent = categoryAccentColor(CompetitionCategory.DRAWING)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_artwork_gallery_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Brush,
                    contentDescription = null,
                    tint = drawingAccent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Artwork Gallery (${artworks.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = "JPG • PNG",
                style = MaterialTheme.typography.labelSmall,
                color = drawingAccent
            )
        }

        if (artworks.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "No uploaded artworks yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Submit drawings or paintings in any free Drawing competition to showcase them here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = onExploreDrawing) {
                        Text("Join Free")
                    }
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(artworks, key = { it.id }) { art ->
                    Card(
                        modifier = Modifier
                            .width(196.dp)
                            .testTag("artwork_gallery_card_${art.id}")
                            .clickable { onOpenCompetition(art) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        border = BorderStroke(1.dp, drawingAccent.copy(alpha = 0.30f))
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(126.dp)
                                    .background(drawingAccent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!art.displayImageModel.isNullOrBlank()) {
                                    AsyncImage(
                                        model = art.displayImageModel,
                                        contentDescription = art.entryTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Brush,
                                        contentDescription = null,
                                        tint = drawingAccent,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = art.entryTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = art.competitionTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioPortfolioSection(
    audioEntries: List<UserSubmission>,
    onOpenCompetition: (UserSubmission) -> Unit,
    onExploreAudio: () -> Unit
) {
    val audioAccent = categoryAccentColor(CompetitionCategory.SINGING)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .testTag("profile_audio_portfolio_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = audioAccent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Audio Portfolio (${audioEntries.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = "MP3 • WAV",
                style = MaterialTheme.typography.labelSmall,
                color = audioAccent
            )
        }

        if (audioEntries.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "No audio recordings yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Upload MP3 or WAV performances in Singing, Storytelling, or Voiceover competitions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = onExploreAudio) {
                        Text("Explore")
                    }
                }
            }
        } else {
            audioEntries.forEach { entry ->
                val catAccent = categoryAccentColor(entry.category)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_portfolio_card_${entry.id}")
                        .clickable { onOpenCompetition(entry) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, catAccent.copy(alpha = 0.28f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.entryTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.competitionTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            CategoryBadge(category = entry.category)
                        }

                        val source = entry.playableAudioSource
                        if (!source.isNullOrBlank()) {
                            CompactSubmissionAudioPlayer(
                                audioSource = source,
                                fileName = entry.attachmentName,
                                mimeType = entry.mimeType,
                                durationMillis = entry.durationMillis,
                                accent = catAccent,
                                testTagPrefix = "portfolio_audio_${entry.id}"
                            )
                        } else if (!entry.attachmentName.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = catAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${entry.attachmentName} • Archived Audio Entry",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AchievementCertificateCard(
    certificate: AchievementCertificate,
    modifier: Modifier = Modifier
) {
    val accent = categoryAccentColor(certificate.category)
    val extras = TalentVerseThemeExtras.colors

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("certificate_card_${certificate.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, extras.medalGold.copy(alpha = 0.42f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            extras.medalGold.copy(alpha = 0.12f),
                            Color.Transparent
                        )
                    )
                )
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
                    Surface(
                        shape = CircleShape,
                        color = extras.medalGold.copy(alpha = 0.18f)
                    ) {
                        Box(
                            modifier = Modifier.size(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = extras.medalGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = extras.medalGold.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = certificate.badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = extras.medalGold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                CategoryBadge(category = certificate.category)
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = certificate.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = certificate.competitionTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = accent
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = Color(0xFF4ADE80),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Code: ${certificate.verificationCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Issued ${certificate.issuedDateLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ProfileStatPill(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ProfileEmptyCard(
    title: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
