package com.example.data.admin

import com.example.data.model.AdminCompetitionDraft
import com.example.data.model.AdminCompetitionValidationErrors
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionSpec
import com.example.data.model.CompetitionStatus
import com.example.data.model.JudgingCriterion
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure domain validator & builder for Admin Dashboard free competition management.
 * Validates title, description, topic, max/occupied slots, deadlines, and rules before publishing.
 * All competitions are strictly free to join (no entry fees or cash prize pools).
 */
object AdminCompetitionValidator {

    const val MIN_TITLE_LENGTH = 4
    const val MIN_DESCRIPTION_LENGTH = 20
    const val MAX_PARTICIPANT_SLOTS = 10_000
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun validateDraft(
        draft: AdminCompetitionDraft,
        occupiedSlots: Int = 0,
        requirePublishChecks: Boolean = draft.isPublished
    ): AdminCompetitionValidationErrors {
        val title = draft.title.trim()
        val description = draft.description.trim()
        val topic = draft.topic.trim()

        val titleError = when {
            title.isEmpty() -> "Competition title is required."
            title.length < MIN_TITLE_LENGTH -> "Title must be at least $MIN_TITLE_LENGTH characters."
            else -> null
        }

        val descriptionError = when {
            requirePublishChecks && description.isEmpty() -> "Competition description is required to publish."
            description.isNotEmpty() && description.length < MIN_DESCRIPTION_LENGTH ->
                "Description must be at least $MIN_DESCRIPTION_LENGTH characters."
            else -> null
        }

        val topicError = when {
            requirePublishChecks && topic.isEmpty() -> "Competition topic is required to publish."
            topic.isNotEmpty() && topic.length < 3 -> "Topic must be at least 3 characters."
            else -> null
        }

        val parsedSlots = draft.maxSlotsInput.trim().toIntOrNull()
        val maxSlotsError = when {
            parsedSlots == null -> "Enter a valid whole number for maximum slots."
            parsedSlots < 1 -> "Maximum slots must be at least 1."
            parsedSlots > MAX_PARTICIPANT_SLOTS -> "Maximum slots cannot exceed $MAX_PARTICIPANT_SLOTS."
            parsedSlots < occupiedSlots -> "Maximum slots cannot be less than currently occupied slots ($occupiedSlots)."
            else -> null
        }

        val regDeadlineText = draft.registrationDeadline.trim()
        val subDeadlineText = draft.submissionDeadline.trim()

        val regDeadlineError = if (requirePublishChecks && regDeadlineText.isEmpty()) {
            "Registration deadline is required to publish."
        } else {
            null
        }

        val subDeadlineError = when {
            requirePublishChecks && subDeadlineText.isEmpty() ->
                "Submission deadline is required to publish."
            draft.registrationDeadlineEpochMillis != null &&
                draft.submissionDeadlineEpochMillis != null &&
                draft.submissionDeadlineEpochMillis < draft.registrationDeadlineEpochMillis ->
                "Submission deadline cannot be earlier than the registration deadline."
            else -> null
        }

        val cleanedRules = draft.rules.map { it.trim() }.filter { it.isNotBlank() }
        val rulesError = if (requirePublishChecks && cleanedRules.isEmpty()) {
            "Add at least one competition rule before publishing."
        } else {
            null
        }

        return AdminCompetitionValidationErrors(
            titleError = titleError,
            descriptionError = descriptionError,
            topicError = topicError,
            maxSlotsError = maxSlotsError,
            registrationDeadlineError = regDeadlineError,
            submissionDeadlineError = subDeadlineError,
            rulesError = rulesError
        )
    }

    fun validateExistingForPublish(competition: Competition): AdminCompetitionValidationErrors {
        return validateDraft(
            draft = toDraft(competition).copy(isPublished = true),
            occupiedSlots = competition.registeredCount,
            requirePublishChecks = true
        )
    }

    fun toDraft(competition: Competition): AdminCompetitionDraft = AdminCompetitionDraft(
        id = competition.id,
        title = competition.title,
        subtitle = competition.subtitle,
        category = competition.category,
        description = competition.description,
        topic = competition.topic,
        maxSlotsInput = competition.totalSlots.toString(),
        registrationDeadline = competition.registrationDeadline,
        submissionDeadline = competition.submissionDeadline,
        registrationDeadlineEpochMillis = competition.registrationDeadlineEpochMillis,
        submissionDeadlineEpochMillis = competition.submissionDeadlineEpochMillis,
        rules = competition.rules.ifEmpty { listOf("") },
        eligibility = competition.eligibility.ifEmpty {
            listOf("Open to independent creators aged 14+ worldwide — 100% free entry.")
        },
        recognitionHighlight = competition.recognitionHighlight,
        status = competition.status,
        bannerImage = competition.bannerImage,
        bannerImageUrl = competition.bannerImageUrl,
        isFeatured = competition.isFeatured,
        isPublished = competition.isPublished,
        hostName = competition.hostName
    )

