package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Competition
import com.example.data.model.CompetitionRegistration
import com.example.data.model.RegistrationRequest
import com.example.data.model.RegistrationSubmitResult
import com.example.data.model.RegistrationValidationErrors
import com.example.data.registration.RegistrationValidator
import com.example.ui.components.CategoryBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.categoryAccentColor
import kotlinx.coroutines.launch

@Composable
fun CompetitionRegistrationScreen(
    competition: Competition,
    existingRegistration: CompetitionRegistration?,
    onBack: () -> Unit,
    onSubmitRegistration: suspend (RegistrationRequest) -> RegistrationSubmitResult,
    onOpenMyCompetitions: () -> Unit,
    onOpenSubmission: (String) -> Unit
) {
    val accent = categoryAccentColor(competition.category)
    val scope = rememberCoroutineScope()

    var participantName by rememberSaveable(competition.id) { mutableStateOf("") }
    var emailAddress by rememberSaveable(competition.id) { mutableStateOf("") }
    var phoneNumber by rememberSaveable(competition.id) { mutableStateOf("") }
    var acceptedRules by rememberSaveable(competition.id) { mutableStateOf(false) }

    var validationErrors by remember(competition.id) { mutableStateOf(RegistrationValidationErrors()) }
    var isSubmitting by remember(competition.id) { mutableStateOf(false) }
    var confirmedRegistration by remember(competition.id) { mutableStateOf<CompetitionRegistration?>(null) }
    var duplicateDetected by remember(competition.id) { mutableStateOf<CompetitionRegistration?>(null) }
    var unavailableMessage by remember(competition.id) { mutableStateOf<String?>(null) }

    val activeDuplicate = duplicateDetected ?: existingRegistration.takeIf { confirmedRegistration == null }

    // Pre-check competition eligibility for immediate UI clarity (deadline, slots, status)
    val precheckIssue = remember(competition, activeDuplicate) {
        RegistrationValidator.checkCompetitionEligibility(
            competition = competition,
            existingRegistrations = listOfNotNull(activeDuplicate),
            nowMillis = System.currentTimeMillis()
        )
    }

    val precheckUnavailableReason = (precheckIssue as? RegistrationSubmitResult.RegistrationUnavailable)?.reason
        ?: unavailableMessage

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
                        onClick = onBack,
                        modifier = Modifier.testTag("registration_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(id = R.string.action_back)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "COMPETITION REGISTRATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    Text(
                        text = when {
                            confirmedRegistration != null -> stringResource(id = R.string.registration_confirmed_title)
                            activeDuplicate != null -> "Already Registered"
                            else -> stringResource(id = R.string.registration_title)
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        },
        bottomBar = {
            if (confirmedRegistration == null && activeDuplicate == null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Entry: ${competition.entryLabel}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${competition.availableSlots} of ${competition.totalSlots} slots left",
                                style = MaterialTheme.typography.bodySmall,
                                color = accent
                            )
                        }

                        val canSubmit = !isSubmitting && precheckUnavailableReason == null

                        Button(
                            onClick = {
                                if (isSubmitting) return@Button
                                val request = RegistrationRequest(
                                    competitionId = competition.id,
                                    participantName = participantName,
                                    emailAddress = emailAddress,
                                    phoneNumber = phoneNumber,
                                    rulesAccepted = acceptedRules
                                )
                                // Validate form locally first for instant feedback
                                val localErrors = RegistrationValidator.validateForm(request)
                                if (localErrors.hasErrors) {
                                    validationErrors = localErrors
                                    return@Button
                                }
                                validationErrors = RegistrationValidationErrors()
                                isSubmitting = true
                                scope.launch {
                                    when (val result = onSubmitRegistration(request)) {
                                        is RegistrationSubmitResult.Success -> {
                                            confirmedRegistration = result.registration
                                        }
                                        is RegistrationSubmitResult.ValidationFailed -> {
                                            validationErrors = result.errors
                                        }
                                        is RegistrationSubmitResult.DuplicateRegistration -> {
                                            duplicateDetected = result.existing
                                        }
                                        is RegistrationSubmitResult.RegistrationUnavailable -> {
                                            unavailableMessage = result.reason
                                        }
                                    }
                                    isSubmitting = false
                                }
                            },
                            enabled = canSubmit,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("registration_submit_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = Color(0xFF0E111A),
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .testTag("registration_loading_indicator"),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Confirming Registration…",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            } else if (precheckUnavailableReason != null) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Registration Unavailable",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.HowToReg,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Confirm Free Registration",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        when {
            confirmedRegistration != null -> {
                RegistrationConfirmationContent(
                    registration = confirmedRegistration!!,
                    accent = accent,
                    isAlreadyRegisteredNotice = false,
                    onViewMyCompetitions = onOpenMyCompetitions,
                    onProceedToSubmission = { onOpenSubmission(competition.id) },
                    onBackToDetail = onBack,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }

            activeDuplicate != null -> {
                RegistrationConfirmationContent(
                    registration = activeDuplicate,
                    accent = accent,
                    isAlreadyRegisteredNotice = true,
                    onViewMyCompetitions = onOpenMyCompetitions,
                    onProceedToSubmission = { onOpenSubmission(competition.id) },
                    onBackToDetail = onBack,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .testTag("registration_scroll_list"),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Auto-populated Competition Summary Card
                    item {
                        AutoPopulatedCompetitionCard(
                            competition = competition,
                            accent = accent
                        )
                    }

                    // 2. Unavailable Notice (Deadline Passed / Slots Full / Closed / Upcoming)
                    if (precheckUnavailableReason != null) {
                        item {
                            RegistrationAlertBanner(
                                title = "Registration Closed or Unavailable",
                                message = precheckUnavailableReason,
                                testTag = "registration_unavailable_banner"
                            )
                        }
                    }

                    // 4. General Validation Error Banner
                    if (validationErrors.generalError != null) {
                        item {
                            RegistrationAlertBanner(
                                title = "Please Review Your Details",
                                message = validationErrors.generalError!!,
                                testTag = "registration_general_error"
                            )
                        }
                    }

                    // 5. Participant Information Form Header & Fields (individual items for smooth keyboard/small-screen scrolling)
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Participant Details",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = participantName,
                            onValueChange = {
                                participantName = it
                                if (validationErrors.participantNameError != null) {
                                    validationErrors = validationErrors.copy(participantNameError = null)
                                }
                            },
                            enabled = precheckUnavailableReason == null && !isSubmitting,
                            label = { Text("Participant Name *") },
                            placeholder = { Text("Enter your full name") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null
                                )
                            },
                            isError = validationErrors.participantNameError != null,
                            supportingText = validationErrors.participantNameError?.let { errorText ->
                                {
                                    Text(
                                        text = errorText,
                                        modifier = Modifier.testTag("registration_name_error")
                                    )
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("registration_name_input")
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = emailAddress,
                            onValueChange = {
                                emailAddress = it
                                if (validationErrors.emailError != null) {
                                    validationErrors = validationErrors.copy(emailError = null)
                                }
                            },
                            enabled = precheckUnavailableReason == null && !isSubmitting,
                            label = { Text("Email Address *") },
                            placeholder = { Text("you@example.com") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Email,
                                    contentDescription = null
                                )
                            },
                            isError = validationErrors.emailError != null,
                            supportingText = validationErrors.emailError?.let { errorText ->
                                {
                                    Text(
                                        text = errorText,
                                        modifier = Modifier.testTag("registration_email_error")
                                    )
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("registration_email_input")
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = {
                                phoneNumber = it
                                if (validationErrors.phoneError != null) {
                                    validationErrors = validationErrors.copy(phoneError = null)
                                }
                            },
                            enabled = precheckUnavailableReason == null && !isSubmitting,
                            label = { Text("Phone Number *") },
                            placeholder = { Text("+1 555 234 5678") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Phone,
                                    contentDescription = null
                                )
                            },
                            isError = validationErrors.phoneError != null,
                            supportingText = validationErrors.phoneError?.let { errorText ->
                                {
                                    Text(
                                        text = errorText,
                                        modifier = Modifier.testTag("registration_phone_error")
                                    )
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("registration_phone_input")
                        )
                    }

                    // 6. Competition Rules Summary Card
                    item {
                        Card(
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Gavel,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "Competition Rules",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                competition.rules.forEachIndexed { index, rule ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = "${index + 1}.",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = accent,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = rule,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 7. Rules Acceptance Checkbox Card (independently scrollable)
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (validationErrors.rulesError != null) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(
                                            enabled = precheckUnavailableReason == null && !isSubmitting
                                        ) {
                                            acceptedRules = !acceptedRules
                                            if (acceptedRules && validationErrors.rulesError != null) {
                                                validationErrors = validationErrors.copy(rulesError = null)
                                            }
                                        }
                                        .padding(vertical = 4.dp)
                                        .testTag("registration_rules_row"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = acceptedRules,
                                        onCheckedChange = { checked ->
                                            acceptedRules = checked
                                            if (checked && validationErrors.rulesError != null) {
                                                validationErrors = validationErrors.copy(rulesError = null)
                                            }
                                        },
                                        enabled = precheckUnavailableReason == null && !isSubmitting,
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = accent,
                                            checkmarkColor = Color(0xFF0E111A)
                                        ),
                                        modifier = Modifier.testTag("registration_rules_checkbox")
                                    )
                                    Text(
                                        text = "I accept all competition rules, deadlines, and eligibility guidelines.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                AnimatedVisibility(visible = validationErrors.rulesError != null) {
                                    Text(
                                        text = validationErrors.rulesError.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier
                                            .padding(start = 12.dp, bottom = 4.dp)
                                            .testTag("registration_rules_error")
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }
        }
    }
}

@Composable
private fun AutoPopulatedCompetitionCard(
    competition: Competition,
    accent: Color
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("registration_competition_summary_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryBadge(
                    category = competition.category,
                    modifier = Modifier.testTag("registration_comp_category")
                )
                StatusPill(
                    status = competition.effectiveStatus,
                    isSlotsFull = competition.isSlotsFull
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "COMPETITION NAME",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
                Text(
                    text = competition.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("registration_comp_name")
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Competition Topic",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = competition.topic,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("registration_comp_topic")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RegistrationMiniMetric(
                    icon = Icons.Rounded.LocalOffer,
                    label = "Participation",
                    value = competition.entryLabel,
                    accent = accent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("registration_entry_fee")
                )
                RegistrationMiniMetric(
                    icon = Icons.Rounded.Groups,
                    label = "Slots Left",
                    value = "${competition.availableSlots}/${competition.totalSlots}",
                    accent = accent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("registration_slots")
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Registration Deadline: ${competition.registrationDeadline}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("registration_deadline")
                )
            }
        }
    }
}

@Composable
private fun RegistrationMiniMetric(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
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

@Composable
private fun RegistrationAlertBanner(
    title: String,
    message: String,
    testTag: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

@Composable
private fun RegistrationConfirmationContent(
    registration: CompetitionRegistration,
    accent: Color,
    isAlreadyRegisteredNotice: Boolean,
    onViewMyCompetitions: () -> Unit,
    onProceedToSubmission: () -> Unit,
    onBackToDetail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val successColor = Color(0xFF4ADE80)

    LazyColumn(
        modifier = modifier.testTag(
            if (isAlreadyRegisteredNotice) {
                "registration_already_registered_view"
            } else {
                "registration_confirmation_view"
            }
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.16f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = successColor.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, successColor.copy(alpha = 0.5f))
                    ) {
                        Box(
                            modifier = Modifier.size(68.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isAlreadyRegisteredNotice) {
                                    Icons.Rounded.Verified
                                } else {
                                    Icons.Rounded.CheckCircle
                                },
                                contentDescription = null,
                                tint = successColor,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }

                    Text(
                        text = if (isAlreadyRegisteredNotice) {
                            "You Are Already Registered!"
                        } else {
                            "Registration Confirmed!"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("confirmation_success_title")
                    )

                    Text(
                        text = if (isAlreadyRegisteredNotice) {
                            "Duplicate registration is prevented for this competition. Your existing pass is active and ready for entry submission."
                        } else {
                            "Your free spot has been reserved in TalentVerse. Keep your Registration ID handy when submitting your entry."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {}
                            .testTag("confirmation_registration_id")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ConfirmationNumber,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "ID: ${registration.registrationId}",
                                style = MaterialTheme.typography.titleSmall,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Confirmation Details Ticket Card
        item {
            Card(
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Registration Pass Details",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    ConfirmationDetailRow(
                        label = "Competition Name",
                        value = registration.competitionName,
                        testTag = "confirmation_competition_name"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ConfirmationDetailRow(
                        label = "Participant Name",
                        value = registration.participantName,
                        testTag = "confirmation_participant_name"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ConfirmationDetailRow(
                        label = "Registration ID",
                        value = registration.registrationId,
                        testTag = "confirmation_registration_id_row"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ConfirmationDetailRow(
                        label = "Registration Date",
                        value = registration.registrationDateLabel,
                        testTag = "confirmation_registration_date"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ConfirmationDetailRow(
                        label = "Competition Topic",
                        value = registration.competitionTopic,
                        testTag = "confirmation_competition_topic"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ConfirmationDetailRow(
                        label = "Submission Deadline",
                        value = registration.submissionDeadline,
                        testTag = "confirmation_submission_deadline"
                    )
                }
            }
        }

        // Action Buttons
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onViewMyCompetitions,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("confirmation_my_competitions_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color(0xFF0E111A)
                    )
                ) {
                    Text(
                        text = "View My Competitions",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }

                OutlinedButton(
                    onClick = onProceedToSubmission,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirmation_submit_entry_button")
                ) {
                    Text(
                        text = "Proceed to Submit Entry",
                        style = MaterialTheme.typography.titleSmall,
                        color = accent
                    )
                }

                TextButton(
                    onClick = onBackToDetail,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirmation_back_to_detail_button")
                ) {
                    Text("Back to Competition Details")
                }
            }
        }
    }
}

@Composable
private fun ConfirmationDetailRow(
    label: String,
    value: String,
    testTag: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
