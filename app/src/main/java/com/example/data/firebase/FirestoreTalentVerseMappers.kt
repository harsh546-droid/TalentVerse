package com.example.data.firebase

import com.example.data.auth.AuthenticatedUser
import com.example.data.auth.FirestoreUserProfile
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionRegistration
import com.example.data.model.CompetitionSpec
import com.example.data.model.CompetitionStatus
import com.example.data.model.CreatorProfile
import com.example.data.model.JudgingCriterion
import com.example.data.model.RegistrationStatus
import com.example.data.model.AchievementCertificate
import com.example.data.model.AdminAuditLogRecord
import com.example.data.model.SubmissionStatus
import com.example.data.model.UserSubmission
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Pure, unit-testable mappers and Firestore payload builders ensuring 1:1 field parity
 * with `firebase-blueprint.json` and `firestore.rules`.
 */
object FirestoreTalentVerseMappers {

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun toDomainCompetition(
        doc: FirestoreCompetitionDocument,
        nowMillis: Long = System.currentTimeMillis()
    ): Competition {
        val category = doc.resolvedCategory()
        val status = doc.resolvedStatus()
        val bannerPresetCategory = CompetitionCategory.entries
            .firstOrNull { it.name == doc.bannerPreset }
            ?: category
        val totalSlots = doc.totalSlots.toInt().coerceAtLeast(1)
        val availableSlots = doc.availableSlots.toInt().coerceIn(0, totalSlots)
        val regMillis = doc.registrationDeadlineAt?.toDate()?.time
        val subMillis = doc.submissionDeadlineAt?.toDate()?.time
        val createdMillis = doc.createdAt?.toDate()?.time ?: 0L
        val recognition = doc.recognitionHighlight.ifBlank {
            "Official Digital Certificate & Winners Gallery Spotlight"
        }
        val recognitionList = doc.recognitionHighlights.ifEmpty {
            listOf(
                recognition,
                "Verified Digital Achievement Certificate on your Creator Profile",
                "Community showcase in the TalentVerse Winners Gallery"
            )
        }

        return Competition(
            id = doc.id,
            title = doc.title,
            subtitle = doc.subtitle.ifBlank { "${category.title} • ${doc.topic}" },
            category = category,
            description = doc.description,
            topic = doc.topic,
            totalSlots = totalSlots,
            availableSlots = availableSlots,
            registrationDeadline = doc.registrationDeadline,
            submissionDeadline = doc.submissionDeadline,
            registrationDeadlineEpochMillis = regMillis,
            submissionDeadlineEpochMillis = subMillis,
            rules = doc.rules,
            eligibility = doc.eligibility.ifEmpty {
                listOf("Open to independent creators aged 14+ worldwide — 100% free entry.")
            },
            recognitionHighlight = recognition,
            recognitionHighlights = recognitionList,
            status = status,
            bannerImage = bannerPresetCategory.defaultBannerRes,
            bannerImageUrl = doc.bannerImageUrl?.takeIf { it.isNotBlank() },
            isFeatured = doc.featured,
            isPublished = doc.published,
            createdAtEpochMillis = createdMillis,
            hostName = doc.hostName.ifBlank { "TalentVerse Curatorial Board" },
            deadlineLabel = buildDeadlineLabel(status, subMillis, nowMillis),
            scheduleDateLabel = if (doc.submissionDeadline.isNotBlank()) {
                "Closes ${doc.submissionDeadline.substringBefore("•").trim()}"
            } else {
                "Schedule TBA"
            },
            specs = defaultSpecsFor(category),
            judgingCriteria = defaultCriteriaFor(category),
            tags = doc.tags.ifEmpty { listOf(category.shortTitle, "Free Entry", "Certificates") }
        )
    }

    fun toCompetitionCreatePayload(
        competition: Competition,
        adminUid: String
    ): Map<String, Any> {
        return buildCompetitionBaseMap(competition, adminUid, isCreate = true)
    }

    fun toCompetitionUpdatePayload(
        competition: Competition,
        originalCreatedBy: String,
        originalCreatedAt: Timestamp?
    ): Map<String, Any> {
        val base = buildCompetitionBaseMap(competition, originalCreatedBy, isCreate = false).toMutableMap()
        if (originalCreatedAt != null) {
            base["createdAt"] = originalCreatedAt
        }
        return base
    }