    fun buildCompetitionFromDraft(
        draft: AdminCompetitionDraft,
        existing: Competition?,
        generatedId: String,
        nowMillis: Long,
        persistedBannerUrl: String?
    ): Competition {
        val maxSlots = (draft.maxSlotsInput.trim().toIntOrNull() ?: 100).coerceAtLeast(1)
        val occupied = existing?.registeredCount ?: 0
        val available = (maxSlots - occupied).coerceAtLeast(0)

        val cleanedRules = draft.rules.map { it.trim() }.filter { it.isNotBlank() }
        val cleanedEligibility = draft.eligibility.map { it.trim() }.filter { it.isNotBlank() }
            .ifEmpty { listOf("Open to independent creators aged 14+ worldwide — 100% free entry.") }

        val regEpoch = draft.registrationDeadlineEpochMillis
            ?: parseDeadlineEpoch(draft.registrationDeadline)
            ?: (nowMillis + 7L * DAY_MS)
        val subEpoch = draft.submissionDeadlineEpochMillis
            ?: parseDeadlineEpoch(draft.submissionDeadline)
            ?: (regEpoch + 3L * DAY_MS)

        val resolvedStatus = if (
            available == 0 &&
            (draft.status == CompetitionStatus.REGISTRATION_OPEN ||
                draft.status == CompetitionStatus.SUBMISSION_OPEN)
        ) {
            CompetitionStatus.SLOTS_FULL
        } else {
            draft.status
        }

        val recognition = draft.recognitionHighlight.trim()
            .ifBlank { "Official Digital Certificate & Winners Gallery Spotlight" }
        val deadlineLabel = buildDeadlineLabel(resolvedStatus, subEpoch, nowMillis)
        val scheduleDateLabel = if (draft.submissionDeadline.isNotBlank()) {
            "Closes ${draft.submissionDeadline.substringBefore("•").trim()}"
        } else {
            "Schedule TBA"
        }

        val subtitle = draft.subtitle.trim().ifBlank {
            "${draft.category.title} • ${draft.topic.trim().ifBlank { draft.category.subtitle }}"
        }

        return Competition(
            id = existing?.id ?: generatedId,
            title = draft.title.trim(),
            subtitle = subtitle,
            category = draft.category,
            description = draft.description.trim(),
            topic = draft.topic.trim(),
            totalSlots = maxSlots,
            availableSlots = available,
            registrationDeadline = draft.registrationDeadline.trim(),
            submissionDeadline = draft.submissionDeadline.trim(),
            registrationDeadlineEpochMillis = regEpoch,
            submissionDeadlineEpochMillis = subEpoch,
            rules = cleanedRules,
            eligibility = cleanedEligibility,
            recognitionHighlight = recognition,
            recognitionHighlights = existing?.recognitionHighlights?.takeIf { it.isNotEmpty() } ?: listOf(
                recognition,
                "Verified Digital Achievement Certificate on your Creator Profile",
                "Community showcase in the TalentVerse Winners Gallery"
            ),
            status = resolvedStatus,
            bannerImage = draft.bannerImage,
            bannerImageUrl = persistedBannerUrl ?: draft.bannerImageUrl?.takeIf { it.isNotBlank() },
            isFeatured = draft.isFeatured,
            isPublished = draft.isPublished,
            createdAtEpochMillis = existing?.createdAtEpochMillis?.takeIf { it > 0L } ?: nowMillis,
            hostName = draft.hostName.trim().ifBlank { "TalentVerse Curatorial Board" },
            deadlineLabel = deadlineLabel,
            scheduleDateLabel = scheduleDateLabel,
            specs = existing?.specs?.takeIf { it.isNotEmpty() && existing.category == draft.category }
                ?: defaultSpecsFor(draft.category),
            judgingCriteria = existing?.judgingCriteria?.takeIf { it.isNotEmpty() && existing.category == draft.category }
                ?: defaultCriteriaFor(draft.category),
            tags = existing?.tags?.takeIf { it.isNotEmpty() && existing.category == draft.category }
                ?: listOf(draft.category.shortTitle, "Free Entry", "Certificates"),
            creativePrompt = existing?.creativePrompt,
            sampleScript = existing?.sampleScript,
            mediumOptions = existing?.mediumOptions ?: emptyList(),
            vocalKeyOrGenre = existing?.vocalKeyOrGenre
        )
    }

