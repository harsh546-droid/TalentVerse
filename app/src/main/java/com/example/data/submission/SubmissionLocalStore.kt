package com.example.data.submission

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.example.data.model.CompetitionCategory
import com.example.data.model.SubmissionStatus
import com.example.data.model.UserSubmission
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.util.Locale

data class PersistedArtworkFile(
    val localFilePath: String,
    val localFileUri: String,
    val fileName: String,
    val fileSizeBytes: Long
)

/**
 * Local persistent storage abstraction for user submissions and uploaded artwork files.
 * Saves uploaded images into app-private persistent storage and metadata into local preferences,
 * structured for a seamless future switch to Firebase Storage and Firebase Firestore.
 */
interface SubmissionLocalStore {
    fun loadSubmissions(): List<UserSubmission>?
    fun saveSubmissions(submissions: List<UserSubmission>)
    fun persistArtworkFile(
        sourceUri: String,
        originalFileName: String,
        submissionId: String
    ): Result<PersistedArtworkFile>
    fun persistAudioFile(
        sourceUri: String,
        originalFileName: String,
        submissionId: String
    ): Result<PersistedArtworkFile>
    fun clear()
}

class InMemorySubmissionStore(
    private var stored: List<UserSubmission>? = null
) : SubmissionLocalStore {
    override fun loadSubmissions(): List<UserSubmission>? = stored

    override fun saveSubmissions(submissions: List<UserSubmission>) {
        stored = submissions
    }

    override fun persistArtworkFile(
        sourceUri: String,
        originalFileName: String,
        submissionId: String
    ): Result<PersistedArtworkFile> {
        if (sourceUri.isBlank()) {
            return Result.failure(IllegalArgumentException("Artwork URI is empty"))
        }
        return Result.success(
            PersistedArtworkFile(
                localFilePath = sourceUri,
                localFileUri = sourceUri,
                fileName = originalFileName,
                fileSizeBytes = 256_000L
            )
        )
    }

    override fun persistAudioFile(
        sourceUri: String,
        originalFileName: String,
        submissionId: String
    ): Result<PersistedArtworkFile> {
        if (sourceUri.isBlank()) {
            return Result.failure(IllegalArgumentException("Audio URI is empty"))
        }
        return Result.success(
            PersistedArtworkFile(
                localFilePath = sourceUri,
                localFileUri = sourceUri,
                fileName = originalFileName,
                fileSizeBytes = 1_024_000L
            )
        )
    }

    override fun clear() {
        stored = null
    }
}