    private fun buildCompetitionBaseMap(
        competition: Competition,
        createdByUid: String,
        isCreate: Boolean
    ): Map<String, Any> {
        val bannerPreset = CompetitionCategory.entries
            .firstOrNull { it.defaultBannerRes == competition.bannerImage }
            ?.name
            ?: competition.category.name
        val safeHttpsBanner = competition.bannerImageUrl
            ?.trim()
            ?.takeIf { it.startsWith("https://") && it.length in 8..1024 }
        val safeTitle = competition.title.trim().ifBlank { "TalentVerse Competition" }.take(120)
        val safeSubtitle = competition.subtitle.trim().take(180)
        val safeDescription = competition.description.trim().let { raw ->
            if (raw.length < 10) raw.padEnd(10, '.') else raw.take(3000)
        }
        val safeTopic = competition.topic.trim().let { raw ->
            if (raw.length < 2) "Creative Theme" else raw.take(200)
        }
        val safeTotal = competition.totalSlots.coerceIn(1, 100_000)
        val safeAvailable = competition.availableSlots.coerceIn(0, safeTotal)
        val safeRegDeadline = competition.registrationDeadline.trim().ifBlank { "TBA" }.take(80)
        val safeSubDeadline = competition.submissionDeadline.trim().ifBlank { "TBA" }.take(80)
        val safeHost = competition.hostName.trim().let { raw ->
            if (raw.length < 2) "TalentVerse Curators" else raw.take(120)
        }

        return buildMap<String, Any?> {
            put("title", safeTitle)
            put("subtitle", safeSubtitle)
            put("category", competition.category.name)
            put("description", safeDescription)
            put("topic", safeTopic)
            put("totalSlots", safeTotal)
            put("availableSlots", safeAvailable)
            put("registrationDeadline", safeRegDeadline)
            put("submissionDeadline", safeSubDeadline)
            competition.registrationDeadlineEpochMillis?.takeIf { it > 0L }?.let { millis ->
                put("registrationDeadlineAt", Timestamp(Date(millis)))
            }
            competition.submissionDeadlineEpochMillis?.takeIf { it > 0L }?.let { millis ->
                put("submissionDeadlineAt", Timestamp(Date(millis)))
            }
            put("rules", competition.rules.map { it.trim() }.filter { it.isNotBlank() }.take(25))
            put("eligibility", competition.eligibility.map { it.trim() }.filter { it.isNotBlank() }.take(15))
            put("recognitionHighlight", competition.recognitionHighlight.trim().take(200))
            put(
                "recognitionHighlights",
                competition.recognitionHighlights.map { it.trim() }.filter { it.isNotBlank() }.take(10)
            )
            put("status", competition.status.name)
            put("bannerPreset", bannerPreset)
            if (safeHttpsBanner != null) {
                put("bannerImageUrl", safeHttpsBanner)
            }
            put("featured", competition.isFeatured)
            put("published", competition.isPublished)
            put("hostName", safeHost)
            put("tags", competition.tags.map { it.trim() }.filter { it.isNotBlank() }.take(10))
            put("createdBy", createdByUid)
            if (isCreate) {
                put("createdAt", FieldValue.serverTimestamp())
            }
            put("updatedAt", FieldValue.serverTimestamp())
        }.filterValues { it != null }.mapValues { it.value!! }
    }

    fun toDomainRegistration(doc: FirestoreRegistrationDocument): CompetitionRegistration {
        val createdMillis = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val dateLabel = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(createdMillis))
        val category = CompetitionCategory.entries
            .firstOrNull { it.name == doc.competitionCategory }
            ?: CompetitionCategory.DRAWING
        val status = when (doc.status) {
            "CONFIRMED" -> RegistrationStatus.CONFIRMED
            "UNDER_EVALUATION" -> RegistrationStatus.UNDER_EVALUATION
            "COMPLETED" -> RegistrationStatus.COMPLETED
            else -> RegistrationStatus.CONFIRMED
        }

