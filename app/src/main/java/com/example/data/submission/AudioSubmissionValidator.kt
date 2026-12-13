package com.example.data.submission

import com.example.data.model.AudioSubmissionRequest
import com.example.data.model.AudioSubmissionValidationErrors
import com.example.data.model.Competition
import com.example.data.model.CompetitionRegistration
import com.example.data.model.SelectedAudioFile
import com.example.data.model.SubmissionAccessStatus
import com.example.data.model.UserSubmission
import java.util.Locale

/**
 * Pure domain validator for Singing, Storytelling, and Voiceover audio-only submissions:
 * - Reuses strict registration, competition status, deadline, and duplicate checks
 * - Accepts MP3 and WAV audio files exclusively
 * - Rejects MP4, MOV, and all video or non-MP3/WAV formats with clear error messages
 * - Validates Entry Title and Description fields
 */
object AudioSubmissionValidator {

    const val MAX_AUDIO_FILE_BYTES: Long = 25L * 1024L * 1024L // 25 MB
    const val MIN_TITLE_LENGTH: Int = 3
    const val MAX_TITLE_LENGTH: Int = 100
    const val MIN_DESCRIPTION_LENGTH: Int = 15
    const val MAX_DESCRIPTION_LENGTH: Int = 1000

    val PICKER_MIME_TYPES: Array<String> = arrayOf(
        "audio/mpeg",
        "audio/mp3",
        "audio/wav",
        "audio/x-wav",
        "audio/wave",
        "audio/vnd.wave"
    )

    private val ALLOWED_MIME_TYPES = setOf(
        "audio/mpeg",
        "audio/mp3",
        "audio/wav",
        "audio/x-wav",
        "audio/wave",
        "audio/vnd.wave"
    )

    private val ALLOWED_EXTENSIONS = setOf("mp3", "wav")

    private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "m4v", "avi", "mkv", "webm", "3gp", "wmv")

    fun checkSubmissionAccess(
        competition: Competition,
        existingRegistration: CompetitionRegistration?,
        existingSubmissions: List<UserSubmission>,
        nowMillis: Long
    ): SubmissionAccessStatus {
        return DrawingSubmissionValidator.checkSubmissionAccess(
            competition = competition,
            existingRegistration = existingRegistration,
            existingSubmissions = existingSubmissions,
            nowMillis = nowMillis
        )
    }

    fun validateAudioFile(audioFile: SelectedAudioFile?): String? {
        if (audioFile == null || audioFile.sourceUri.isBlank() || audioFile.fileName.isBlank()) {
            return "Please upload an audio file in MP3 or WAV format."
        }

        val normalizedMime = audioFile.mimeType?.trim()?.lowercase(Locale.US)
        val extension = audioFile.fileName
            .substringAfterLast('.', missingDelimiterValue = "")
            .trim()
            .lowercase(Locale.US)

        val isVideoFile = (normalizedMime != null && normalizedMime.startsWith("video/")) ||
            extension in VIDEO_EXTENSIONS
        if (isVideoFile) {
            return "Video files (MP4, MOV, etc.) are not supported. Please upload an MP3 or WAV audio file."
        }

        val mimeAllowed = normalizedMime != null && normalizedMime in ALLOWED_MIME_TYPES
        val extAllowed = extension in ALLOWED_EXTENSIONS

        val isFormatValid = when {
            normalizedMime != null && normalizedMime.isNotBlank() -> {
                mimeAllowed && (extension.isBlank() || extAllowed)
            }
            else -> extAllowed
        }

        if (!isFormatValid) {
            return "Unsupported audio format. Only MP3 and WAV files are accepted."
        }

        if (audioFile.fileSizeBytes <= 0L) {
            return "The selected audio file appears to be empty or unreadable. Please choose another MP3 or WAV file."
        }

        if (audioFile.fileSizeBytes > MAX_AUDIO_FILE_BYTES) {
            return "Audio file exceeds the 25 MB limit. Please upload a smaller MP3 or WAV file."
        }

        return null
    }

    fun validateForm(
        title: String,
        description: String,
        audioFile: SelectedAudioFile?
    ): AudioSubmissionValidationErrors {
        val trimmedTitle = title.trim()
        val trimmedDesc = description.trim()

        val titleError = when {
            trimmedTitle.isEmpty() -> "Submission title is required."
            trimmedTitle.length < MIN_TITLE_LENGTH ->
                "Title must be at least $MIN_TITLE_LENGTH characters."
            trimmedTitle.length > MAX_TITLE_LENGTH ->
                "Title cannot exceed $MAX_TITLE_LENGTH characters."
            else -> null
        }

        val descriptionError = when {
            trimmedDesc.isEmpty() -> "Description is required."
            trimmedDesc.length < MIN_DESCRIPTION_LENGTH ->
                "Please describe your recording in at least $MIN_DESCRIPTION_LENGTH characters."
            trimmedDesc.length > MAX_DESCRIPTION_LENGTH ->
                "Description cannot exceed $MAX_DESCRIPTION_LENGTH characters."
            else -> null
        }

        val audioError = validateAudioFile(audioFile)

        return AudioSubmissionValidationErrors(
            titleError = titleError,
            descriptionError = descriptionError,
            audioError = audioError
        )
    }

    fun validateRequest(request: AudioSubmissionRequest): AudioSubmissionValidationErrors {
        return validateForm(
            title = request.title,
            description = request.description,
            audioFile = request.audioFile
        )
    }

    fun formatDuration(durationMillis: Long): String {
        val totalSeconds = (durationMillis / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%d:%02d", minutes, seconds)
    }

    fun resolveFormatLabel(fileName: String, mimeType: String?): String {
        val ext = fileName.substringAfterLast('.', missingDelimiterValue = "").lowercase(Locale.US)
        return when {
            ext == "wav" || mimeType?.contains("wav", ignoreCase = true) == true -> "WAV"
            ext == "mp3" || mimeType?.contains("mpeg", ignoreCase = true) == true || mimeType?.contains("mp3", ignoreCase = true) == true -> "MP3"
            else -> "AUDIO"
        }
    }
}
