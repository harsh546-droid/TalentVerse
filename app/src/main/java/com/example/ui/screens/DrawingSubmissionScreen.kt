package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Competition
import com.example.data.model.CompetitionRegistration
import com.example.data.model.DrawingSubmissionRequest
import com.example.data.model.DrawingSubmissionResult
import com.example.data.model.DrawingSubmissionValidationErrors
import com.example.data.model.SelectedArtworkFile
import com.example.data.model.SubmissionAccessStatus
import com.example.data.model.UserSubmission
import com.example.data.firebase.SubmissionUploadState
import com.example.data.submission.DrawingSubmissionValidator
import com.example.ui.components.ArtworkThumbnail
import com.example.ui.components.CategoryBadge
import com.example.ui.components.DrawingSubmissionConfirmationContent
import com.example.ui.components.SubmissionAccessGuardView
import com.example.ui.components.SubmissionUploadProgressCard
import com.example.ui.components.categoryAccentColor
import kotlinx.coroutines.launch

private enum class DrawingSubmissionStage {
    FORM,
    PREVIEW,
    CONFIRMED
}

@Composable
fun DrawingSubmissionScreen(
    competition: Competition,
    existingRegistration: CompetitionRegistration?,
    existingSubmission: UserSubmission?,
    onBack: () -> Unit,
    onOpenRegistration: () -> Unit,
    onSubmitDrawingArtwork: suspend (DrawingSubmissionRequest) -> DrawingSubmissionResult,
    onOpenMySubmissions: () -> Unit,
    nowMillisProvider: () -> Long = { System.currentTimeMillis() },
    onPickArtworkOverride: (((SelectedArtworkFile) -> Unit) -> Unit)? = null,
    uploadState: SubmissionUploadState = SubmissionUploadState.Idle,
    onCancelUpload: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val accent = categoryAccentColor(competition.category)

    var stage by remember(competition.id) { mutableStateOf(DrawingSubmissionStage.FORM) }
    var artworkTitle by remember(competition.id) { mutableStateOf("") }
    var artworkDescription by remember(competition.id) { mutableStateOf("") }
    var selectedArtwork by remember(competition.id) { mutableStateOf<SelectedArtworkFile?>(null) }
    var validationErrors by remember(competition.id) { mutableStateOf(DrawingSubmissionValidationErrors()) }
    var submitErrorMessage by remember(competition.id) { mutableStateOf<String?>(null) }
    var isSubmitting by remember(competition.id) { mutableStateOf(false) }
    var confirmedSubmission by remember(competition.id) { mutableStateOf<UserSubmission?>(null) }

    val accessStatus = remember(competition, existingRegistration, existingSubmission) {
        DrawingSubmissionValidator.checkSubmissionAccess(
            competition = competition,
            existingRegistration = existingRegistration,
            existingSubmissions = listOfNotNull(existingSubmission),
            nowMillis = nowMillisProvider()
        )
    }

    fun handlePickedFile(file: SelectedArtworkFile) {
        val fileError = DrawingSubmissionValidator.validateArtworkFile(file)
        if (fileError != null) {
            selectedArtwork = null
            validationErrors = validationErrors.copy(artworkError = fileError)
        } else {
            selectedArtwork = file
            validationErrors = validationErrors.copy(artworkError = null, generalError = null)
        }
        submitErrorMessage = null
    }

    // Zero-permission Android Photo Picker (Google Play policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val picked = resolveSelectedArtworkFile(context, uri)
            handlePickedFile(picked)
        }
    }

    fun launchArtworkPicker() {
        if (onPickArtworkOverride != null) {
            onPickArtworkOverride(::handlePickedFile)
        } else {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    fun triggerArtworkSubmit() {
        val file = selectedArtwork ?: return
        if (isSubmitting) return
        isSubmitting = true
        submitErrorMessage = null
        coroutineScope.launch {
            when (
                val result = onSubmitDrawingArtwork(
                    DrawingSubmissionRequest(
                        competitionId = competition.id,
                        artworkTitle = artworkTitle,
                        artworkDescription = artworkDescription,
                        artworkFile = file
                    )
                )
            ) {
                is DrawingSubmissionResult.Success -> {
                    confirmedSubmission = result.submission
                    stage = DrawingSubmissionStage.CONFIRMED
                }
                is DrawingSubmissionResult.ValidationFailed -> {
                    validationErrors = result.errors
                    stage = DrawingSubmissionStage.FORM
                }
                is DrawingSubmissionResult.AccessDenied -> {
                    submitErrorMessage = when (val status = result.accessStatus) {
                        is SubmissionAccessStatus.NotRegistered -> status.reason
                        is SubmissionAccessStatus.DeadlinePassed -> status.reason
                        is SubmissionAccessStatus.NotYetOpen -> status.reason
                        is SubmissionAccessStatus.AlreadySubmitted ->
                            "You have already submitted an artwork for this competition."
                        is SubmissionAccessStatus.Allowed -> null
                    }
                }
                is DrawingSubmissionResult.StorageError -> {
                    submitErrorMessage = result.message
                }
            }
            isSubmitting = false
        }
    }

    // Back button inside Preview returns to Form so user can edit smoothly
    BackHandler(enabled = stage == DrawingSubmissionStage.PREVIEW && !isSubmitting) {
        stage = DrawingSubmissionStage.FORM
        submitErrorMessage = null
    }

    val topTitle = when {
        stage == DrawingSubmissionStage.CONFIRMED -> stringResource(id = R.string.drawing_submission_confirmed_title)
        stage == DrawingSubmissionStage.PREVIEW -> stringResource(id = R.string.drawing_submission_preview_title)
        else -> stringResource(id = R.string.drawing_submission_title)
    }

    val topEyebrow = when {
        stage == DrawingSubmissionStage.CONFIRMED -> "SUBMISSION RECEIPT"
        stage == DrawingSubmissionStage.PREVIEW -> "STEP 2 OF 2 • REVIEW"
        else -> "STEP 1 OF 2 • DRAWING STUDIO"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    IconButton(
                        onClick = {
                            if (stage == DrawingSubmissionStage.PREVIEW && !isSubmitting) {
                                stage = DrawingSubmissionStage.FORM
                                submitErrorMessage = null
                            } else if (!isSubmitting) {
                                onBack()
                            }
                        },
                        modifier = Modifier.testTag("drawing_submission_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(id = R.string.action_back)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = topEyebrow,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    Text(
                        text = topTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        bottomBar = {
            if (confirmedSubmission == null && accessStatus is SubmissionAccessStatus.Allowed) {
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
                        if (stage == DrawingSubmissionStage.FORM) {
                            Button(
                                onClick = {
                                    val errors = DrawingSubmissionValidator.validateForm(
                                        artworkTitle = artworkTitle,
                                        artworkDescription = artworkDescription,
                                        artworkFile = selectedArtwork
                                    )
                                    validationErrors = errors
                                    if (!errors.hasErrors) {
                                        submitErrorMessage = null
                                        stage = DrawingSubmissionStage.PREVIEW
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("drawing_review_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = Color(0xFF0E111A)
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Preview,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Review & Preview Submission",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        } else if (stage == DrawingSubmissionStage.PREVIEW) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        stage = DrawingSubmissionStage.FORM
                                        submitErrorMessage = null
                                    },
                                    enabled = !isSubmitting,
                                    modifier = Modifier
                                        .weight(0.42f)
                                        .height(54.dp)
                                        .testTag("preview_edit_button"),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Edit", style = MaterialTheme.typography.labelLarge)
                                }

                                Button(
                                    onClick = ::triggerArtworkSubmit,
                                    enabled = !isSubmitting,
                                    modifier = Modifier
                                        .weight(0.58f)
                                        .height(54.dp)
                                        .testTag("preview_confirm_submit_button"),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accent,
                                        contentColor = Color(0xFF0E111A)
                                    )
                                ) {
                                    if (isSubmitting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .testTag("drawing_submitting_indicator"),
                                            strokeWidth = 2.5.dp,
                                            color = Color(0xFF0E111A)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Submitting…", style = MaterialTheme.typography.titleSmall)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Submit Artwork", style = MaterialTheme.typography.titleSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        val confirmation = confirmedSubmission
        if (confirmation != null && stage == DrawingSubmissionStage.CONFIRMED) {
            DrawingSubmissionConfirmationContent(
                submission = confirmation,
                onOpenMySubmissions = onOpenMySubmissions,
                onBackToDetails = onBack,
                modifier = Modifier.padding(innerPadding)
            )
        } else if (accessStatus !is SubmissionAccessStatus.Allowed) {
            SubmissionAccessGuardView(
                competition = competition,
                accessStatus = accessStatus,
                onOpenRegistration = onOpenRegistration,
                onOpenMySubmissions = onOpenMySubmissions,
                onBack = onBack,
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            AnimatedContent(
                targetState = stage,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                label = "drawing_submission_stage"
            ) { currentStage ->
                when (currentStage) {
                    DrawingSubmissionStage.FORM -> DrawingSubmissionFormContent(
                        competition = competition,
                        registration = accessStatus.registration,
                        artworkTitle = artworkTitle,
                        artworkDescription = artworkDescription,
                        selectedArtwork = selectedArtwork,
                        validationErrors = validationErrors,
                        accent = accent,
                        onTitleChange = {
                            artworkTitle = it
                            validationErrors = validationErrors.copy(titleError = null)
                        },
                        onDescriptionChange = {
                            artworkDescription = it
                            validationErrors = validationErrors.copy(descriptionError = null)
                        },
                        onUploadOrReplaceArtwork = ::launchArtworkPicker,
                        onRemoveArtwork = {
                            selectedArtwork = null
                            validationErrors = validationErrors.copy(artworkError = null)
                        }
                    )

                    DrawingSubmissionStage.PREVIEW -> DrawingSubmissionPreviewContent(
                        competition = competition,
                        registration = accessStatus.registration,
                        artworkTitle = artworkTitle.trim(),
                        artworkDescription = artworkDescription.trim(),
                        selectedArtwork = selectedArtwork,
                        submitErrorMessage = submitErrorMessage,
                        uploadState = uploadState,
                        onCancelUpload = onCancelUpload,
                        onRetryUpload = ::triggerArtworkSubmit,
                        accent = accent
                    )

                    DrawingSubmissionStage.CONFIRMED -> Unit
                }
            }
        }
    }
}

@Composable
private fun DrawingSubmissionFormContent(
    competition: Competition,
    registration: CompetitionRegistration,
    artworkTitle: String,
    artworkDescription: String,
    selectedArtwork: SelectedArtworkFile?,
    validationErrors: DrawingSubmissionValidationErrors,
    accent: Color,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onUploadOrReplaceArtwork: () -> Unit,
    onRemoveArtwork: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("drawing_submission_form_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Auto-populated Competition Info Card
        item {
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryBadge(category = competition.category)
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF1F6E4A).copy(alpha = 0.20f)
                        ) {
                            Text(
                                text = "Reg ID: ${registration.registrationId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF4ADE80),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = competition.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("drawing_sub_comp_name")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Topic: ${competition.topic}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("drawing_sub_comp_topic")
                        )
                    }

                    Text(
                        text = "Submission Deadline: ${competition.submissionDeadline}",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                }
            }
        }

        // 2. Artwork Upload Section
        item {
            Text(
                text = "Artwork Image",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (selectedArtwork != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.40f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ArtworkThumbnail(
                            imageSource = selectedArtwork.sourceUri,
                            category = competition.category,
                            contentDescription = "Uploaded artwork preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .testTag("drawing_artwork_preview")
                        )

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accent.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Image,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedArtwork.fileName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("drawing_artwork_filename")
                                    )
                                    Text(
                                        text = DrawingSubmissionValidator.formatFileSize(selectedArtwork.fileSizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onUploadOrReplaceArtwork,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("drawing_replace_image_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Replace", color = accent)
                    }

                    OutlinedButton(
                        onClick = onRemoveArtwork,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("drawing_remove_image_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        } else {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (validationErrors.artworkError != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            accent.copy(alpha = 0.40f)
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = accent.copy(alpha = 0.16f)
                        ) {
                            Box(
                                modifier = Modifier.size(52.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudUpload,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Text(
                            text = "Upload Your Original Artwork",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Supported formats: JPG, JPEG, PNG (max 15 MB)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onUploadOrReplaceArtwork,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("drawing_upload_artwork_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = Color(0xFF0E111A)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Upload Artwork", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        if (validationErrors.artworkError != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = validationErrors.artworkError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.testTag("drawing_artwork_error")
                        )
                    }
                }
            }
        }

        // 3. Artwork Title Field (individual LazyColumn item for reliable scrolling)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Artwork Title *",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedTextField(
                    value = artworkTitle,
                    onValueChange = onTitleChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drawing_title_input"),
                    placeholder = { Text("e.g., Golden Dusk Over Quiet Water") },
                    singleLine = true,
                    isError = validationErrors.titleError != null,
                    supportingText = validationErrors.titleError?.let { errorMsg ->
                        {
                            Text(
                                text = errorMsg,
                                modifier = Modifier.testTag("drawing_title_error")
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            }
        }

        // 4. Artwork Description Field (individual LazyColumn item)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Artwork Description *",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${artworkDescription.trim().length}/${DrawingSubmissionValidator.MAX_DESCRIPTION_LENGTH}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = artworkDescription,
                    onValueChange = onDescriptionChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .testTag("drawing_description_input"),
                    placeholder = {
                        Text("Describe your artistic medium, inspiration, and how it connects to the competition topic...")
                    },
                    isError = validationErrors.descriptionError != null,
                    supportingText = validationErrors.descriptionError?.let { errorMsg ->
                        {
                            Text(
                                text = errorMsg,
                                modifier = Modifier.testTag("drawing_description_error")
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            }
        }

        // 5. Transparent Local Storage Architecture Note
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
    }
}

@Composable
private fun DrawingSubmissionPreviewContent(
    competition: Competition,
    registration: CompetitionRegistration,
    artworkTitle: String,
    artworkDescription: String,
    selectedArtwork: SelectedArtworkFile?,
    submitErrorMessage: String?,
    uploadState: SubmissionUploadState,
    onCancelUpload: () -> Unit,
    onRetryUpload: () -> Unit,
    accent: Color
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("drawing_preview_scroll_list"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (uploadState is SubmissionUploadState.Uploading ||
            uploadState is SubmissionUploadState.Cancelled ||
            uploadState is SubmissionUploadState.Failed
        ) {
            item {
                SubmissionUploadProgressCard(
                    uploadState = uploadState,
                    accent = accent,
                    onCancelUpload = onCancelUpload,
                    onRetryUpload = onRetryUpload
                )
            }
        }

        if (submitErrorMessage != null && uploadState !is SubmissionUploadState.Failed && uploadState !is SubmissionUploadState.Cancelled) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = submitErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.testTag("drawing_submit_error")
                        )
                    }
                }
            }
        }

        item {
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
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "UPLOADED ARTWORK PREVIEW",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    ArtworkThumbnail(
                        imageSource = selectedArtwork?.sourceUri,
                        category = competition.category,
                        contentDescription = "Preview of $artworkTitle",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("preview_artwork_image")
                    )
                    if (selectedArtwork != null) {
                        Text(
                            text = "${selectedArtwork.fileName} • ${DrawingSubmissionValidator.formatFileSize(selectedArtwork.fileSizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "ARTWORK DETAILS",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = artworkTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("preview_artwork_title")
                    )
                    Text(
                        text = artworkDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("preview_artwork_description")
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "COMPETITION DETAILS",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    PreviewDetailLine(
                        label = "Competition",
                        value = competition.title,
                        testTag = "preview_competition_name"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PreviewDetailLine(
                        label = "Topic",
                        value = competition.topic,
                        testTag = "preview_competition_topic"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PreviewDetailLine(
                        label = "Registration ID",
                        value = registration.registrationId,
                        testTag = "preview_registration_id"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PreviewDetailLine(
                        label = "Submission Deadline",
                        value = competition.submissionDeadline,
                        testTag = "preview_submission_deadline"
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewDetailLine(
    label: String,
    value: String,
    testTag: String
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
            modifier = Modifier.testTag(testTag)
        )
    }
}

private fun resolveSelectedArtworkFile(context: Context, uri: Uri): SelectedArtworkFile {
    var displayName: String? = null
    var fileSize = -1L

    runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) displayName = cursor.getString(nameIndex)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) fileSize = cursor.getLong(sizeIndex)
            }
        }
    }

    val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
    val resolvedName = displayName?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: when (mimeType?.lowercase()) {
            "image/png" -> "artwork.png"
            "image/jpeg", "image/jpg" -> "artwork.jpg"
            else -> "selected_artwork"
        }

    // Fallback byte-size check if OpenableColumns.SIZE wasn't returned by provider
    if (fileSize <= 0L) {
        fileSize = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        }.getOrDefault(0L)
        if (fileSize <= 0L) {
            fileSize = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    var total = 0L
                    val buf = ByteArray(8192)
                    while (true) {
                        val read = stream.read(buf)
                        if (read <= 0) break
                        total += read
                    }
                    total
                } ?: 0L
            }.getOrDefault(0L)
        }
    }

    return SelectedArtworkFile(
        sourceUri = uri.toString(),
        fileName = resolvedName,
        mimeType = mimeType,
        fileSizeBytes = fileSize
    )
}