    fun formatDeadlineLabel(epochMillis: Long): String {
        val formatter = SimpleDateFormat("MMM d, yyyy • '11:59 PM'", Locale.US)
        return formatter.format(Date(epochMillis))
    }

    private fun parseDeadlineEpoch(raw: String): Long? {
        val cleaned = raw.substringBefore("•").substringBefore("(").trim()
        if (cleaned.isBlank()) return null
        val patterns = listOf("MMM d, yyyy", "MMMM d, yyyy", "yyyy-MM-dd", "MM/dd/yyyy")
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(cleaned)
            }.getOrNull()
            if (parsed != null) {
                return parsed.time + (23L * 60L * 60L * 1000L)
            }
        }
        return null
    }

    private fun buildDeadlineLabel(
        status: CompetitionStatus,
        submissionEpochMillis: Long,
        nowMillis: Long
    ): String = when (status) {
        CompetitionStatus.SLOTS_FULL -> "All slots filled"
        CompetitionStatus.REGISTRATION_CLOSED -> "Reg. closed"
        CompetitionStatus.SUBMISSION_CLOSED -> "Uploads locked"
        CompetitionStatus.UNDER_EVALUATION -> "Jury scoring"
        CompetitionStatus.RESULTS_ANNOUNCED -> "Winners live"
        CompetitionStatus.COMPLETED -> "Completed"
        CompetitionStatus.UPCOMING -> "Opens soon"
        CompetitionStatus.REGISTRATION_OPEN,
        CompetitionStatus.SUBMISSION_OPEN -> {
            val daysLeft = ((submissionEpochMillis - nowMillis) / DAY_MS).coerceAtLeast(1L)
            if (daysLeft == 1L) "1 day left" else "$daysLeft days left"
        }
    }

    private fun defaultSpecsFor(category: CompetitionCategory): List<CompetitionSpec> = when (category) {
        CompetitionCategory.DRAWING -> listOf(
            CompetitionSpec("Accepted Formats", "JPG, JPEG, PNG"),
            CompetitionSpec("Entry Limit", "1 artwork per registered artist"),
            CompetitionSpec("Max File Size", "15 MB")
        )
        CompetitionCategory.SINGING -> listOf(
            CompetitionSpec("Audio Format", "MP3 or WAV only"),
            CompetitionSpec("Duration", "1:30 – 3:00 minutes"),
            CompetitionSpec("Max File Size", "25 MB")
        )
        CompetitionCategory.STORYTELLING -> listOf(
            CompetitionSpec("Audio Format", "Audio Only (MP3 or WAV)"),
            CompetitionSpec("Duration", "2 – 5 minutes spoken audio"),
            CompetitionSpec("Max File Size", "25 MB")
        )
        CompetitionCategory.VOICEOVER -> listOf(
            CompetitionSpec("Audio Format", "Audio Only (MP3 or WAV)"),
            CompetitionSpec("Runtime", "45 – 120 seconds"),
            CompetitionSpec("Max File Size", "25 MB")
        )
    }

    private fun defaultCriteriaFor(category: CompetitionCategory): List<JudgingCriterion> = when (category) {
        CompetitionCategory.DRAWING -> listOf(
            JudgingCriterion("Originality & Vision", 35, "Fresh perspective on the competition topic."),
            JudgingCriterion("Technique & Craft", 35, "Confident brushwork, line discipline, and finish."),
            JudgingCriterion("Composition & Mood", 30, "Cohesive storytelling and visual balance.")
        )
        CompetitionCategory.SINGING -> listOf(
            JudgingCriterion("Pitch & Vocal Control", 35, "Intonation accuracy, breath support, and range."),
            JudgingCriterion("Emotional Delivery", 35, "Authentic expression and lyric connection."),
            JudgingCriterion("Tone & Dynamics", 30, "Warmth, texture, and dynamic phrasing.")
        )
        CompetitionCategory.STORYTELLING -> listOf(
            JudgingCriterion("Narrative Arc", 35, "Compelling hook, pacing, and memorable ending."),
            JudgingCriterion("Voice & Imagery", 35, "Evocative spoken delivery and sensory detail."),
            JudgingCriterion("Theme Integration", 30, "Creative alignment with the competition topic.")
        )
        CompetitionCategory.VOICEOVER -> listOf(
            JudgingCriterion("Character & Believability", 35, "Distinct vocal identity and emotional subtext."),
            JudgingCriterion("Diction & Clarity", 35, "Crisp articulation and controlled pacing."),
            JudgingCriterion("Audio Polish", 30, "Clean recording levels free of distortion.")
        )
    }
}
