package com.example.ui.components

import android.net.Uri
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.SubmissionAccessStatus
import com.example.data.model.SubmissionStatus
import com.example.data.model.UserSubmission
import java.io.File

@Composable
fun SubmissionStatusPill(
    status: SubmissionStatus,
    modifier: Modifier = Modifier,
    textTestTag: String? = null
) {
    val containerColor = when (status) {
        SubmissionStatus.PENDING_REVIEW -> Color(0xFFF59E0B).copy(alpha = 0.18f)
        SubmissionStatus.SHORTLIST_REVIEW -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
        SubmissionStatus.APPROVED -> Color(0xFF1F6E4A).copy(alpha = 0.24f)
        SubmissionStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer
        SubmissionStatus.EVALUATED -> Color(0xFF1F6E4A).copy(alpha = 0.22f)
    }
    val contentColor = when (status) {
        SubmissionStatus.PENDING_REVIEW -> Color(0xFFFBBF24)
        SubmissionStatus.SHORTLIST_REVIEW -> MaterialTheme.colorScheme.tertiary
        SubmissionStatus.APPROVED -> Color(0xFF4ADE80)
        SubmissionStatus.REJECTED -> MaterialTheme.colorScheme.onErrorContainer
        SubmissionStatus.EVALUATED -> Color(0xFF4ADE80)
    }
    val icon = when (status) {
        SubmissionStatus.PENDING_REVIEW -> Icons.Rounded.HourglassTop
        SubmissionStatus.SHORTLIST_REVIEW -> Icons.Rounded.Schedule
        SubmissionStatus.APPROVED -> Icons.Rounded.CheckCircle
        SubmissionStatus.REJECTED -> Icons.Rounded.Cancel
        SubmissionStatus.EVALUATED -> Icons.Rounded.Verified
    }

    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                modifier = if (textTestTag != null) Modifier.testTag(textTestTag) else Modifier
            )
        }
    }
}

/**
 * Displays an uploaded artwork image from durable local file storage or content URI,
 * falling back to a styled discipline emblem when no visual media is attached.
 */