class LocalFileSubmissionStore(
    context: Context,
    userId: String? = null
) : SubmissionLocalStore {

    private val appContext = context.applicationContext
    private val safeUid = userId?.replace(Regex("[^A-Za-z0-9_-]"), "_")?.takeIf { it.isNotBlank() }
    private val prefs: SharedPreferences = appContext.getSharedPreferences(
        if (safeUid != null) "${PREFS_NAME}_$safeUid" else PREFS_NAME,
        Context.MODE_PRIVATE
    )
    private val artworkDir: File = File(
        appContext.filesDir,
        if (safeUid != null) "${ARTWORK_DIR_NAME}_$safeUid" else ARTWORK_DIR_NAME
    )

    override fun loadSubmissions(): List<UserSubmission>? {
        val raw = prefs.getString(KEY_SUBMISSIONS_JSON, null) ?: return null
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val category = CompetitionCategory.entries.firstOrNull {
                        it.name == obj.optString("category")
                    } ?: CompetitionCategory.DRAWING
                    val status = SubmissionStatus.entries.firstOrNull {
                        it.name == obj.optString("status")
                    } ?: SubmissionStatus.PENDING_REVIEW
                    val id = obj.getString("id")
                    val submissionId = obj.optString("submissionId").ifBlank { id }
                    val duration = obj.optLong("durationMillis", -1L).takeIf { it >= 0L }
                    add(
                        UserSubmission(
                            id = id,
                            submissionId = submissionId,
                            competitionId = obj.getString("competitionId"),
                            competitionTitle = obj.getString("competitionTitle"),
                            competitionTopic = obj.optString("competitionTopic", ""),
                            category = category,
                            entryTitle = obj.getString("entryTitle"),
                            creatorNotes = obj.optString("creatorNotes", ""),
                            storyText = obj.optString("storyText", ""),
                            attachmentName = obj.optString("attachmentName").ifBlank { null },
                            attachmentUri = obj.optString("attachmentUri").ifBlank { null },
                            localFilePath = obj.optString("localFilePath").ifBlank { null },
                            mimeType = obj.optString("mimeType").ifBlank { null },
                            fileSizeBytes = obj.optLong("fileSizeBytes", 0L),
                            durationMillis = duration,
                            submittedAtLabel = obj.optString("submittedAtLabel", "Just now"),
                            submittedAtEpochMillis = obj.optLong("submittedAtEpochMillis", 0L),
                            status = status,
                            statusLabel = obj.optString("statusLabel").ifBlank { status.label },
                            rejectionReason = obj.optString("rejectionReason").ifBlank { null },
                            reviewedAtLabel = obj.optString("reviewedAtLabel").ifBlank { null }
                        )
                    )
                }
            }
        }.getOrNull()
    }

    override fun saveSubmissions(submissions: List<UserSubmission>) {
        val array = JSONArray()
        submissions.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("submissionId", item.submissionId)
                put("competitionId", item.competitionId)
                put("competitionTitle", item.competitionTitle)
                put("competitionTopic", item.competitionTopic)
                put("category", item.category.name)
                put("entryTitle", item.entryTitle)
                put("creatorNotes", item.creatorNotes)
                put("storyText", item.storyText)
                put("attachmentName", item.attachmentName.orEmpty())
                put("attachmentUri", item.attachmentUri.orEmpty())
                put("localFilePath", item.localFilePath.orEmpty())
                put("mimeType", item.mimeType.orEmpty())
                put("fileSizeBytes", item.fileSizeBytes)
                put("durationMillis", item.durationMillis ?: -1L)
                put("submittedAtLabel", item.submittedAtLabel)
                put("submittedAtEpochMillis", item.submittedAtEpochMillis)
                put("status", item.status.name)
                put("statusLabel", item.statusLabel)
                put("rejectionReason", item.rejectionReason.orEmpty())
                put("reviewedAtLabel", item.reviewedAtLabel.orEmpty())
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_SUBMISSIONS_JSON, array.toString()).apply()
    }

    override fun persistArtworkFile(
        sourceUri: String,
        originalFileName: String,
        submissionId: String
    ): Result<PersistedArtworkFile> {
        return persistMediaFile(
            sourceUri = sourceUri,
            originalFileName = originalFileName,
            submissionId = submissionId,
            allowedExtensions = setOf("jpg", "jpeg", "png"),
            defaultExtension = "png"
        )
    }

    override fun persistAudioFile(
        sourceUri: String,
        originalFileName: String,
        submissionId: String
    ): Result<PersistedArtworkFile> {
        return persistMediaFile(
            sourceUri = sourceUri,
            originalFileName = originalFileName,
            submissionId = submissionId,
            allowedExtensions = setOf("mp3", "wav"),
            defaultExtension = "mp3"
        )
    }

    private fun persistMediaFile(
        sourceUri: String,
        originalFileName: String,
        submissionId: String,
        allowedExtensions: Set<String>,
        defaultExtension: String
    ): Result<PersistedArtworkFile> = runCatching {
        if (!artworkDir.exists()) {
            artworkDir.mkdirs()
        }
        val extension = originalFileName
            .substringAfterLast('.', missingDelimiterValue = defaultExtension)
            .lowercase(Locale.US)
            .let { if (it in allowedExtensions) it else defaultExtension }

        val safeId = submissionId.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val destFile = File(artworkDir, "${safeId}.$extension")

        val parsedUri = Uri.parse(sourceUri)
        val inputStream: InputStream = when (parsedUri.scheme?.lowercase(Locale.US)) {
            "file" -> {
                val srcFile = File(parsedUri.path ?: error("Invalid file URI path"))
                FileInputStream(srcFile)
            }
            null, "" -> {
                val srcFile = File(sourceUri)
                FileInputStream(srcFile)
            }
            else -> {
                appContext.contentResolver.openInputStream(parsedUri)
                    ?: error("Unable to open selected file stream.")
            }
        }

        val copiedBytes = inputStream.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }

        if (copiedBytes <= 0L) {
            destFile.delete()
            error("Selected file could not be saved because it was empty.")
        }

        PersistedArtworkFile(
            localFilePath = destFile.absolutePath,
            localFileUri = Uri.fromFile(destFile).toString(),
            fileName = originalFileName,
            fileSizeBytes = copiedBytes
        )
    }

    override fun clear() {
        prefs.edit().remove(KEY_SUBMISSIONS_JSON).apply()
        if (artworkDir.exists()) {
            artworkDir.listFiles()?.forEach { it.delete() }
        }
    }

    companion object {
        private const val PREFS_NAME = "talentverse_local_store"
        private const val KEY_SUBMISSIONS_JSON = "submissions_json_v1"
        private const val ARTWORK_DIR_NAME = "talentverse_submissions"
    }
}
