package com.example.ui.screens

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AudioSubmissionRequest
import com.example.data.model.AudioSubmissionResult
import com.example.data.model.AudioSubmissionValidationErrors
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionRegistration
import com.example.data.model.SelectedAudioFile
import com.example.data.model.SubmissionAccessStatus
import com.example.data.model.UserSubmission
import com.example.data.firebase.SubmissionUploadState
import com.example.data.submission.AudioSubmissionValidator
import com.example.ui.components.AudioPreviewPlayerCard
import com.example.ui.components.CategoryBadge
import com.example.ui.components.SubmissionAccessGuardView
import com.example.ui.components.SubmissionStatusPill
import com.example.ui.components.SubmissionUploadProgressCard
import com.example.ui.components.categoryAccentColor
import kotlinx.coroutines.launch

private enum class AudioSubmissionStage {
    FORM,
    PREVIEW,
    CONFIRMED
}

private data class AudioCategoryCopy(
    val studioEyebrow: String,
    val screenTitle: String,
    val sectionLabel: String,
    val uploadHeading: String,
    val uploadButtonLabel: String,
    val titleLabel: String,
    val titlePlaceholder: String,
    val descriptionLabel: String,
    val descriptionPlaceholder: String,
    val confirmedTitle: String,
    val confirmedBody: String
)

private fun copyForCategory(category: CompetitionCategory): AudioCategoryCopy = when (category) {
    CompetitionCategory.SINGING -> AudioCategoryCopy(
        studioEyebrow = "STEP 1 OF 2 • VOCAL STUDIO",
        screenTitle = "Submit Vocal Track",
        sectionLabel = "Vocal Audio Recording",
        uploadHeading = "Upload Your Vocal Recording",
        uploadButtonLabel = "Upload Vocal Audio",
        titleLabel = "Song / Performance Title *",
        titlePlaceholder = "e.g., Amber Echoes (Acoustic Take)",
        descriptionLabel = "Performance Description *",
        descriptionPlaceholder = "Share your song choice, vocal arrangement, and creative inspiration...",
        confirmedTitle = "Vocal Track Submitted!",
        confirmedBody = "Your MP3/WAV vocal recording has been saved locally with status Pending Review."
    )
    CompetitionCategory.STORYTELLING -> AudioCategoryCopy(
        studioEyebrow = "STEP 1 OF 2 • STORY STUDIO",
        screenTitle = "Submit Story Audio",
        sectionLabel = "Narrated Story Audio",
        uploadHeading = "Upload Your Story Audio",
        uploadButtonLabel = "Upload Story Audio",
        titleLabel = "Story Title *",
        titlePlaceholder = "e.g., Lanterns Above the Salt Marsh",
        descriptionLabel = "Story Description *",
        descriptionPlaceholder = "Introduce your story's theme, setting, and how it weaves in the competition topic...",
        confirmedTitle = "Story Audio Submitted!",
        confirmedBody = "Your MP3/WAV narrated story has been saved locally with status Pending Review."
    )
    CompetitionCategory.VOICEOVER -> AudioCategoryCopy(
        studioEyebrow = "STEP 1 OF 2 • VOICEOVER BOOTH",
        screenTitle = "Submit Voiceover Audio",
        sectionLabel = "Voiceover Audio Reel",
        uploadHeading = "Upload Your Voiceover Audio",
        uploadButtonLabel = "Upload Voiceover Audio",
        titleLabel = "Voiceover Entry Title *",
        titlePlaceholder = "e.g., The Clockwork Harbor Monologue",
        descriptionLabel = "Voiceover Notes & Description *",
        descriptionPlaceholder = "Describe your character voice choices, pacing, and recording approach...",
        confirmedTitle = "Voiceover Submitted!",
        confirmedBody = "Your MP3/WAV voiceover recording has been saved locally with status Pending Review."
    )
    CompetitionCategory.DRAWING -> AudioCategoryCopy(
        studioEyebrow = "STEP 1 OF 2 • AUDIO STUDIO",
        screenTitle = "Submit Audio Entry",
        sectionLabel = "Audio File",
        uploadHeading = "Upload Audio File",
        uploadButtonLabel = "Upload Audio File",
        titleLabel = "Submission Title *",
        titlePlaceholder = "Enter your submission title",
        descriptionLabel = "Description *",
        descriptionPlaceholder = "Describe your recording...",
        confirmedTitle = "Entry Submitted!",
        confirmedBody = "Your audio submission has been saved locally with status Pending Review."
    )
}

