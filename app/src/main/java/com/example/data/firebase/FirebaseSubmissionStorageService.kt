package com.example.data.firebase

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.data.model.CompetitionCategory
import com.example.data.model.SelectedArtworkFile
import com.example.data.model.SelectedAudioFile
import com.example.data.submission.AudioSubmissionValidator
import com.example.data.submission.DrawingSubmissionValidator
import com.google.firebase.Firebase
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.UploadTask
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Real-time upload lifecycle state exposed to Drawing & Audio submission screens
 * so creators can track progress, cancel active transfers, or retry on failure.
 */
sealed interface SubmissionUploadState {
    data object Idle : SubmissionUploadState

    data class Uploading(
        val fileName: String,
        val progressFraction: Float,
        val bytesTransferred: Long,
        val totalBytes: Long
    ) : SubmissionUploadState {
        val percentInt: Int
            get() = (progressFraction.coerceIn(0f, 1f) * 100f).toInt()
    }

    data class Completed(
        val storagePath: String,
        val downloadUrl: String,
        val fileName: String,
        val mimeType: String,
        val fileSizeBytes: Long
    ) : SubmissionUploadState

    data class Cancelled(
        val message: String = "Upload cancelled. You can retry whenever you are ready."
    ) : SubmissionUploadState

    data class Failed(
        val message: String,
        val retryable: Boolean = true
    ) : SubmissionUploadState
}

data class UploadedMediaReference(
    val storagePath: String,
    val downloadUrl: String,
    val sanitizedFileName: String,
    val mimeType: String,
    val fileSizeBytes: Long
)

sealed interface SubmissionMediaUploadResult {
    data class Success(val reference: UploadedMediaReference) : SubmissionMediaUploadResult
    data class ValidationError(val message: String) : SubmissionMediaUploadResult
    data class Cancelled(val message: String) : SubmissionMediaUploadResult
    data class Failure(val message: String, val retryable: Boolean = true) : SubmissionMediaUploadResult
}

/**
 * Abstraction for creative submission media upload so business logic, validation,
 * cancellation, and retry flows can be unit-tested cleanly on the JVM.
 */
interface SubmissionMediaUploader {
    val uploadState: StateFlow<SubmissionUploadState>

    suspend fun uploadSubmissionMedia(
        userId: String,
        competitionId: String,
        submissionId: String,
        category: CompetitionCategory,
        sourceUri: String,
        originalFileName: String,
        mimeType: String?,
        fileSizeBytes: Long
    ): SubmissionMediaUploadResult

    fun cancelActiveUpload(): Boolean

    fun resetState()
}

/**
 * Firebase Storage uploader organizing private creative submissions under:
 * `submissions/{userId}/{competitionId}/{submissionId}/{sanitizedFileName}`.
 *
 * Security & validation invariants:
 * - Enforces category-specific MIME and file size checks BEFORE opening any upload task:
 *   - Drawing & Painting: JPG, JPEG, PNG up to 15 MB.
 *   - Singing, Storytelling, Voiceover: MP3, WAV only up to 25 MB.
 * - Tracks live byte progress via [uploadState], supports user-triggered cancellation
 *   via [cancelActiveUpload], and cancels cleanly on coroutine cancellation.
 * - Never makes private submission folders publicly readable (governed by `storage.rules`).
 */
