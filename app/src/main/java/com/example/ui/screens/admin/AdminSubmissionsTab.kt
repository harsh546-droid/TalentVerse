package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.SubmissionStatus
import com.example.data.model.UserSubmission
import com.example.ui.components.ArtworkThumbnail
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CompactSubmissionAudioPlayer
import com.example.ui.components.SubmissionStatusPill
import com.example.ui.components.categoryAccentColor

private enum class SubmissionStatusFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected")
}

@Composable
internal fun AdminSubmissionsTab(
    submissions: List<UserSubmission>,
    competitions: List<Competition>,
    onReviewSubmission: (String, SubmissionStatus, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var statusFilter by remember { mutableStateOf(SubmissionStatusFilter.ALL) }
    var categoryFilter by remember { mutableStateOf<CompetitionCategory?>(null) }
    var competitionFilterId by remember { mutableStateOf<String?>(null) }

    var previewArtworkSubmission by remember { mutableStateOf<UserSubmission?>(null) }
    var rejectingSubmission by remember { mutableStateOf<UserSubmission?>(null) }
    var rejectionReasonInput by remember { mutableStateOf("") }
    var rejectionReasonError by remember { mutableStateOf<String?>(null) }

    val competitionsWithEntries = remember(submissions, competitions) {
        val idsWithSubmissions = submissions.map { it.competitionId }.toSet()
        competitions.filter { it.id in idsWithSubmissions }
    }

    val filtered = remember(submissions, statusFilter, categoryFilter, competitionFilterId) {
        submissions.filter { sub ->
            val matchesStatus = when (statusFilter) {
                SubmissionStatusFilter.ALL -> true
                SubmissionStatusFilter.PENDING -> sub.status.isPending
                SubmissionStatusFilter.APPROVED -> sub.status == SubmissionStatus.APPROVED ||
                    sub.status == SubmissionStatus.EVALUATED
                SubmissionStatusFilter.REJECTED -> sub.status == SubmissionStatus.REJECTED
            }
            val matchesCategory = categoryFilter == null || sub.category == categoryFilter
            val matchesCompetition = competitionFilterId == null || sub.competitionId == competitionFilterId
            matchesStatus && matchesCategory && matchesCompetition
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_submissions_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Status filter row
        item(key = "sub_status_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Filter by Review Status",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SubmissionStatusFilter.entries) { filter ->
                        FilterChip(
                            selected = statusFilter == filter,
                            onClick = { statusFilter = filter },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("admin_sub_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Category filter row
        item(key = "sub_category_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Filter by Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = categoryFilter == null,
                            onClick = { categoryFilter = null },
                            label = { Text("All Categories") },
                            modifier = Modifier.testTag("admin_sub_cat_all")
                        )
                    }
                    items(CompetitionCategory.entries) { cat ->
                        FilterChip(
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = if (categoryFilter == cat) null else cat },
                            label = { Text(cat.shortTitle) },
                            modifier = Modifier.testTag("admin_sub_cat_${cat.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Competition filter row
        if (competitionsWithEntries.isNotEmpty()) {
            item(key = "sub_competition_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Filter by Competition",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = competitionFilterId == null,
                                onClick = { competitionFilterId = null },
                                label = { Text("All Events") },
                                modifier = Modifier.testTag("admin_sub_comp_all")
                            )
                        }
                        items(competitionsWithEntries, key = { it.id }) { comp ->
                            FilterChip(
                                selected = competitionFilterId == comp.id,
                                onClick = {
                                    competitionFilterId = if (competitionFilterId == comp.id) null else comp.id
                                },
                                label = {
                                    Text(
                                        text = comp.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("admin_sub_comp_${comp.id}")
                            )
                        }
                    }
                }
            }
        }

        // Result count summary
        item(key = "sub_count_summary") {
            Text(
                text = "Showing ${filtered.size} of ${submissions.size} participant submissions",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (filtered.isEmpty()) {
            item(key = "sub_empty") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No submissions match these filters",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Try switching status, category, or competition filters.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { sub ->
                AdminSubmissionReviewCard(
                    submission = sub,
                    onPreviewArtwork = { previewArtworkSubmission = sub },
                    onApprove = {
                        onReviewSubmission(sub.id, SubmissionStatus.APPROVED, null)
                    },
                    onOpenRejectDialog = {
                        rejectingSubmission = sub
                        rejectionReasonInput = sub.rejectionReason.orEmpty()
                        rejectionReasonError = null
                    },
                    onResetPending = {
                        onReviewSubmission(sub.id, SubmissionStatus.PENDING_REVIEW, null)
                    }
                )
            }
        }

        item(key = "sub_bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    // Full Artwork Preview Dialog
    val previewSub = previewArtworkSubmission
    if (previewSub != null) {
        AlertDialog(
            onDismissRequest = { previewArtworkSubmission = null },
            title = {
                Text(
                    text = previewSub.entryTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ArtworkThumbnail(
                        imageSource = previewSub.displayImageModel,
                        category = previewSub.category,
                        contentDescription = "Full artwork preview of ${previewSub.entryTitle}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("admin_artwork_dialog_image")
                    )
                    Text(
                        text = previewSub.competitionTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (previewSub.creatorNotes.isNotBlank()) {
                        Text(
                            text = previewSub.creatorNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { previewArtworkSubmission = null },
                    modifier = Modifier.testTag("admin_artwork_dialog_close")
                ) {
                    Text("Close")
                }
            }
        )
    }

    // Reject with Reason Dialog
    val targetReject = rejectingSubmission
    if (targetReject != null) {
        AlertDialog(
            onDismissRequest = {
                rejectingSubmission = null
                rejectionReasonError = null
            },
            title = { Text("Reject Submission") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Provide a clear rejection reason for \"${targetReject.entryTitle}\". This feedback will be shown to the participant.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = rejectionReasonInput,
                        onValueChange = {
                            rejectionReasonInput = it
                            if (rejectionReasonError != null) rejectionReasonError = null
                        },
                        label = { Text("Rejection Reason *") },
                        placeholder = { Text("e.g., Image resolution too low or off-topic") },
                        minLines = 2,
                        maxLines = 4,
                        isError = rejectionReasonError != null,
                        supportingText = rejectionReasonError?.let { err ->
                            {
                                Text(
                                    text = err,
                                    modifier = Modifier.testTag("admin_reject_reason_error")
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_reject_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = rejectionReasonInput.trim()
                        if (trimmed.isEmpty()) {
                            rejectionReasonError = "Please enter a rejection reason."
                        } else {
                            onReviewSubmission(targetReject.id, SubmissionStatus.REJECTED, trimmed)
                            rejectingSubmission = null
                            rejectionReasonInput = ""
                            rejectionReasonError = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("admin_confirm_reject_button")
                ) {
                    Text("Confirm Reject")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        rejectingSubmission = null
                        rejectionReasonError = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AdminSubmissionReviewCard(
    submission: UserSubmission,
    onPreviewArtwork: () -> Unit,
    onApprove: () -> Unit,
    onOpenRejectDialog: () -> Unit,
    onResetPending: () -> Unit
) {
    val accent = categoryAccentColor(submission.category)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_sub_card_${submission.id}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top badges row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryBadge(category = submission.category)
                SubmissionStatusPill(
                    status = submission.status,
                    textTestTag = "admin_sub_status_${submission.id}"
                )
            }

            // Title & competition metadata
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = submission.entryTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = submission.competitionTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = accent,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${submission.submissionId} • Submitted ${submission.submittedAtLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (submission.creatorNotes.isNotBlank()) {
                    Text(
                        text = submission.creatorNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Media Preview: Drawing artwork OR Audio playback
            if (submission.category == CompetitionCategory.DRAWING) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onPreviewArtwork)
                        .testTag("admin_sub_artwork_preview_${submission.id}")
                ) {
                    ArtworkThumbnail(
                        imageSource = submission.displayImageModel,
                        category = submission.category,
                        contentDescription = "Preview drawing submission ${submission.entryTitle}",
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xCC0D101B),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ZoomIn,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Preview Artwork",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            } else {
                val audioSource = submission.playableAudioSource
                if (audioSource != null) {
                    CompactSubmissionAudioPlayer(
                        audioSource = audioSource,
                        fileName = submission.attachmentName,
                        mimeType = submission.mimeType,
                        durationMillis = submission.durationMillis,
                        accent = accent,
                        testTagPrefix = "admin_sub_audio_${submission.id}"
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Audiotrack,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = submission.attachmentName?.takeIf { it.isNotBlank() } ?: "Audio Submission",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Audio archive entry (sample record without local audio bytes)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Current Rejection Reason Callout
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
                            modifier = Modifier.testTag("admin_sub_rejection_reason_${submission.id}")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Review Controls: Approve, Reject, Pending
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onApprove,
                    enabled = submission.status != SubmissionStatus.APPROVED,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_sub_approve_${submission.id}"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1F6E4A),
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Approve", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = onOpenRejectDialog,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_sub_reject_${submission.id}"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cancel,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reject", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = onResetPending,
                    enabled = submission.status != SubmissionStatus.PENDING_REVIEW,
                    modifier = Modifier
                        .weight(0.95f)
                        .height(48.dp)
                        .testTag("admin_sub_pending_${submission.id}"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HourglassTop,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pending", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
