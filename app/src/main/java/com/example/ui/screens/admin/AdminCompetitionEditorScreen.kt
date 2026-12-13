package com.example.ui.screens.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.admin.AdminCompetitionValidator
import com.example.data.model.AdminCompetitionDraft
import com.example.data.model.AdminCompetitionSaveResult
import com.example.data.model.AdminCompetitionValidationErrors
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionStatus
import com.example.ui.components.categoryAccentColor
import kotlinx.coroutines.launch
import java.io.File

private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminCompetitionEditorScreen(
    existingCompetition: Competition?,
    onBack: () -> Unit,
    onSaveCompetition: suspend (AdminCompetitionDraft) -> AdminCompetitionSaveResult,
    onSavedSuccess: (Competition) -> Unit,
    modifier: Modifier = Modifier
) {
    val isEditMode = existingCompetition != null
    val occupiedSlots = existingCompetition?.registeredCount ?: 0

    var draft by remember(existingCompetition?.id) {
        mutableStateOf(
            if (existingCompetition != null) {
                AdminCompetitionValidator.toDraft(existingCompetition)
            } else {
                val now = System.currentTimeMillis()
                val defaultRegEpoch = now + 10L * DAY_MILLIS
                val defaultSubEpoch = now + 14L * DAY_MILLIS
                AdminCompetitionDraft(
                    registrationDeadline = AdminCompetitionValidator.formatDeadlineLabel(defaultRegEpoch),
                    submissionDeadline = AdminCompetitionValidator.formatDeadlineLabel(defaultSubEpoch),
                    registrationDeadlineEpochMillis = defaultRegEpoch,
                    submissionDeadlineEpochMillis = defaultSubEpoch,
                    rules = listOf("All submissions must be 100% original work created by the registered participant.")
                )
            }
        )
    }

    var validationErrors by remember { mutableStateOf(AdminCompetitionValidationErrors()) }
    var isSaving by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val bannerPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            draft = draft.copy(bannerImageUrl = uri.toString())
        }
    }

    fun submitDraft(publish: Boolean) {
        if (isSaving) return
        isSaving = true
        val payload = draft.copy(isPublished = publish)
        coroutineScope.launch {
            when (val result = onSaveCompetition(payload)) {
                is AdminCompetitionSaveResult.Success -> {
                    validationErrors = AdminCompetitionValidationErrors()
                    isSaving = false
                    onSavedSuccess(result.competition)
                }
                is AdminCompetitionSaveResult.ValidationFailed -> {
                    validationErrors = result.errors
                    isSaving = false
                    snackbarHostState.showSnackbar("Please fix the highlighted validation issues before continuing.")
                }
                is AdminCompetitionSaveResult.Error -> {
                    validationErrors = validationErrors.copy(generalError = result.message)
                    isSaving = false
                    snackbarHostState.showSnackbar(result.message)
                }
            }
        }
    }

    val accent = categoryAccentColor(draft.category)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shadowElevation = 1.dp
            ) {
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
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("admin_editor_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(id = R.string.action_back)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "DEVELOPMENT ONLY • ADMIN EDITOR",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFF59E0B),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isEditMode) "Edit Competition" else "Create Competition",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("admin_editor_screen_title")
                        )
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { submitDraft(publish = false) },
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("admin_editor_save_draft_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Draft", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = { submitDraft(publish = true) },
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1.25f)
                            .height(50.dp)
                            .testTag("admin_editor_publish_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Publish,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isEditMode && existingCompetition?.isPublished == true) {
                                "Save & Publish"
                            } else {
                                "Publish Competition"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("admin_editor_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (validationErrors.hasErrors) {
                item(key = "validation_summary") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_editor_validation_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = validationErrors.generalError
                                    ?: "Please review the highlighted fields before publishing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // 1. BASIC INFORMATION
            item(key = "section_basic_header") {
                EditorSectionHeading(
                    step = "01",
                    title = "Competition Identity",
                    subtitle = "Title, description, category, and banner artwork"
                )
            }

            item(key = "field_title") {
                OutlinedTextField(
                    value = draft.title,
                    onValueChange = {
                        draft = draft.copy(title = it)
                        if (validationErrors.titleError != null) {
                            validationErrors = validationErrors.copy(titleError = null)
                        }
                    },
                    label = { Text("Competition Title *") },
                    placeholder = { Text("e.g., Monsoon Watercolor Showcase") },
                    singleLine = true,
                    isError = validationErrors.titleError != null,
                    supportingText = validationErrors.titleError?.let { err ->
                        {
                            Text(
                                text = err,
                                modifier = Modifier.testTag("admin_editor_title_error")
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_editor_title_input")
                )
            }

            item(key = "field_description") {
                OutlinedTextField(
                    value = draft.description,
                    onValueChange = {
                        draft = draft.copy(description = it)
                        if (validationErrors.descriptionError != null) {
                            validationErrors = validationErrors.copy(descriptionError = null)
                        }
                    },
                    label = { Text("Competition Description *") },
                    placeholder = { Text("Describe the creative brief, judging expectations, and highlights...") },
                    minLines = 3,
                    maxLines = 5,
                    isError = validationErrors.descriptionError != null,
                    supportingText = validationErrors.descriptionError?.let { err ->
                        {
                            Text(
                                text = err,
                                modifier = Modifier.testTag("admin_editor_description_error")
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_editor_description_input")
                )
            }

            item(key = "field_category") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Competition Category *",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompetitionCategory.entries.forEach { category ->
                            val selected = draft.category == category
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    draft = draft.copy(
                                        category = category,
                                        bannerImage = category.defaultBannerRes
                                    )
                                },
                                label = { Text(category.title) },
                                modifier = Modifier.testTag("admin_editor_cat_${category.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            item(key = "field_banner") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Competition Banner",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (!draft.bannerImageUrl.isNullOrBlank()) {
                                    TextButton(
                                        onClick = { draft = draft.copy(bannerImageUrl = null) },
                                        modifier = Modifier.testTag("admin_editor_reset_banner_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Reset")
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        bannerPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.testTag("admin_editor_pick_banner_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Image,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Pick Custom")
                                }
                            }
                        }

                        // Active banner preview
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        ) {
                            val customUrl = draft.bannerImageUrl?.takeIf { it.isNotBlank() }
                            if (customUrl != null) {
                                val model: Any = when {
                                    customUrl.startsWith("content://") ||
                                        customUrl.startsWith("file://") ||
                                        customUrl.startsWith("http") -> Uri.parse(customUrl)
                                    else -> File(customUrl)
                                }
                                AsyncImage(
                                    model = model,
                                    contentDescription = "Selected custom competition banner",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = draft.bannerImage),
                                    contentDescription = "Selected curated competition banner",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        // Curated preset thumbnails
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(CompetitionCategory.entries) { preset ->
                                val isSelected = draft.bannerImageUrl.isNullOrBlank() &&
                                    draft.bannerImage == preset.defaultBannerRes
                                Box(
                                    modifier = Modifier
                                        .size(width = 88.dp, height = 54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            },
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            draft = draft.copy(
                                                bannerImage = preset.defaultBannerRes,
                                                bannerImageUrl = null
                                            )
                                        }
                                        .testTag("admin_editor_banner_preset_${preset.name.lowercase()}")
                                ) {
                                    Image(
                                        painter = painterResource(id = preset.defaultBannerRes),
                                        contentDescription = "${preset.shortTitle} preset banner",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "field_status_and_featured") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Competition Lifecycle Status",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val editableStatuses = listOf(
                            CompetitionStatus.REGISTRATION_OPEN,
                            CompetitionStatus.SUBMISSION_OPEN,
                            CompetitionStatus.UPCOMING,
                            CompetitionStatus.REGISTRATION_CLOSED,
                            CompetitionStatus.SUBMISSION_CLOSED,
                            CompetitionStatus.UNDER_EVALUATION,
                            CompetitionStatus.RESULTS_ANNOUNCED,
                            CompetitionStatus.COMPLETED
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            editableStatuses.forEach { st ->
                                FilterChip(
                                    selected = draft.status == st,
                                    onClick = { draft = draft.copy(status = st) },
                                    label = { Text(st.label) },
                                    modifier = Modifier.testTag("admin_editor_status_${st.name.lowercase()}")
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Feature on Home Spotlight",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Display in the Featured Competitions carousel when published",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = draft.isFeatured,
                                onCheckedChange = { draft = draft.copy(isFeatured = it) },
                                modifier = Modifier.testTag("admin_editor_featured_switch")
                            )
                        }
                    }
                }
            }

            // 2. TOPIC & RULES
            item(key = "section_topic_header") {
                EditorSectionHeading(
                    step = "02",
                    title = "Topic & Rules",
                    subtitle = "Set the creative prompt and participant rules"
                )
            }

            item(key = "field_topic") {
                OutlinedTextField(
                    value = draft.topic,
                    onValueChange = {
                        draft = draft.copy(topic = it)
                        if (validationErrors.topicError != null) {
                            validationErrors = validationErrors.copy(topicError = null)
                        }
                    },
                    label = { Text("Competition Topic *") },
                    placeholder = { Text("e.g., Golden Hour Through a Window") },
                    singleLine = true,
                    isError = validationErrors.topicError != null,
                    supportingText = validationErrors.topicError?.let { err ->
                        {
                            Text(
                                text = err,
                                modifier = Modifier.testTag("admin_editor_topic_error")
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_editor_topic_input")
                )
            }

            item(key = "field_rules_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Competition Rules *",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = { draft = draft.copy(rules = draft.rules + "") },
                        modifier = Modifier.testTag("admin_editor_add_rule_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Rule")
                    }
                }
            }

            draft.rules.forEachIndexed { index, ruleText ->
                item(key = "rule_row_$index") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = ruleText,
                            onValueChange = { updated ->
                                val next = draft.rules.toMutableList()
                                next[index] = updated
                                draft = draft.copy(rules = next)
                                if (validationErrors.rulesError != null) {
                                    validationErrors = validationErrors.copy(rulesError = null)
                                }
                            },
                            label = { Text("Rule ${index + 1}") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_editor_rule_input_$index")
                        )
                        if (draft.rules.size > 1) {
                            IconButton(
                                onClick = {
                                    val next = draft.rules.toMutableList().also { it.removeAt(index) }
                                    draft = draft.copy(rules = next)
                                },
                                modifier = Modifier.testTag("admin_editor_rule_remove_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove rule ${index + 1}"
                                )
                            }
                        }
                    }
                }
            }

            if (validationErrors.rulesError != null) {
                item(key = "rules_error") {
                    Text(
                        text = validationErrors.rulesError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("admin_editor_rules_error")
                    )
                }
            }

            // 3. FREE ENTRY & PARTICIPANT SLOTS
            item(key = "section_fee_slots_header") {
                EditorSectionHeading(
                    step = "03",
                    title = "Free Entry & Participant Slots",
                    subtitle = "All TalentVerse competitions are 100% free to join; configure slot capacity below"
                )
            }

            item(key = "field_free_entry_notice") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF1F6E4A).copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_editor_free_entry_notice")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "FREE ENTRY • 100% Free Creative Competition",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Entry fees and participant-funded cash prize pools are permanently disabled across TalentVerse. Creators participate free and earn digital certificates & gallery spotlights.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "field_slots") {
                val parsedMax = draft.maxSlotsInput.trim().toIntOrNull() ?: 0
                val computedAvailable = (parsedMax - occupiedSlots).coerceAtLeast(0)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft.maxSlotsInput,
                        onValueChange = {
                            draft = draft.copy(maxSlotsInput = it)
                            if (validationErrors.maxSlotsError != null) {
                                validationErrors = validationErrors.copy(maxSlotsError = null)
                            }
                        },
                        label = { Text("Maximum Participant Slots *") },
                        placeholder = { Text("e.g., 120") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = validationErrors.maxSlotsError != null,
                        supportingText = validationErrors.maxSlotsError?.let { err ->
                            {
                                Text(
                                    text = err,
                                    modifier = Modifier.testTag("admin_editor_slots_error")
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_editor_slots_input")
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Occupied: $occupiedSlots",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Available: $computedAvailable",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Max: $parsedMax",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 4. DEADLINES
            item(key = "section_deadlines_header") {
                EditorSectionHeading(
                    step = "04",
                    title = "Deadlines",
                    subtitle = "Set registration close and submission cutoff dates"
                )
            }

            item(key = "field_reg_deadline") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = draft.registrationDeadline,
                        onValueChange = {
                            draft = draft.copy(
                                registrationDeadline = it,
                                registrationDeadlineEpochMillis = null
                            )
                            if (validationErrors.registrationDeadlineError != null) {
                                validationErrors = validationErrors.copy(registrationDeadlineError = null)
                            }
                        },
                        label = { Text("Registration Deadline *") },
                        placeholder = { Text("e.g., Aug 20, 2026 • 11:59 PM") },
                        singleLine = true,
                        isError = validationErrors.registrationDeadlineError != null,
                        supportingText = validationErrors.registrationDeadlineError?.let { err ->
                            {
                                Text(
                                    text = err,
                                    modifier = Modifier.testTag("admin_editor_reg_deadline_error")
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_editor_reg_deadline_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(5, 10, 15).forEach { days ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    val epoch = System.currentTimeMillis() + days * DAY_MILLIS
                                    draft = draft.copy(
                                        registrationDeadline = AdminCompetitionValidator.formatDeadlineLabel(epoch),
                                        registrationDeadlineEpochMillis = epoch
                                    )
                                    validationErrors = validationErrors.copy(registrationDeadlineError = null)
                                },
                                label = { Text("+$days days") }
                            )
                        }
                    }
                }
            }

            item(key = "field_sub_deadline") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = draft.submissionDeadline,
                        onValueChange = {
                            draft = draft.copy(
                                submissionDeadline = it,
                                submissionDeadlineEpochMillis = null
                            )
                            if (validationErrors.submissionDeadlineError != null) {
                                validationErrors = validationErrors.copy(submissionDeadlineError = null)
                            }
                        },
                        label = { Text("Submission Deadline *") },
                        placeholder = { Text("e.g., Aug 25, 2026 • 11:59 PM") },
                        singleLine = true,
                        isError = validationErrors.submissionDeadlineError != null,
                        supportingText = validationErrors.submissionDeadlineError?.let { err ->
                            {
                                Text(
                                    text = err,
                                    modifier = Modifier.testTag("admin_editor_sub_deadline_error")
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_editor_sub_deadline_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(7, 14, 21).forEach { days ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    val epoch = System.currentTimeMillis() + days * DAY_MILLIS
                                    draft = draft.copy(
                                        submissionDeadline = AdminCompetitionValidator.formatDeadlineLabel(epoch),
                                        submissionDeadlineEpochMillis = epoch
                                    )
                                    validationErrors = validationErrors.copy(submissionDeadlineError = null)
                                },
                                label = { Text("+$days days") }
                            )
                        }
                    }
                }
            }

            // 5. RECOGNITION & CERTIFICATES
            item(key = "section_recognition_header") {
                EditorSectionHeading(
                    step = "05",
                    title = "Recognition & Certificates",
                    subtitle = "Highlight the digital certificate and Winners Gallery recognition for top creators"
                )
            }

            item(key = "field_recognition") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft.recognitionHighlight,
                        onValueChange = { draft = draft.copy(recognitionHighlight = it) },
                        label = { Text("Recognition & Certificate Highlight") },
                        placeholder = { Text("e.g., Official Digital Certificate & Winners Gallery Spotlight") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_editor_recognition_input")
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Winners receive verified digital certificates on their Creator Profile and spotlight placement in the Winners Gallery.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun EditorSectionHeading(
    step: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = "SECTION $step",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