@Composable
fun AudioSubmissionScreen(
    competition: Competition,
    existingRegistration: CompetitionRegistration?,
    existingSubmission: UserSubmission?,
    onBack: () -> Unit,
    onOpenRegistration: () -> Unit,
    onSubmitAudioEntry: suspend (AudioSubmissionRequest) -> AudioSubmissionResult,
    onOpenMySubmissions: () -> Unit,
    nowMillisProvider: () -> Long = { System.currentTimeMillis() },
    onPickAudioOverride: (((SelectedAudioFile) -> Unit) -> Unit)? = null,
    uploadState: SubmissionUploadState = SubmissionUploadState.Idle,
    onCancelUpload: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val accent = categoryAccentColor(competition.category)
    val copy = remember(competition.category) { copyForCategory(competition.category) }

    var stage by remember(competition.id) { mutableStateOf(AudioSubmissionStage.FORM) }
    var entryTitle by remember(competition.id) { mutableStateOf("") }
    var entryDescription by remember(competition.id) { mutableStateOf("") }
    var selectedAudio by remember(competition.id) { mutableStateOf<SelectedAudioFile?>(null) }
    var validationErrors by remember(competition.id) { mutableStateOf(AudioSubmissionValidationErrors()) }
    var submitErrorMessage by remember(competition.id) { mutableStateOf<String?>(null) }
    var isSubmitting by remember(competition.id) { mutableStateOf(false) }
    var confirmedSubmission by remember(competition.id) { mutableStateOf<UserSubmission?>(null) }

    val accessStatus = remember(competition, existingRegistration, existingSubmission) {
        AudioSubmissionValidator.checkSubmissionAccess(
            competition = competition,
            existingRegistration = existingRegistration,
            existingSubmissions = listOfNotNull(existingSubmission),
            nowMillis = nowMillisProvider()
        )
    }

    fun handlePickedAudio(file: SelectedAudioFile) {
        val fileError = AudioSubmissionValidator.validateAudioFile(file)
        if (fileError != null) {
            selectedAudio = null
            validationErrors = validationErrors.copy(audioError = fileError)
        } else {
            selectedAudio = file
            validationErrors = validationErrors.copy(audioError = null, generalError = null)
        }
        submitErrorMessage = null
    }

    // Zero-permission SAF document picker restricted exclusively to MP3 and WAV MIME types
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val picked = resolveSelectedAudioFile(context, uri)
            handlePickedAudio(picked)
        }
    }

    fun launchAudioPicker() {
        if (onPickAudioOverride != null) {
            onPickAudioOverride(::handlePickedAudio)
        } else {
            audioPickerLauncher.launch(AudioSubmissionValidator.PICKER_MIME_TYPES)
        }
    }

    fun triggerAudioSubmit() {
        val file = selectedAudio ?: return
        if (isSubmitting) return
        isSubmitting = true
        submitErrorMessage = null
        coroutineScope.launch {
            when (
                val result = onSubmitAudioEntry(
                    AudioSubmissionRequest(
                        competitionId = competition.id,
                        title = entryTitle,
                        description = entryDescription,
                        audioFile = file
                    )
                )
            ) {
                is AudioSubmissionResult.Success -> {
                    confirmedSubmission = result.submission
                    stage = AudioSubmissionStage.CONFIRMED
                }
                is AudioSubmissionResult.ValidationFailed -> {
                    validationErrors = result.errors
                    stage = AudioSubmissionStage.FORM
                }
                is AudioSubmissionResult.AccessDenied -> {
                    submitErrorMessage = when (val status = result.accessStatus) {
                        is SubmissionAccessStatus.NotRegistered -> status.reason
                        is SubmissionAccessStatus.DeadlinePassed -> status.reason
                        is SubmissionAccessStatus.NotYetOpen -> status.reason
                        is SubmissionAccessStatus.AlreadySubmitted ->
                            "You have already submitted an entry for this competition."
                        is SubmissionAccessStatus.Allowed -> null
                    }
                }
                is AudioSubmissionResult.StorageError -> {
                    submitErrorMessage = result.message
                }
            }
            isSubmitting = false
        }
    }

    // Back button inside Preview returns to Form so the creator can edit before final submit
    BackHandler(enabled = stage == AudioSubmissionStage.PREVIEW && !isSubmitting) {
        stage = AudioSubmissionStage.FORM
        submitErrorMessage = null
    }

    val topTitle = when (stage) {
        AudioSubmissionStage.CONFIRMED -> copy.confirmedTitle
        AudioSubmissionStage.PREVIEW -> stringResource(id = R.string.audio_submission_preview_title)
        AudioSubmissionStage.FORM -> copy.screenTitle
    }

    val topEyebrow = when (stage) {
        AudioSubmissionStage.CONFIRMED -> "SUBMISSION RECEIPT"
        AudioSubmissionStage.PREVIEW -> "STEP 2 OF 2 • AUDIO REVIEW"
        AudioSubmissionStage.FORM -> copy.studioEyebrow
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
                            if (stage == AudioSubmissionStage.PREVIEW && !isSubmitting) {
                                stage = AudioSubmissionStage.FORM
                                submitErrorMessage = null
                            } else if (!isSubmitting) {
                                onBack()
                            }
                        },
                        modifier = Modifier.testTag("audio_submission_back_button")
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
                        if (stage == AudioSubmissionStage.FORM) {
                            Button(
                                onClick = {
                                    val errors = AudioSubmissionValidator.validateForm(
                                        title = entryTitle,
                                        description = entryDescription,
                                        audioFile = selectedAudio
                                    )
                                    validationErrors = errors
                                    if (!errors.hasErrors) {
                                        submitErrorMessage = null
                                        stage = AudioSubmissionStage.PREVIEW
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("audio_review_button"),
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
                        } else if (stage == AudioSubmissionStage.PREVIEW) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        stage = AudioSubmissionStage.FORM
                                        submitErrorMessage = null
                                    },
                                    enabled = !isSubmitting,
                                    modifier = Modifier
                                        .weight(0.42f)
                                        .height(54.dp)
                                        .testTag("audio_preview_edit_button"),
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
                                    onClick = ::triggerAudioSubmit,
                                    enabled = !isSubmitting,
                                    modifier = Modifier
                                        .weight(0.58f)
                                        .height(54.dp)
                                        .testTag("audio_preview_confirm_submit_button"),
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
                                                .testTag("audio_submitting_indicator"),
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
                                        Text("Submit Entry", style = MaterialTheme.typography.titleSmall)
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
        if (confirmation != null && stage == AudioSubmissionStage.CONFIRMED) {
            AudioSubmissionConfirmationContent(
                submission = confirmation,
                copy = copy,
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
                label = "audio_submission_stage"
            ) { currentStage ->
                when (currentStage) {
                    AudioSubmissionStage.FORM -> AudioSubmissionFormContent(
                        competition = competition,
                        registration = accessStatus.registration,
                        copy = copy,
                        entryTitle = entryTitle,
                        entryDescription = entryDescription,
                        selectedAudio = selectedAudio,
                        validationErrors = validationErrors,
                        accent = accent,
                        onTitleChange = {
                            entryTitle = it
                            validationErrors = validationErrors.copy(titleError = null)
                        },
                        onDescriptionChange = {
                            entryDescription = it
                            validationErrors = validationErrors.copy(descriptionError = null)
                        },
                        onUploadOrReplaceAudio = ::launchAudioPicker,
                        onRemoveAudio = {
                            selectedAudio = null
                            validationErrors = validationErrors.copy(audioError = null)
                        }
                    )

                    AudioSubmissionStage.PREVIEW -> AudioSubmissionPreviewContent(
                        competition = competition,
                        registration = accessStatus.registration,
                        entryTitle = entryTitle.trim(),
                        entryDescription = entryDescription.trim(),
                        selectedAudio = selectedAudio,
                        submitErrorMessage = submitErrorMessage,
                        uploadState = uploadState,
                        onCancelUpload = onCancelUpload,
                        onRetryUpload = ::triggerAudioSubmit,
                        accent = accent
                    )

                    AudioSubmissionStage.CONFIRMED -> Unit
                }
            }
        }
    }
}

