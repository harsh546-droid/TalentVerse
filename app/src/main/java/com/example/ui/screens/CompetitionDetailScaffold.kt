package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AdNetworkConfig
import com.example.data.model.AdPlacementId
import com.example.data.model.Competition
import com.example.data.model.CompetitionDetailUiState
import com.example.data.model.CompetitionRegistration
import com.example.data.model.JoinActionState
import com.example.data.model.MembershipTier
import com.example.data.model.UserSubmission
import com.example.ui.components.CategoryBadge
import com.example.ui.components.JudgingRubricCard
import com.example.ui.components.StatusPill
import com.example.ui.components.TalentVerseBannerAdSlot
import com.example.ui.components.categoryAccentColor
import com.example.ui.theme.TalentVerseThemeExtras

/**
 * State host handling Loading, Empty, Error, and Success states for any
 * Competition Details screen while preserving top-bar and system Back navigation.
 */
@Composable
fun CompetitionDetailStateHost(
    detailState: CompetitionDetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    content: @Composable (Competition) -> Unit
) {
    when (detailState) {
        is CompetitionDetailUiState.Loading -> {
            DetailStateContainer(
                onBack = onBack,
                testTag = "detail_loading_state"
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Loading competition details…",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Preparing rules, slot availability, and recognition details.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        is CompetitionDetailUiState.Empty -> {
            DetailStateContainer(
                onBack = onBack,
                testTag = "detail_empty_state"
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Box(
                        modifier = Modifier.size(64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inbox,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Competition Unavailable",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = detailState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("detail_empty_back_button")
                ) {
                    Text("Back to Competitions")
                }
            }
        }

        is CompetitionDetailUiState.Error -> {
            DetailStateContainer(
                onBack = onBack,
                testTag = "detail_error_state"
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Box(
                        modifier = Modifier.size(64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Couldn't Load Competition",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = detailState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onBack,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Go Back")
                    }
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("detail_retry_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry")
                    }
                }
            }
        }

        is CompetitionDetailUiState.Success -> content(detailState.competition)
    }
}

@Composable
private fun DetailStateContainer(
    onBack: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(id = R.string.action_back)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 28.dp)
                .testTag(testTag),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompetitionDetailScaffold(
    competition: Competition,
    primaryActionLabel: String,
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
    onOpenWinnersGallery: () -> Unit = {},
    disciplineSpotlightContent: @Composable () -> Unit
) {
    val accent = categoryAccentColor(competition.category)
    val extras = TalentVerseThemeExtras.colors
    val joinState = competition.resolveJoinActionState()

    val filledFraction = if (competition.totalSlots > 0) {
        (competition.registeredCount.toFloat() / competition.totalSlots.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 10.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    existingSubmission != null ->
                                        "Submitted • ID: ${existingSubmission.submissionId}"
                                    existingRegistration != null ->
                                        "Registered • ID: ${existingRegistration.registrationId}"
                                    else ->
                                        "Participation: ${competition.entryLabel}"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = when {
                                    existingSubmission != null -> Color(0xFFFBBF24)
                                    existingRegistration != null -> Color(0xFF4ADE80)
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.testTag("detail_bottom_status_label")
                            )
                            Text(
                                text = when (joinState) {
                                    JoinActionState.CAN_JOIN,
                                    JoinActionState.SUBMISSION_OPEN -> {
                                        "${competition.availableSlots} of ${competition.totalSlots} slots available"
                                    }
                                    JoinActionState.SLOTS_FULL -> "0 of ${competition.totalSlots} slots available"
                                    JoinActionState.REGISTRATION_CLOSED -> "Registration closed • ${competition.registrationDeadline}"
                                    JoinActionState.SUBMISSION_CLOSED -> "Submissions locked • ${competition.submissionDeadline}"
                                    JoinActionState.UNDER_EVALUATION -> "Jury scoring in progress • ${competition.scheduleDateLabel}"
                                    JoinActionState.RESULTS_ANNOUNCED -> "Winners published • Explore the laureates"
                                    JoinActionState.COMPLETED -> "Competition concluded • Registration disabled"
                                    JoinActionState.UPCOMING -> "${competition.scheduleDateLabel} • ${competition.totalSlots} total slots"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (joinState == JoinActionState.SLOTS_FULL) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    accent
                                }
                            )
                        }
                        if (existingRegistration != null) {
                            TextButton(
                                onClick = { onOpenRegistration(competition.id) },
                                modifier = Modifier.testTag("detail_view_pass_button")
                            ) {
                                Text(
                                    text = "View Pass",
                                    color = accent
                                )
                            }
                        }
                    }

                    val registeredCanStillSubmit = existingRegistration != null &&
                        competition.canAcceptSubmissions(System.currentTimeMillis())

                    when {
                        existingSubmission != null -> {
                            Button(
                                onClick = { onOpenSubmission(competition.id) },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("detail_view_submission_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = Color(0xFF0E111A)
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Submitted • ${existingSubmission.status.label}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }

                        registeredCanStillSubmit -> {
                            Button(
                                onClick = { onOpenSubmission(competition.id) },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("detail_submit_entry_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = Color(0xFF0E111A)
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Registered • $primaryActionLabel",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }

                        joinState == JoinActionState.CAN_JOIN || joinState == JoinActionState.SUBMISSION_OPEN -> {
                            Button(
                                onClick = { onOpenRegistration(competition.id) },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("detail_join_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = Color(0xFF0E111A)
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.HowToReg,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Join Competition",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }

                        joinState == JoinActionState.RESULTS_ANNOUNCED -> {
                            Button(
                                onClick = onOpenWinnersGallery,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("detail_join_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = extras.medalGold,
                                    contentColor = Color(0xFF0E111A)
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "View Results",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }

                        joinState == JoinActionState.UPCOMING -> {
                            Button(
                                onClick = onToggleReminder,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("detail_remind_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isReminded) {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    } else {
                                        accent
                                    },
                                    contentColor = if (isReminded) {
                                        accent
                                    } else {
                                        Color(0xFF0E111A)
                                    }
                                )
                            ) {
                                Icon(
                                    imageVector = if (isReminded) Icons.Rounded.NotificationsActive else Icons.Outlined.NotificationsNone,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isReminded) "Reminder Set • Upcoming" else "Remind Me When Open",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }

                        else -> {
                            val disabledIcon = when (joinState) {
                                JoinActionState.SLOTS_FULL -> Icons.Rounded.EventBusy
                                JoinActionState.REGISTRATION_CLOSED -> Icons.Rounded.Block
                                JoinActionState.SUBMISSION_CLOSED -> Icons.Rounded.LockClock
                                JoinActionState.UNDER_EVALUATION -> Icons.Rounded.HourglassTop
                                else -> Icons.Rounded.Verified
                            }
                            val disabledContentColor = if (joinState == JoinActionState.SLOTS_FULL) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Button(
                                onClick = {},
                                enabled = false,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("detail_join_button"),
                                colors = ButtonDefaults.buttonColors(
                                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    disabledContentColor = disabledContentColor
                                )
                            ) {
                                Icon(
                                    imageVector = disabledIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = joinState.buttonLabel,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .testTag("detail_scroll_content"),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Full-bleed Editorial Banner Hero (Title, Category, Status, Banner)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                ) {
                    if (!competition.bannerImageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = competition.bannerImageUrl,
                            contentDescription = competition.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(id = competition.bannerImage),
                            contentDescription = competition.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x990B0D14),
                                        Color(0x330B0D14),
                                        extras.heroScrimEnd
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xB30E111A)
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("detail_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(id = R.string.action_back),
                                    tint = Color.White
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color(0xB30E111A)
                        ) {
                            IconButton(
                                onClick = onToggleBookmark,
                                modifier = Modifier.testTag("detail_bookmark_button")
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = stringResource(id = R.string.action_bookmark),
                                    tint = if (isBookmarked) accent else Color.White
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryBadge(category = competition.category, onDarkMedia = true)
                            StatusPill(
                                status = competition.effectiveStatus,
                                isSlotsFull = competition.isSlotsFull,
                                onDarkMedia = true,
                                modifier = Modifier.testTag("detail_status_pill")
                            )
                        }
                        Text(
                            text = competition.title,
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            modifier = Modifier.testTag("detail_title")
                        )
                        Text(
                            text = "Hosted by ${competition.hostName} • $primaryActionLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD5DAE8)
                        )
                    }
                }
            }

            // 2. Competition Topic + Entry Fee + Slots Overview + Deadlines
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Topic Spotlight Card
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = accent.copy(alpha = 0.12f)
                        ),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = accent.copy(alpha = 0.22f)
                            ) {
                                Box(
                                    modifier = Modifier.size(44.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "COMPETITION TOPIC",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = competition.topic,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("detail_topic")
                                )
                            }
                        }
                    }

                    // Entry Fee & Available Slots Quick Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetaMetricPill(
                            icon = Icons.Rounded.LocalOffer,
                            label = "Participation",
                            value = competition.entryLabel,
                            accent = accent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_entry_fee")
                        )
                        MetaMetricPill(
                            icon = Icons.Rounded.Groups,
                            label = "Available Slots",
                            value = "${competition.availableSlots} / ${competition.totalSlots}",
                            accent = if (competition.isSlotsFull) MaterialTheme.colorScheme.secondary else accent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_slots_metric")
                        )
                    }

                    // Detailed Slot Availability Card
                    Card(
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
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Slot Availability",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (competition.availableSlots <= 0) {
                                        "Slots Full"
                                    } else {
                                        "${competition.availableSlots} available"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (competition.availableSlots <= 0) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        accent
                                    }
                                )
                            }
                            LinearProgressIndicator(
                                progress = { filledFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = if (competition.availableSlots <= 0) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    accent
                                },
                                trackColor = accent.copy(alpha = 0.16f),
                                strokeCap = StrokeCap.Round
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Total Slots: ${competition.totalSlots}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Available Slots: ${competition.availableSlots}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Key Deadlines Card
                    Card(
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
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Key Deadlines",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Registration Deadline",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = competition.registrationDeadline,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("detail_registration_deadline")
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Submission Deadline",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = competition.submissionDeadline,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("detail_submission_deadline")
                                )
                            }
                        }
                    }
                }
            }

            // 3. Description & Tags
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "About This Competition",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = competition.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("detail_description")
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        competition.tags.forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Recognition & Certificates Card (100% Free Community Honors — No Paid Prize Pools)
            item {
                val recognitions = competition.recognitionHighlights.ifEmpty {
                    listOf(
                        "1st Place: ${competition.recognitionHighlight}",
                        "Top Finalists: Verified TalentVerse Achievement Certificate & Profile Badge"
                    )
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("detail_recognition_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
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
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = extras.medalGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "Recognition & Certificates",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = competition.recognitionHighlight,
                            style = MaterialTheme.typography.labelLarge,
                            color = accent
                        )
                        recognitions.forEachIndexed { index, highlight ->
                            val badgeColor = when (index) {
                                0 -> extras.medalGold
                                1 -> extras.medalSilver
                                2 -> extras.medalBronze
                                else -> accent
                            }
                            val tierLabel = when (index) {
                                0 -> "Gold Honor"
                                1 -> "Silver Honor"
                                2 -> "Bronze Honor"
                                else -> "Finalist"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) {}
                                    .testTag("detail_recognition_${index + 1}"),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = badgeColor.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = tierLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                                Text(
                                    text = highlight,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (index < recognitions.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }

            // 4b. Clearly Labeled AdMob-Ready Banner Ad Slot
            item {
                TalentVerseBannerAdSlot(
                    adConfig = adNetworkConfig,
                    placementId = AdPlacementId.COMPETITION_DETAIL_BANNER,
                    membershipTier = membershipTier,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            // 5. Discipline-Specific Tailored Content (Drawing / Singing / Storytelling / Voiceover)
            item {
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    disciplineSpotlightContent()
                }
            }

            // 6. Eligibility Criteria Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("detail_eligibility_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Eligibility Criteria",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        competition.eligibility.forEach { criterion ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(18.dp)
                                )
                                Text(
                                    text = criterion,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 7. Competition Rules Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("detail_rules_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Competition Rules",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        competition.rules.forEachIndexed { index, rule ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = accent.copy(alpha = 0.16f)
                                ) {
                                    Box(
                                        modifier = Modifier.size(22.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text(
                                    text = rule,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // 8. Submission Specifications Grid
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
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Submission Specifications",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        competition.specs.forEachIndexed { index, spec ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = spec.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = spec.value,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (index < competition.specs.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }

            // 9. Judging Rubric
            item {
                JudgingRubricCard(
                    criteria = competition.judgingCriteria,
                    accentColor = accent,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
    }
}

@Composable
private fun MetaMetricPill(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