        return CompetitionRegistration(
            registrationId = doc.id.ifBlank {
                TalentVerseFirestoreCollections.deterministicRegistrationId(doc.competitionId, doc.userId)
            },
            competitionId = doc.competitionId,
            competitionName = doc.competitionName,
            competitionCategory = category,
            competitionTopic = doc.competitionTopic,
            participantName = doc.participantName,
            emailAddress = doc.emailAddress,
            phoneNumber = doc.phoneNumber,
            registrationDateLabel = dateLabel,
            registeredAtEpochMillis = createdMillis,
            submissionDeadline = doc.submissionDeadline,
            status = status,
            rulesAccepted = doc.rulesAccepted
        )
    }

    fun toRegistrationCreatePayload(
        uid: String,
        competition: Competition,
        participantName: String,
        emailAddress: String,
        phoneNumber: String,
        rulesAccepted: Boolean
    ): Map<String, Any> {
        return mapOf(
            "userId" to uid,
            "competitionId" to competition.id,
            "competitionName" to competition.title.trim().ifBlank { "TalentVerse Competition" }.take(120),
            "competitionCategory" to competition.category.name,
            "competitionTopic" to competition.topic.trim().ifBlank { "Creative Theme" }.take(200),
            "participantName" to participantName.trim().take(80),
            "emailAddress" to emailAddress.trim().take(254),
            "phoneNumber" to phoneNumber.trim().take(32),
            "submissionDeadline" to competition.submissionDeadline.trim().ifBlank { "TBA" }.take(80),
            "status" to "CONFIRMED",
            "rulesAccepted" to rulesAccepted,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun mergeProfileWithCloudAccount(
        local: CreatorProfile,
        authUser: AuthenticatedUser?,
        cloud: FirestoreUserProfile?
    ): CreatorProfile {
        if (authUser == null && cloud == null) return local
        val resolvedName = cloud?.displayName?.takeIf { it.isNotBlank() }
            ?: authUser?.displayName?.takeIf { it.isNotBlank() }
            ?: local.displayName
        val resolvedHandle = cloud?.handle?.takeIf { it.isNotBlank() } ?: local.handle
        val resolvedBio = cloud?.bio?.takeIf { it.isNotBlank() } ?: local.bio
        val resolvedCity = cloud?.city?.takeIf { it.isNotBlank() } ?: local.city
        val resolvedDiscipline = cloud?.resolvedDiscipline() ?: local.primaryDiscipline
        val resolvedTagline = cloud?.profileBannerTagline?.takeIf { it.isNotBlank() }
            ?: local.profileBannerTagline
        val resolvedInterests = cloud?.creativeInterests?.takeIf { it.isNotEmpty() }
            ?: local.creativeInterests
        val resolvedAvatar = cloud?.photoUrl?.takeIf { it.isNotBlank() }
            ?: local.avatarUri
            ?: authUser?.photoUrl?.takeIf { it.isNotBlank() }

        return local.copy(
            displayName = resolvedName,
            handle = resolvedHandle,
            bio = resolvedBio,
            city = resolvedCity,
            primaryDiscipline = resolvedDiscipline,
            profileBannerTagline = resolvedTagline,
            creativeInterests = resolvedInterests,
            avatarUri = resolvedAvatar
        )
    }

    // =========================================================================
    // Phase 5: Submissions, Certificates & Admin Audit Log Mappers
    // =========================================================================

    fun toDomainSubmission(doc: FirestoreSubmissionDocument): UserSubmission {
        val createdMillis = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val submittedAtLabel = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).format(Date(createdMillis))
        val reviewedAtLabel = doc.reviewedAt?.toDate()?.let { date ->
            SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).format(date)
        }
        val category = CompetitionCategory.entries
            .firstOrNull { it.name == doc.category }
            ?: CompetitionCategory.DRAWING
        val status = doc.resolvedStatus()
        val resolvedId = doc.id.ifBlank {
            TalentVerseFirestoreCollections.deterministicSubmissionId(doc.competitionId, doc.userId)
        }
        return UserSubmission(
            id = resolvedId,
            submissionId = resolvedId,
            competitionId = doc.competitionId,
            competitionTitle = doc.competitionTitle,
            competitionTopic = doc.competitionTopic,
            category = category,
            entryTitle = doc.entryTitle,
            creatorNotes = doc.creatorNotes,
            storyText = "",
            attachmentName = doc.attachmentName.takeIf { it.isNotBlank() },
            attachmentUri = doc.mediaUrl.takeIf { it.isNotBlank() },
            localFilePath = null,
            mimeType = doc.mimeType.takeIf { it.isNotBlank() },
            fileSizeBytes = doc.fileSizeBytes.coerceAtLeast(0L),
            durationMillis = doc.durationMillis,
            submittedAtLabel = submittedAtLabel,
            submittedAtEpochMillis = createdMillis,
            status = status,
            statusLabel = status.label,
            rejectionReason = doc.rejectionReason?.takeIf { it.isNotBlank() },
            reviewedAtLabel = reviewedAtLabel,
            userId = doc.userId.takeIf { it.isNotBlank() },
            storagePath = doc.storagePath?.takeIf { it.isNotBlank() },
            reviewFeedback = doc.reviewFeedback?.takeIf { it.isNotBlank() }
        )
    }

    fun toSubmissionCreatePayload(
        uid: String,
        competition: Competition,
        registrationId: String,
        entryTitle: String,
        creatorNotes: String,
        uploadedMedia: UploadedMediaReference,
        durationMillis: Long? = null
    ): Map<String, Any> {
        val safeTitle = entryTitle.trim().let { raw ->
            if (raw.length < 2) raw.padEnd(2, '_') else raw.take(120)
        }
        val safeNotes = creatorNotes.trim().take(2000)
        val safeAttachment = uploadedMedia.sanitizedFileName.trim().ifBlank { "entry" }.take(255)
        val maxBytes = if (competition.category == CompetitionCategory.DRAWING) 15_728_640L else 26_214_400L
        val safeFileSize = uploadedMedia.fileSizeBytes.coerceIn(1L, maxBytes)
        val safeDuration = durationMillis?.takeIf { it in 1L..1_800_000L }

        return buildMap<String, Any?> {
            put("userId", uid)
            put("competitionId", competition.id)
            put("registrationId", registrationId)
            put("competitionTitle", competition.title.trim().ifBlank { "TalentVerse Competition" }.take(120))
            put("competitionTopic", competition.topic.trim().ifBlank { "Creative Theme" }.take(200))
            put("category", competition.category.name)
            put("entryTitle", safeTitle)
            put("creatorNotes", safeNotes)
            put("attachmentName", safeAttachment)
            put("mediaUrl", uploadedMedia.downloadUrl.trim().take(1024))
            put("storagePath", uploadedMedia.storagePath.trim().take(512))
            put("mimeType", uploadedMedia.mimeType.trim())
            put("fileSizeBytes", safeFileSize)
            if (safeDuration != null) {
                put("durationMillis", safeDuration)
            }
            put("status", SubmissionStatus.PENDING_REVIEW.name)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }.filterValues { it != null }.mapValues { it.value!! }
    }

    fun toSubmissionReviewUpdatePayload(
        adminUid: String,
        newStatus: SubmissionStatus,
        rejectionReason: String? = null,
        reviewFeedback: String? = null
    ): Map<String, Any> {
        val firestoreStatus = when (newStatus) {
            SubmissionStatus.APPROVED -> "APPROVED"
            SubmissionStatus.REJECTED -> "REJECTED"
            else -> "PENDING_REVIEW"
        }
        val cleanRejection = rejectionReason?.trim()?.take(500)?.takeIf { it.isNotBlank() }
        val cleanFeedback = reviewFeedback?.trim()?.take(500)?.takeIf { it.isNotBlank() }

        return buildMap {
            put("status", firestoreStatus)
            put("reviewedBy", adminUid)
            put("reviewedAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
            if (firestoreStatus == "REJECTED" && cleanRejection != null) {
                put("rejectionReason", cleanRejection)
            } else {
                put("rejectionReason", FieldValue.delete())
            }
            if (cleanFeedback != null) {
                put("reviewFeedback", cleanFeedback)
            } else {
                put("reviewFeedback", FieldValue.delete())
            }
        }
    }

    fun toDomainCertificate(doc: FirestoreCertificateDocument): AchievementCertificate {
        val issuedMillis = (doc.issuedAt ?: doc.createdAt)?.toDate()?.time ?: System.currentTimeMillis()
        val issuedDateLabel = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(issuedMillis))
        val resolvedId = doc.id.ifBlank {
            TalentVerseFirestoreCollections.deterministicCertificateId(doc.competitionId, doc.userId)
        }
        return AchievementCertificate(
            id = resolvedId,
            title = doc.title.ifBlank { "Certificate of Achievement" },
            competitionTitle = doc.competitionTitle,
            category = doc.resolvedCategory(),
            issuedDateLabel = issuedDateLabel,
            badgeLabel = doc.badgeLabel.ifBlank { "Verified Achievement" },
            verificationCode = doc.verificationCode,
            userId = doc.userId.takeIf { it.isNotBlank() },
            competitionId = doc.competitionId.takeIf { it.isNotBlank() },
            submissionId = doc.submissionId?.takeIf { it.isNotBlank() },
            certificateRef = doc.certificateRef.takeIf { it.isNotBlank() },
            recipientName = doc.recipientName?.takeIf { it.isNotBlank() },
            isRevoked = doc.revoked
        )
    }

    fun toCertificateCreatePayload(
        adminUid: String,
        userId: String,
        competitionId: String,
        competitionTitle: String,
        category: CompetitionCategory,
        title: String,
        badgeLabel: String,
        verificationCode: String,
        certificateRef: String,
        submissionId: String? = null,
        recipientName: String? = null
    ): Map<String, Any> {
        val safeTitle = title.trim().let { if (it.length < 2) "Certificate of Recognition" else it.take(140) }
        val safeCompTitle = competitionTitle.trim().ifBlank { "TalentVerse Competition" }.take(140)
        val safeBadge = badgeLabel.trim().let { if (it.length < 2) "Verified Entry" else it.take(60) }
        val safeCode = verificationCode
            .trim()
            .uppercase(Locale.US)
            .replace(Regex("[^A-Z0-9\\-]"), "")
            .let { if (it.length < 4) generateCertificateVerificationCode(competitionId, userId) else it.take(64) }
        val safeRef = certificateRef.trim().take(1024).let { raw ->
            if (raw.startsWith("https://") || raw.startsWith("certificates/") || raw.startsWith("firestore://")) {
                raw
            } else {
                defaultCertificateRef(userId, TalentVerseFirestoreCollections.deterministicCertificateId(competitionId, userId))
            }
        }
        return buildMap<String, Any?> {
            put("userId", userId)
            put("competitionId", competitionId)
            submissionId?.trim()?.takeIf { it.isNotBlank() }?.let { put("submissionId", it) }
            recipientName?.trim()?.takeIf { it.isNotBlank() }?.let { put("recipientName", it.take(80)) }
            put("title", safeTitle)
            put("competitionTitle", safeCompTitle)
            put("category", category.name)
            put("badgeLabel", safeBadge)
            put("verificationCode", safeCode)
            put("certificateRef", safeRef)
            put("issuedBy", adminUid)
            put("revoked", false)
            put("issuedAt", FieldValue.serverTimestamp())
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
        }.filterValues { it != null }.mapValues { it.value!! }
    }

    fun toCertificateRevokeUpdatePayload(revoked: Boolean): Map<String, Any> = mapOf(
        "revoked" to revoked,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toDomainAuditLog(doc: FirestoreAdminAuditLogDocument): AdminAuditLogRecord {
        val createdMillis = doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val timestampLabel = SimpleDateFormat("MMM d • h:mm a", Locale.US).format(Date(createdMillis))
        return AdminAuditLogRecord(
            id = doc.id,
            adminUid = doc.adminUid,
            actionType = doc.actionType,
            targetCollection = doc.targetCollection,
            targetDocumentId = doc.targetDocumentId,
            targetUserId = doc.targetUserId?.takeIf { it.isNotBlank() },
            summary = doc.summary,
            timestampLabel = timestampLabel,
            createdAtEpochMillis = createdMillis
        )
    }

    fun toAdminAuditLogCreatePayload(
        adminUid: String,
        actionType: String,
        targetCollection: String,
        targetDocumentId: String,
        summary: String,
        targetUserId: String? = null
    ): Map<String, Any> {
        val safeSummary = summary.trim().let { raw ->
            if (raw.length < 3) "$actionType on $targetDocumentId" else raw.take(400)
        }
        return buildMap<String, Any?> {
            put("adminUid", adminUid)
            put("actionType", actionType)
            put("targetCollection", targetCollection)
            put("targetDocumentId", targetDocumentId)
            targetUserId?.trim()?.takeIf { it.isNotBlank() }?.let { put("targetUserId", it) }
            put("summary", safeSummary)
            put("createdAt", FieldValue.serverTimestamp())
        }.filterValues { it != null }.mapValues { it.value!! }
    }

    fun generateCertificateVerificationCode(
        competitionId: String,
        userId: String
    ): String {
        val seed = "${competitionId}_${userId}_${UUID.randomUUID()}"
            .replace(Regex("[^A-Za-z0-9]"), "")
            .uppercase(Locale.US)
        val suffix = seed.takeLast(8).padStart(8, 'X')
        return "TV-CERT-2026-$suffix"
    }

    fun defaultCertificateRef(userId: String, certificateId: String): String =
        "certificates/$userId/$certificateId/certificate.pdf"

    private fun buildDeadlineLabel(
        status: CompetitionStatus,
        submissionEpochMillis: Long?,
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
            if (submissionEpochMillis == null) {
                "Open now"
            } else {
                val daysLeft = ((submissionEpochMillis - nowMillis) / DAY_MS).coerceAtLeast(1L)
                if (daysLeft == 1L) "1 day left" else "$daysLeft days left"
            }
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