@Composable
fun ArtworkThumbnail(
    imageSource: String?,
    category: CompetitionCategory,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val accent = categoryAccentColor(category)
    val resolvedModel: Any? = imageSource?.takeIf { it.isNotBlank() }?.let { raw ->
        when {
            raw.startsWith("content://") || raw.startsWith("file://") || raw.startsWith("http") -> Uri.parse(raw)
            else -> File(raw)
        }
    }

    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.24f),
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        val fallbackIcon = when (category) {
            CompetitionCategory.DRAWING -> Icons.Rounded.Brush
            CompetitionCategory.SINGING -> Icons.Rounded.Mic
            CompetitionCategory.STORYTELLING -> Icons.AutoMirrored.Rounded.MenuBook
            CompetitionCategory.VOICEOVER -> Icons.Rounded.GraphicEq
        }
        Icon(
            imageVector = fallbackIcon,
            contentDescription = if (resolvedModel == null) contentDescription else null,
            tint = accent.copy(alpha = 0.85f),
            modifier = Modifier.size(32.dp)
        )
        if (resolvedModel != null) {
            AsyncImage(
                model = resolvedModel,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Rich submission card displayed in My Submissions:
 * Artwork thumbnail, Artwork title, Competition name, Submission ID, Submission date, and Status.
 */
@Composable
fun MySubmissionCard(
    submission: UserSubmission,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = categoryAccentColor(submission.category)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("my_submission_card_${submission.competitionId}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                ArtworkThumbnail(
                    imageSource = submission.displayImageModel,
                    category = submission.category,
                    contentDescription = "Artwork thumbnail for ${submission.entryTitle}",
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .testTag("my_submission_thumbnail_${submission.competitionId}")
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SubmissionStatusPill(
                            status = submission.status,
                            textTestTag = "my_submission_status_${submission.competitionId}"
                        )
                    }
                    Text(
                        text = submission.entryTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("my_submission_title_${submission.competitionId}")
                    )
                    Text(
                        text = submission.competitionTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("my_submission_comp_${submission.competitionId}")
                    )
                }
            }

            val audioSource = submission.playableAudioSource
            if (audioSource != null && submission.category != CompetitionCategory.DRAWING) {
                CompactSubmissionAudioPlayer(
                    audioSource = audioSource,
                    fileName = submission.attachmentName,
                    mimeType = submission.mimeType,
                    durationMillis = submission.durationMillis,
                    accent = accent,
                    testTagPrefix = "my_submission_audio_${submission.competitionId}"
                )
            }

            if (submission.status == SubmissionStatus.REJECTED && !submission.rejectionReason.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Rejection Reason: ${submission.rejectionReason}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.testTag("my_submission_rejection_reason_${submission.competitionId}")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ConfirmationNumber,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Column {
                            Text(
                                text = "Submission ID",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = submission.submissionId,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("my_submission_id_${submission.competitionId}")
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Column {
                            Text(
                                text = "Submitted",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = submission.submittedAtLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("my_submission_date_${submission.competitionId}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SubmissionAccessGuardView(
    competition: Competition,
    accessStatus: SubmissionAccessStatus,
    onOpenRegistration: () -> Unit,
    onOpenMySubmissions: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = categoryAccentColor(competition.category)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .testTag("drawing_access_guard_view"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        when (accessStatus) {
            is SubmissionAccessStatus.NotRegistered -> {
                item {
                    AccessStateHeroCard(
                        icon = Icons.Rounded.Lock,
                        accent = accent,
                        badgeLabel = "REGISTRATION REQUIRED",
                        title = stringResource(id = R.string.drawing_submission_registration_required_title),
                        body = accessStatus.reason,
                        competition = competition,
                        testTag = "drawing_access_not_registered"
                    )
                }
                item {
                    Button(
                        onClick = onOpenRegistration,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("drawing_submission_register_cta"),
                        shape = RoundedCornerShape(16.dp),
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
                        Text("Register for Competition", style = MaterialTheme.typography.titleMedium)
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Back to Competition Details")
                    }
                }
            }

            is SubmissionAccessStatus.DeadlinePassed -> {
                item {
                    AccessStateHeroCard(
                        icon = Icons.Rounded.EventBusy,
                        accent = MaterialTheme.colorScheme.secondary,
                        badgeLabel = "DEADLINE PASSED",
                        title = stringResource(id = R.string.drawing_submission_deadline_passed_title),
                        body = accessStatus.reason,
                        competition = competition,
                        testTag = "drawing_access_deadline_passed"
                    )
                }
                item {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("drawing_access_back_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Back to Competition Details")
                    }
                }
            }

            is SubmissionAccessStatus.NotYetOpen -> {
                item {
                    AccessStateHeroCard(
                        icon = Icons.Rounded.Schedule,
                        accent = accent,
                        badgeLabel = "UPCOMING WINDOW",
                        title = "Submissions Not Open Yet",
                        body = accessStatus.reason,
                        competition = competition,
                        testTag = "drawing_access_not_open"
                    )
                }
                item {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Back to Competition Details")
                    }
                }
            }

            is SubmissionAccessStatus.AlreadySubmitted -> {
                val existing = accessStatus.existingSubmission
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drawing_already_submitted_view"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = accent.copy(alpha = 0.16f),
                            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.45f))
                        ) {
                            Box(
                                modifier = Modifier.size(68.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        val alreadySubmittedTitle = if (competition.category == CompetitionCategory.DRAWING) {
                            "Artwork Already Submitted"
                        } else {
                            "Entry Already Submitted"
                        }
                        val alreadySubmittedSubtitle = if (competition.category == CompetitionCategory.DRAWING) {
                            "Only one artwork entry is permitted per registered artist for this competition."
                        } else {
                            "Only one audio entry is permitted per registered participant for this competition."
                        }
                        Text(
                            text = alreadySubmittedTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = alreadySubmittedSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                item {
                    SubmissionReceiptCard(
                        submission = existing,
                        accent = accent
                    )
                }
                item {
                    Button(
                        onClick = onOpenMySubmissions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("drawing_already_submitted_view_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = Color(0xFF0E111A)
                        )
                    ) {
                        Text("View My Submissions", style = MaterialTheme.typography.titleMedium)
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Back to Competition Details")
                    }
                }
            }

            is SubmissionAccessStatus.Allowed -> Unit
        }
    }
}

@Composable
private fun AccessStateHeroCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    badgeLabel: String,
    title: String,
    body: String,
    competition: Competition,
    testTag: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.16f)
            ) {
                Box(
                    modifier = Modifier.size(64.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Text(
                text = badgeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = competition.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Topic: ${competition.topic}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Submission Deadline: ${competition.submissionDeadline}",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
            }
        }
    }
}

@Composable
fun DrawingSubmissionConfirmationContent(
    submission: UserSubmission,
    onOpenMySubmissions: () -> Unit,
    onBackToDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = categoryAccentColor(submission.category)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .testTag("drawing_confirmation_view"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF1F6E4A).copy(alpha = 0.22f),
                    border = BorderStroke(1.5.dp, Color(0xFF4ADE80).copy(alpha = 0.6f))
                ) {
                    Box(
                        modifier = Modifier.size(74.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(42.dp)
                        )
                    }
                }
                Text(
                    text = stringResource(id = R.string.drawing_submission_confirmed_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("drawing_confirmation_title")
                )
                Text(
                    text = stringResource(id = R.string.drawing_submission_confirmed_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        item {
            SubmissionReceiptCard(
                submission = submission,
                accent = accent
            )
        }

        item {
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
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(id = R.string.drawing_submission_local_storage_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Button(
                onClick = onOpenMySubmissions,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("drawing_confirmation_my_submissions_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color(0xFF0E111A)
                )
            ) {
                Text("View My Submissions", style = MaterialTheme.typography.titleMedium)
            }
        }

        item {
            OutlinedButton(
                onClick = onBackToDetails,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("drawing_confirmation_back_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Back to Competition Details")
            }
        }
    }
}

@Composable
private fun SubmissionReceiptCard(
    submission: UserSubmission,
    accent: Color
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val receiptAudioSource = submission.playableAudioSource
            if (receiptAudioSource != null && submission.category != CompetitionCategory.DRAWING) {
                CompactSubmissionAudioPlayer(
                    audioSource = receiptAudioSource,
                    fileName = submission.attachmentName,
                    mimeType = submission.mimeType,
                    durationMillis = submission.durationMillis,
                    accent = accent,
                    testTagPrefix = "receipt_audio_${submission.competitionId}"
                )
            } else {
                ArtworkThumbnail(
                    imageSource = submission.displayImageModel,
                    category = submission.category,
                    contentDescription = "Submitted artwork ${submission.entryTitle}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .testTag("drawing_confirmation_thumbnail")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryBadge(category = submission.category)
                SubmissionStatusPill(
                    status = submission.status,
                    textTestTag = "drawing_confirmation_status"
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = accent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Submission ID",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = submission.submissionId,
                        style = MaterialTheme.typography.titleSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("drawing_confirmation_id")
                    )
                }
            }

            ConfirmationMetaRow(
                label = if (submission.category == CompetitionCategory.DRAWING) "Artwork Title" else "Entry Title",
                value = submission.entryTitle,
                valueTestTag = "drawing_confirmation_artwork_title"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ConfirmationMetaRow(
                label = "Competition",
                value = submission.competitionTitle,
                valueTestTag = "drawing_confirmation_comp_name"
            )
            if (submission.competitionTopic.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ConfirmationMetaRow(
                    label = "Topic",
                    value = submission.competitionTopic,
                    valueTestTag = "drawing_confirmation_topic"
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ConfirmationMetaRow(
                label = "Submitted On",
                value = submission.submittedAtLabel,
                valueTestTag = "drawing_confirmation_date"
            )
        }
    }
}

@Composable
private fun ConfirmationMetaRow(
    label: String,
    value: String,
    valueTestTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier
                .weight(1f)
                .testTag(valueTestTag)
        )
    }
}