class FirebaseSubmissionStorageService(
    private val context: Context,
    private val storage: FirebaseStorage = Firebase.storage
) : SubmissionMediaUploader {

    private val _uploadState = MutableStateFlow<SubmissionUploadState>(SubmissionUploadState.Idle)
    override val uploadState: StateFlow<SubmissionUploadState> = _uploadState.asStateFlow()

    private val activeTaskRef = AtomicReference<UploadTask?>(null)

    override suspend fun uploadSubmissionMedia(
        userId: String,
        competitionId: String,
        submissionId: String,
        category: CompetitionCategory,
        sourceUri: String,
        originalFileName: String,
        mimeType: String?,
        fileSizeBytes: Long
    ): SubmissionMediaUploadResult {
        if (userId.isBlank() || competitionId.isBlank() || submissionId.isBlank()) {
            val msg = "Missing authenticated session or competition reference for upload."
            _uploadState.value = SubmissionUploadState.Failed(msg, retryable = false)
            return SubmissionMediaUploadResult.ValidationError(msg)
        }

        val validationError = validateBeforeUpload(
            category = category,
            fileName = originalFileName,
            mimeType = mimeType,
            fileSizeBytes = fileSizeBytes
        )
        if (validationError != null) {
            _uploadState.value = SubmissionUploadState.Failed(validationError, retryable = false)
            return SubmissionMediaUploadResult.ValidationError(validationError)
        }

        val sanitizedName = sanitizeFileName(originalFileName, category)
        val normalizedMime = resolveNormalizedMimeType(category, sanitizedName, mimeType)
        val storagePath = buildStoragePath(
            userId = userId,
            competitionId = competitionId,
            submissionId = submissionId,
            fileName = sanitizedName
        )

        val parsedUri = resolveUploadUri(sourceUri)
            ?: run {
                val msg = "Selected file could not be opened. Please re-select your file and retry."
                _uploadState.value = SubmissionUploadState.Failed(msg, retryable = true)
                return SubmissionMediaUploadResult.Failure(msg, retryable = true)
            }

        val metadata = StorageMetadata.Builder()
            .setContentType(normalizedMime)
            .setCustomMetadata("userId", userId)
            .setCustomMetadata("competitionId", competitionId)
            .setCustomMetadata("submissionId", submissionId)
            .setCustomMetadata("category", category.name)
            .build()

        val storageRef = storage.reference.child(storagePath)
        _uploadState.value = SubmissionUploadState.Uploading(
            fileName = sanitizedName,
            progressFraction = 0f,
            bytesTransferred = 0L,
            totalBytes = fileSizeBytes.coerceAtLeast(1L)
        )

        return try {
            val uploadTask = startUploadTask(storageRef, parsedUri, metadata)
            activeTaskRef.set(uploadTask)

            val snapshot = awaitUploadTaskWithProgress(
                task = uploadTask,
                fileName = sanitizedName,
                fallbackTotalBytes = fileSizeBytes
            )
            val uploadedBytes = snapshot.totalByteCount.takeIf { it > 0L } ?: fileSizeBytes
            val downloadUrl = storageRef.downloadUrl.await().toString()

            val reference = UploadedMediaReference(
                storagePath = storagePath,
                downloadUrl = downloadUrl,
                sanitizedFileName = sanitizedName,
                mimeType = normalizedMime,
                fileSizeBytes = uploadedBytes
            )
            _uploadState.value = SubmissionUploadState.Completed(
                storagePath = reference.storagePath,
                downloadUrl = reference.downloadUrl,
                fileName = reference.sanitizedFileName,
                mimeType = reference.mimeType,
                fileSizeBytes = reference.fileSizeBytes
            )
            SubmissionMediaUploadResult.Success(reference)
        } catch (cancelled: CancellationException) {
            activeTaskRef.getAndSet(null)?.cancel()
            val msg = "Upload cancelled. You can retry whenever you are ready."
            _uploadState.value = SubmissionUploadState.Cancelled(msg)
            throw cancelled
        } catch (storageEx: StorageException) {
            Log.w(TAG, "Firebase Storage upload failed (code=${storageEx.errorCode})", storageEx)
            if (storageEx.errorCode == StorageException.ERROR_CANCELED) {
                val msg = "Upload cancelled. Tap Retry or Submit to try again."
                _uploadState.value = SubmissionUploadState.Cancelled(msg)
                SubmissionMediaUploadResult.Cancelled(msg)
            } else {
                val friendly = friendlyStorageMessageForCode(
                    errorCode = storageEx.errorCode,
                    fallback = "Upload failed. Please check your internet connection and retry."
                )
                _uploadState.value = SubmissionUploadState.Failed(friendly, retryable = true)
                SubmissionMediaUploadResult.Failure(friendly, retryable = true)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unexpected upload error", e)
            val msg = e.message?.takeIf { it.isNotBlank() }
                ?: "Unable to upload your file to TalentVerse cloud storage. Please retry."
            _uploadState.value = SubmissionUploadState.Failed(msg, retryable = true)
            SubmissionMediaUploadResult.Failure(msg, retryable = true)
        } finally {
            activeTaskRef.set(null)
        }
    }

    override fun cancelActiveUpload(): Boolean {
        val task = activeTaskRef.getAndSet(null) ?: return false
        val cancelled = runCatching { task.cancel() }.getOrDefault(false)
        if (cancelled) {
            _uploadState.value = SubmissionUploadState.Cancelled(
                "Upload cancelled. Tap Submit to retry when ready."
            )
        }
        return cancelled
    }

    override fun resetState() {
        _uploadState.value = SubmissionUploadState.Idle
    }

    private fun resolveUploadUri(sourceUri: String): Uri? {
        val trimmed = sourceUri.trim()
        if (trimmed.isEmpty()) return null
        return if (trimmed.startsWith("/")) {
            val file = File(trimmed)
            if (file.exists()) Uri.fromFile(file) else null
        } else {
            runCatching { Uri.parse(trimmed) }.getOrNull()
        }
    }

    private fun startUploadTask(
        storageRef: com.google.firebase.storage.StorageReference,
        uri: Uri,
        metadata: StorageMetadata
    ): UploadTask {
        return try {
            storageRef.putFile(uri, metadata)
        } catch (securityOrSchemeError: Exception) {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw securityOrSchemeError
            storageRef.putStream(stream, metadata)
        }
    }

    private suspend fun awaitUploadTaskWithProgress(
        task: UploadTask,
        fileName: String,
        fallbackTotalBytes: Long
    ): UploadTask.TaskSnapshot = suspendCancellableCoroutine { continuation ->
        task.addOnProgressListener { snapshot ->
            val total = snapshot.totalByteCount.takeIf { it > 0L } ?: fallbackTotalBytes.coerceAtLeast(1L)
            val transferred = snapshot.bytesTransferred.coerceIn(0L, total)
            val fraction = (transferred.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            _uploadState.value = SubmissionUploadState.Uploading(
                fileName = fileName,
                progressFraction = fraction,
                bytesTransferred = transferred,
                totalBytes = total
            )
        }
        task.addOnSuccessListener { snapshot ->
            if (continuation.isActive) {
                continuation.resume(snapshot)
            }
        }
        task.addOnCanceledListener {
            if (continuation.isActive) {
                continuation.resumeWithException(
                    StorageException.fromErrorStatus(com.google.android.gms.common.api.Status.RESULT_CANCELED)
                )
            }
        }
        task.addOnFailureListener { error ->
            if (continuation.isActive) {
                continuation.resumeWithException(error)
            }
        }
        continuation.invokeOnCancellation {
            runCatching { task.cancel() }
        }
    }

    companion object {
        private const val TAG = "SubmissionStorageSvc"

        fun buildStoragePath(
            userId: String,
            competitionId: String,
            submissionId: String,
            fileName: String
        ): String {
            return "submissions/$userId/$competitionId/$submissionId/$fileName"
        }

        fun sanitizeFileName(
            rawFileName: String,
            category: CompetitionCategory
        ): String {
            val baseOnly = rawFileName
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .replace("..", "")
                .replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
                .trim('_')

            val fallbackExt = if (category == CompetitionCategory.DRAWING) "jpg" else "mp3"
            if (baseOnly.isBlank()) {
                return "entry.$fallbackExt"
            }
            val truncated = if (baseOnly.length > 120) {
                val ext = baseOnly.substringAfterLast('.', "").take(8)
                val stem = baseOnly.substringBeforeLast('.').take(110)
                if (ext.isNotBlank()) "$stem.$ext" else stem
            } else {
                baseOnly
            }
            return if ('.' in truncated) truncated else "$truncated.$fallbackExt"
        }

        fun validateBeforeUpload(
            category: CompetitionCategory,
            fileName: String,
            mimeType: String?,
            fileSizeBytes: Long
        ): String? {
            return if (category == CompetitionCategory.DRAWING) {
                DrawingSubmissionValidator.validateArtworkFile(
                    SelectedArtworkFile(
                        sourceUri = "pending://validation",
                        fileName = fileName,
                        mimeType = mimeType,
                        fileSizeBytes = fileSizeBytes
                    )
                )
            } else {
                AudioSubmissionValidator.validateAudioFile(
                    SelectedAudioFile(
                        sourceUri = "pending://validation",
                        fileName = fileName,
                        mimeType = mimeType,
                        fileSizeBytes = fileSizeBytes
                    )
                )
            }
        }

        fun resolveNormalizedMimeType(
            category: CompetitionCategory,
            fileName: String,
            mimeType: String?
        ): String {
            val lowerMime = mimeType?.trim()?.lowercase(Locale.US)
            val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
            return if (category == CompetitionCategory.DRAWING) {
                when {
                    lowerMime == "image/png" || ext == "png" -> "image/png"
                    else -> "image/jpeg"
                }
            } else {
                when {
                    lowerMime in setOf("audio/wav", "audio/x-wav", "audio/wave", "audio/vnd.wave") ||
                        ext == "wav" -> "audio/wav"
                    else -> "audio/mpeg"
                }
            }
        }

        fun friendlyStorageMessageForCode(
            errorCode: Int,
            fallback: String
        ): String = when (errorCode) {
            StorageException.ERROR_NOT_AUTHENTICATED ->
                "Please sign in with Google before uploading your submission."
            StorageException.ERROR_NOT_AUTHORIZED ->
                "Upload blocked by storage security rules. Confirm you are uploading an allowed file format and size."
            StorageException.ERROR_QUOTA_EXCEEDED ->
                "Cloud storage quota temporarily reached. Please try again later."
            StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
                "Upload timed out due to a weak connection. Tap Submit to retry."
            StorageException.ERROR_CANCELED ->
                "Upload cancelled. Tap Submit whenever you are ready to retry."
            StorageException.ERROR_BUCKET_NOT_FOUND,
            StorageException.ERROR_PROJECT_NOT_FOUND ->
                "Firebase Storage is not yet enabled for this project. Enable Storage in the Firebase Console and deploy storage.rules."
            else -> fallback
        }
    }
}