@Composable
private fun AudioSubmissionFormContent(
    competition: Competition,
    registration: CompetitionRegistration,
    copy: AudioCategoryCopy,
    entryTitle: String,
    entryDescription: String,
    selectedAudio: SelectedAudioFile?,
    validationErrors: AudioSubmissionValidationErrors,
    accent: Color,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onUploadOrReplaceAudio: () -> Unit,
    onRemoveAudio: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("audio_submission_form_list"),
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
                        modifier = Modifier.testTag("audio_sub_comp_name")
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
                            modifier = Modifier.testTag("audio_sub_comp_topic")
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

        // 2. Audio Upload Section Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = copy.sectionLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "MP3 / WAV ONLY",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // 3. Selected Audio Preview Player OR Upload Card
        if (selectedAudio != null) {
            item {
                AudioPreviewPlayerCard(
                    audioSource = selectedAudio.sourceUri,
                    fileName = selectedAudio.fileName,
                    mimeType = selectedAudio.mimeType,
                    fileSizeBytes = selectedAudio.fileSizeBytes,
                    knownDurationMillis = selectedAudio.durationMillis,
                    accent = accent,
                    testTagPrefix = "audio_form_player"
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onUploadOrReplaceAudio,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("audio_replace_file_button"),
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
                        onClick = onRemoveAudio,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("audio_remove_file_button"),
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
                        color = if (validationErrors.audioError != null) {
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
                        val categoryIcon = when (competition.category) {
                            CompetitionCategory.SINGING -> Icons.Rounded.Mic
                            CompetitionCategory.STORYTELLING -> Icons.Rounded.Headphones
                            CompetitionCategory.VOICEOVER -> Icons.Rounded.GraphicEq
                            CompetitionCategory.DRAWING -> Icons.Rounded.AudioFile
                        }
                        Surface(
                            shape = CircleShape,
                            color = accent.copy(alpha = 0.16f)
                        ) {
                            Box(
                                modifier = Modifier.size(52.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = categoryIcon,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Text(
                            text = copy.uploadHeading,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(id = R.string.audio_submission_supported_formats),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onUploadOrReplaceAudio,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("audio_upload_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = Color(0xFF0E111A)
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AudioFile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(copy.uploadButtonLabel, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        if (validationErrors.audioError != null) {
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
                            text = validationErrors.audioError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.testTag("audio_file_error")
                        )
                    }
                }
            }
        }

        // 4. Title Field (individual LazyColumn item for reliable scrolling)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = copy.titleLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedTextField(
                    value = entryTitle,
                    onValueChange = onTitleChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_title_input"),
                    placeholder = { Text(copy.titlePlaceholder) },
                    singleLine = true,
                    isError = validationErrors.titleError != null,
                    supportingText = validationErrors.titleError?.let { errorMsg ->
                        {
                            Text(
                                text = errorMsg,
                                modifier = Modifier.testTag("audio_title_error")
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

        // 5. Description Field (individual LazyColumn item)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = copy.descriptionLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${entryDescription.trim().length}/${AudioSubmissionValidator.MAX_DESCRIPTION_LENGTH}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = entryDescription,
                    onValueChange = onDescriptionChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                        .testTag("audio_description_input"),
                    placeholder = { Text(copy.descriptionPlaceholder) },
                    isError = validationErrors.descriptionError != null,
                    supportingText = validationErrors.descriptionError?.let { errorMsg ->
                        {
                            Text(
                                text = errorMsg,
                                modifier = Modifier.testTag("audio_description_error")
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

        // 6. Local Storage Architecture Note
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
private fun AudioSubmissionPreviewContent(
    competition: Competition,
    registration: CompetitionRegistration,
    entryTitle: String,
    entryDescription: String,
    selectedAudio: SelectedAudioFile?,
    submitErrorMessage: String?,
    uploadState: SubmissionUploadState,
    onCancelUpload: () -> Unit,
    onRetryUpload: () -> Unit,
    accent: Color
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("audio_preview_scroll_list"),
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
                            modifier = Modifier.testTag("audio_submit_error")
                        )
                    }
                }
            }
        }

        if (selectedAudio != null) {
            item {
                AudioPreviewPlayerCard(
                    audioSource = selectedAudio.sourceUri,
                    fileName = selectedAudio.fileName,
                    mimeType = selectedAudio.mimeType,
                    fileSizeBytes = selectedAudio.fileSizeBytes,
                    knownDurationMillis = selectedAudio.durationMillis,
                    accent = accent,
                    testTagPrefix = "audio_preview_player"
                )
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
                        text = "SUBMISSION DETAILS",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = entryTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("audio_preview_title")
                    )
                    Text(
                        text = entryDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("audio_preview_description")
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
                        text = "COMPETITION SUMMARY",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    AudioPreviewMetaRow("Competition", competition.title)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AudioPreviewMetaRow("Category", competition.category.title)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AudioPreviewMetaRow("Topic", competition.topic)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AudioPreviewMetaRow("Registration ID", registration.registrationId)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AudioPreviewMetaRow("Submission Deadline", competition.submissionDeadline)
                }
            }
        }
    }
}

@Composable
private fun AudioSubmissionConfirmationContent(
    submission: UserSubmission,
    copy: AudioCategoryCopy,
    onOpenMySubmissions: () -> Unit,
    onBackToDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = categoryAccentColor(submission.category)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .testTag("audio_confirmation_view"),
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
                    text = copy.confirmedTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("audio_confirmation_title")
                )
                Text(
                    text = copy.confirmedBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        val audioSource = submission.playableAudioSource
        if (audioSource != null) {
            item {
                AudioPreviewPlayerCard(
                    audioSource = audioSource,
                    fileName = submission.attachmentName ?: "audio_submission.mp3",
                    mimeType = submission.mimeType,
                    fileSizeBytes = submission.fileSizeBytes,
                    knownDurationMillis = submission.durationMillis,
                    accent = accent,
                    testTagPrefix = "audio_confirm_player"
                )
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
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryBadge(category = submission.category)
                        SubmissionStatusPill(
                            status = submission.status,
                            textTestTag = "audio_confirmation_status"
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
                                modifier = Modifier.testTag("audio_confirmation_id")
                            )
                        }
                    }

                    AudioConfirmationMetaRow(
                        label = "Entry Title",
                        value = submission.entryTitle,
                        valueTestTag = "audio_confirmation_entry_title"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AudioConfirmationMetaRow(
                        label = "Competition",
                        value = submission.competitionTitle,
                        valueTestTag = "audio_confirmation_comp_name"
                    )
                    if (submission.competitionTopic.isNotBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AudioConfirmationMetaRow(
                            label = "Topic",
                            value = submission.competitionTopic,
                            valueTestTag = "audio_confirmation_topic"
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AudioConfirmationMetaRow(
                        label = "Submitted On",
                        value = submission.submittedAtLabel,
                        valueTestTag = "audio_confirmation_date"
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
                    .testTag("audio_confirmation_my_submissions_button"),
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
                    .testTag("audio_confirmation_back_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Back to Competition Details")
            }
        }
    }
}

@Composable
private fun AudioPreviewMetaRow(label: String, value: String) {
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
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun AudioConfirmationMetaRow(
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

internal fun resolveSelectedAudioFile(context: Context, uri: Uri): SelectedAudioFile {
    val contentResolver = context.contentResolver
    val mimeType = contentResolver.getType(uri)
    var displayName: String? = null
    var fileSize = -1L

    runCatching {
        contentResolver.query(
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

    if (fileSize <= 0L) {
        fileSize = runCatching {
            contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)
    }

    if (fileSize <= 0L) {
        fileSize = runCatching {
            contentResolver.openInputStream(uri)?.use { stream ->
                var total = 0L
                val buffer = ByteArray(8192)
                var read = stream.read(buffer)
                while (read != -1) {
                    total += read
                    read = stream.read(buffer)
                }
                total
            } ?: 0L
        }.getOrDefault(0L)
    }

    val durationMillis = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrNull()

    val resolvedName = displayName?.takeIf { it.isNotBlank() } ?: run {
        val ext = when {
            mimeType?.contains("wav", ignoreCase = true) == true -> "wav"
            mimeType?.contains("mpeg", ignoreCase = true) == true || mimeType?.contains("mp3", ignoreCase = true) == true -> "mp3"
            else -> uri.lastPathSegment?.substringAfterLast('.', "") ?: "mp3"
        }
        "audio_recording.$ext"
    }

    return SelectedAudioFile(
        sourceUri = uri.toString(),
        fileName = resolvedName,
        mimeType = mimeType,
        fileSizeBytes = fileSize.coerceAtLeast(0L),
        durationMillis = durationMillis
    )
}
