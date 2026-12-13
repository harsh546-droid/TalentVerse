package com.example.data.submission

import com.example.data.model.Competition
import com.example.data.model.CompetitionRegistration
import com.example.data.model.CompetitionStatus
import com.example.data.model.DrawingSubmissionRequest
import com.example.data.model.DrawingSubmissionValidationErrors
import com.example.data.model.SelectedArtworkFile
import com.example.data.model.SubmissionAccessStatus
import com.example.data.model.UserSubmission
import java.util.Locale

/**
 * Pure domain validator for Drawing Competition submissions:
 * - Verifies active registration before granting access
 * - Checks competition status and submission deadline
 * - Blocks duplicate submissions for the same competition
 * - Validates JPG, JPEG, and PNG artwork file formats & file size limits
 * - Validates Artwork Title and Artwork Description fields
 */
object DrawingSubmissionValidator {

    const val MAX_ARTWORK_FILE_BYTES: Long = 15L * 1024L * 1024L // 15 MB
    const val MIN_TITLE_LENGTH: Int = 3
    const val MAX_TITLE_LENGTH: Int = 100
    const val MIN_DESCRIPTION_LENGTH: Int = 15
    const val MAX_DESCRIPTION_LENGTH: Int = 1000

    private val ALLOWED_MIME_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png"
    )

    private val ALLOWED_EXTENSIONS = setOf("jpg", "jpeg", "png")

    fun checkSubmissionAccess(
        competition: Competition,
        existingRegistration: CompetitionRegistration?,
        existingSubmissions: List<UserSubmission>,
        nowMillis: Long
    ): SubmissionAccessStatus {
        val duplicate = existingSubmissions.firstOrNull { it.competitionId == competition.id }
        if (duplicate != null) {
            return SubmissionAccessStatus.AlreadySubmitted(duplicate)
        }

        if (existingRegistration == null) {
            return SubmissionAccessStatus.NotRegistered(
                "You need a confirmed registration for ${competition.title} before you can submit artwork."
            )
        }

        if (competition.status == CompetitionStatus.UPCOMING) {
            return SubmissionAccessStatus.NotYetOpen(
                "Submissions for ${competition.title} have not opened yet. Check back on ${competition.scheduleDateLabel}."
            )
        }

        if (competition.isSubmissionDeadlinePassed(nowMillis)) {
            return SubmissionAccessStatus.DeadlinePassed(
                "The submission deadline (${competition.submissionDeadline}) has passed. New artwork entries can no longer be accepted."
            )
        }

        return SubmissionAccessStatus.Allowed(existingRegistration)
    }

    fun validateArtworkFile(artworkFile: SelectedArtworkFile?): String? {
        if (artworkFile == null || artworkFile.sourceUri.isBlank() || artworkFile.fileName.isBlank()) {
            return "Please upload an artwork image in JPG, JPEG, or PNG format."
        }

        val normalizedMime = artworkFile.mimeType?.trim()?.lowercase(Locale.US)
        val extension = artworkFile.fileName
            .substringAfterLast('.', missingDelimiterValue = "")
            .trim()
            .lowercase(Locale.US)

        val mimeAllowed = normalizedMime != null && normalizedMime in ALLOWED_MIME_TYPES
        val extAllowed = extension in ALLOWED_EXTENSIONS

        // If a MIME type is provided, it must be JPG/JPEG/PNG; if absent, rely on file extension.
        val isFormatValid = when {
            normalizedMime != null && normalizedMime.isNotBlank() -> {
                mimeAllowed && (extension.isBlank() || extAllowed)
            }
            else -> extAllowed
        }

        if (!isFormatValid) {
            return "Unsupported image format. Only JPG, JPEG, and PNG files are accepted."
        }

        if (artworkFile.fileSizeBytes <= 0L) {
            return "The selected artwork file appears to be empty or unreadable. Please choose another image."
        }

        if (artworkFile.fileSizeBytes > MAX_ARTWORK_FILE_BYTES) {
            return "Artwork file exceeds the 15 MB limit. Please upload a smaller JPG or PNG image."
        }

        return null
    }

    fun validateForm(
        artworkTitle: String,
        artworkDescription: String,
        artworkFile: SelectedArtworkFile?
    ): DrawingSubmissionValidationErrors {
        val trimmedTitle = artworkTitle.trim()
        val trimmedDesc = artworkDescription.trim()

        val titleError = when {
            trimmedTitle.isEmpty() -> "Artwork title is required."
            trimmedTitle.length < MIN_TITLE_LENGTH ->
                "Artwork title must be at least $MIN_TITLE_LENGTH characters."
            trimmedTitle.length > MAX_TITLE_LENGTH ->
                "Artwork title cannot exceed $MAX_TITLE_LENGTH characters."
            else -> null
        }

        val descriptionError = when {
            trimmedDesc.isEmpty() -> "Artwork description is required."
            trimmedDesc.length < MIN_DESCRIPTION_LENGTH ->
                "Please describe your artwork in at least $MIN_DESCRIPTION_LENGTH characters."
            trimmedDesc.length > MAX_DESCRIPTION_LENGTH ->
                "Artwork description cannot exceed $MAX_DESCRIPTION_LENGTH characters."
            else -> null
        }

        val artworkError = validateArtworkFile(artworkFile)

        return DrawingSubmissionValidationErrors(
            titleError = titleError,
            descriptionError = descriptionError,
            artworkError = artworkError
        )
    }

    fun validateRequest(request: DrawingSubmissionRequest): DrawingSubmissionValidationErrors {
        return validateForm(
            artworkTitle = request.artworkTitle,
            artworkDescription = request.artworkDescription,
            artworkFile = request.artworkFile
        )
    }

    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
