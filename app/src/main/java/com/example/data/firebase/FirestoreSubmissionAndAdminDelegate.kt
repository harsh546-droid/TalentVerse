package com.example.data.firebase

import android.util.Log
import com.example.data.model.AdminActionResult
import com.example.data.model.AudioSubmissionRequest
import com.example.data.model.AudioSubmissionResult
import com.example.data.model.AudioSubmissionValidationErrors
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionStatus
import com.example.data.model.DrawingSubmissionRequest
import com.example.data.model.DrawingSubmissionResult
import com.example.data.model.DrawingSubmissionValidationErrors
import com.example.data.model.NotificationType
import com.example.data.model.RegistrationStatus
import com.example.data.model.SubmissionAccessStatus
import com.example.data.model.SubmissionStatus
import com.example.data.model.UserSubmission
import com.example.data.submission.AudioSubmissionValidator
import com.example.data.submission.DrawingSubmissionValidator
import com.example.data.submission.SubmissionLocalStore
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Phase 5 cloud delegate for Firebase Storage uploads, Firestore submissions,
 * verified admin submission reviews, digital certificates, and immutable admin audit logs.
 *
 * Keeps [com.example.data.repository.FirestoreTalentVerseRepository] modular and under size limits
 * while enforcing 1:1 parity with `firestore.rules` and `storage.rules`.
 */
class FirestoreSubmissionAndAdminDelegate(
    private val db: FirebaseFirestore,
    private val mediaUploader: SubmissionMediaUploader,
    private val submissionCacheStore: SubmissionLocalStore? = null,
    private val currentSignedInUidProvider: () -> String?,
    private val expectedAuthenticatedUid: String,
    private val isVerifiedAdminProvider: () -> Boolean,
    private val onDispatchNotification: (
        suspend (
            recipientUserId: String,
            type: NotificationType,
            title: String,
            message: String,
            targetCompetitionId: String?,
            targetCategory: CompetitionCategory?,
            opensProfileTab: Int?
        ) -> Unit
    )? = null,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {

    suspend fun submitDrawingArtwork(
        request: DrawingSubmissionRequest,
        cachedSubmissions: List<UserSubmission>
    ): DrawingSubmissionResult {
        val uid = currentSignedInUidProvider()
            ?: return DrawingSubmissionResult.AccessDenied(
                SubmissionAccessStatus.NotRegistered("Please sign in with Google before submitting artwork.")
            )
        if (uid != expectedAuthenticatedUid) {
            return DrawingSubmissionResult.AccessDenied(
                SubmissionAccessStatus.NotRegistered("Account session changed. Please reload and try again.")
            )
        }

        // 1. Client-side form & file validation (JPG, JPEG, PNG <= 15 MB)
        val validationErrors = DrawingSubmissionValidator.validateRequest(request)
        if (validationErrors.hasErrors) {
            return DrawingSubmissionResult.ValidationFailed(validationErrors)
        }

        val now = clockMillis()
        val compDocId = request.competitionId
        val regDocId = TalentVerseFirestoreCollections.deterministicRegistrationId(compDocId, uid)
        val subDocId = TalentVerseFirestoreCollections.deterministicSubmissionId(compDocId, uid)

        // 2. Verify competition, confirmed registration, and absence of duplicate submission in Firestore
        val competition = try {
            val compSnap = db.collection(TalentVerseFirestoreCollections.COMPETITIONS)
                .document(compDocId)
                .get()
                .await()
            if (!compSnap.exists()) {
                return DrawingSubmissionResult.AccessDenied(
                    SubmissionAccessStatus.DeadlinePassed("This competition could not be found.")
                )
            }
            compSnap.toObject(
                FirestoreCompetitionDocument::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.let { FirestoreTalentVerseMappers.toDomainCompetition(it, now) }
                ?: return DrawingSubmissionResult.AccessDenied(
                    SubmissionAccessStatus.DeadlinePassed("Competition details are currently unavailable.")
                )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "${TalentVerseFirestoreCollections.COMPETITIONS}/$compDocId")
            return DrawingSubmissionResult.StorageError(
                friendlyFirestoreMessage(e, "Unable to verify competition status. Please check your connection and retry.")
            )
        }

        if (competition.category != CompetitionCategory.DRAWING) {
            return DrawingSubmissionResult.AccessDenied(
                SubmissionAccessStatus.DeadlinePassed("This competition requires an audio submission.")
            )
        }

        val registration = try {
            val regSnap = db.collection(TalentVerseFirestoreCollections.REGISTRATIONS)
                .document(regDocId)
                .get()
                .await()
            if (!regSnap.exists()) {
                null
            } else {
                regSnap.toObject(
                    FirestoreRegistrationDocument::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.let(FirestoreTalentVerseMappers::toDomainRegistration)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "${TalentVerseFirestoreCollections.REGISTRATIONS}/$regDocId")
            return DrawingSubmissionResult.StorageError(
                friendlyFirestoreMessage(e, "Unable to verify your competition registration. Please retry.")
            )
        }

        val existingRemoteSub = try {
            val subSnap = db.collection(TalentVerseFirestoreCollections.SUBMISSIONS)
                .document(subDocId)
                .get()
                .await()
            if (subSnap.exists()) {
                subSnap.toObject(
                    FirestoreSubmissionDocument::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.let(FirestoreTalentVerseMappers::toDomainSubmission)
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "${TalentVerseFirestoreCollections.SUBMISSIONS}/$subDocId")
            return DrawingSubmissionResult.StorageError(
                friendlyFirestoreMessage(e, "Unable to verify prior submission status. Please retry.")
            )
        }

        val accessStatus = DrawingSubmissionValidator.checkSubmissionAccess(
            competition = competition,
            existingRegistration = registration?.takeIf { it.status == RegistrationStatus.CONFIRMED },
            existingSubmissions = listOfNotNull(existingRemoteSub),
            nowMillis = now
        )
        if (accessStatus !is SubmissionAccessStatus.Allowed) {
            return DrawingSubmissionResult.AccessDenied(accessStatus)
        }

        // Also enforce Firestore rule status gate before uploading bytes to Storage
        if (!competition.isPublished ||
            (competition.status != CompetitionStatus.REGISTRATION_OPEN &&
                competition.status != CompetitionStatus.SUBMISSION_OPEN)
        ) {
            return DrawingSubmissionResult.AccessDenied(
                SubmissionAccessStatus.DeadlinePassed(
                    "Submissions are currently closed for this competition (${competition.status.label})."
                )
            )
        }

        // 3. Upload artwork file to Firebase Storage under submissions/{uid}/{compId}/{subId}/{fileName}
        val uploadResult = mediaUploader.uploadSubmissionMedia(
            userId = uid,
            competitionId = competition.id,
            submissionId = subDocId,
            category = CompetitionCategory.DRAWING,
            sourceUri = request.artworkFile.sourceUri,
            originalFileName = request.artworkFile.fileName,
            mimeType = request.artworkFile.mimeType,
            fileSizeBytes = request.artworkFile.fileSizeBytes
        )

        val uploadedRef = when (uploadResult) {
            is SubmissionMediaUploadResult.Success -> uploadResult.reference
            is SubmissionMediaUploadResult.ValidationError -> {
                return DrawingSubmissionResult.ValidationFailed(
                    DrawingSubmissionValidationErrors(artworkError = uploadResult.message)
                )
            }
            is SubmissionMediaUploadResult.Cancelled -> {
                return DrawingSubmissionResult.StorageError(uploadResult.message)
            }
            is SubmissionMediaUploadResult.Failure -> {
                return DrawingSubmissionResult.StorageError(uploadResult.message)
            }
        }

        // 4. Persist submission metadata & Storage reference in Firestore
        val payload = FirestoreTalentVerseMappers.toSubmissionCreatePayload(
            uid = uid,
            competition = competition,
            registrationId = regDocId,
            entryTitle = request.artworkTitle,
            creatorNotes = request.artworkDescription,
            uploadedMedia = uploadedRef,
            durationMillis = null
        )

        val subPath = "${TalentVerseFirestoreCollections.SUBMISSIONS}/$subDocId"
        return try {
            db.collection(TalentVerseFirestoreCollections.SUBMISSIONS)
                .document(subDocId)
                .set(payload)
                .await()

            val submittedAtLabel = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).format(Date(now))
            val created = UserSubmission(
                id = subDocId,
                submissionId = subDocId,
                competitionId = competition.id,
                competitionTitle = competition.title,
                competitionTopic = competition.topic,
                category = CompetitionCategory.DRAWING,
                entryTitle = request.artworkTitle.trim(),
                creatorNotes = request.artworkDescription.trim(),
                storyText = "",
                attachmentName = uploadedRef.sanitizedFileName,
                attachmentUri = uploadedRef.downloadUrl,
                localFilePath = null,
                mimeType = uploadedRef.mimeType,
                fileSizeBytes = uploadedRef.fileSizeBytes,
                durationMillis = null,
                submittedAtLabel = submittedAtLabel,
                submittedAtEpochMillis = now,
                status = SubmissionStatus.PENDING_REVIEW,
                statusLabel = SubmissionStatus.PENDING_REVIEW.label,
                userId = uid,
                storagePath = uploadedRef.storagePath
            )
            submissionCacheStore?.saveSubmissions(
                listOf(created) + cachedSubmissions.filterNot { it.id == created.id }
            )
            DrawingSubmissionResult.Success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, subPath)
            DrawingSubmissionResult.StorageError(
                friendlyFirestoreMessage(
                    e,
                    "Artwork uploaded, but saving submission record failed. Please tap Submit to retry."
                )
            )
        }
    }

    suspend fun submitAudioEntry(
        request: AudioSubmissionRequest,
        cachedSubmissions: List<UserSubmission>
    ): AudioSubmissionResult {
        val uid = currentSignedInUidProvider()
            ?: return AudioSubmissionResult.AccessDenied(
                SubmissionAccessStatus.NotRegistered("Please sign in with Google before submitting an audio entry.")
            )
        if (uid != expectedAuthenticatedUid) {
            return AudioSubmissionResult.AccessDenied(
                SubmissionAccessStatus.NotRegistered("Account session changed. Please reload and try again.")
            )
        }

        // 1. Client-side validation (MP3/WAV only <= 25 MB; rejects video formats)
        val validationErrors = AudioSubmissionValidator.validateRequest(request)
        if (validationErrors.hasErrors) {
            return AudioSubmissionResult.ValidationFailed(validationErrors)
        }

        val now = clockMillis()
        val compDocId = request.competitionId
        val regDocId = TalentVerseFirestoreCollections.deterministicRegistrationId(compDocId, uid)
        val subDocId = TalentVerseFirestoreCollections.deterministicSubmissionId(compDocId, uid)

        // 2. Verify competition, confirmed registration, and absence of duplicate submission in Firestore
        val competition = try {
            val compSnap = db.collection(TalentVerseFirestoreCollections.COMPETITIONS)
                .document(compDocId)
                .get()
                .await()
            if (!compSnap.exists()) {
                return AudioSubmissionResult.AccessDenied(
                    SubmissionAccessStatus.DeadlinePassed("This competition could not be found.")
                )
            }
            compSnap.toObject(
                FirestoreCompetitionDocument::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.let { FirestoreTalentVerseMappers.toDomainCompetition(it, now) }
                ?: return AudioSubmissionResult.AccessDenied(
                    SubmissionAccessStatus.DeadlinePassed("Competition details are currently unavailable.")
                )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "${TalentVerseFirestoreCollections.COMPETITIONS}/$compDocId")
            return AudioSubmissionResult.StorageError(
                friendlyFirestoreMessage(e, "Unable to verify competition status. Please check your connection and retry.")
            )
        }

        if (competition.category == CompetitionCategory.DRAWING) {
            return AudioSubmissionResult.AccessDenied(
                SubmissionAccessStatus.DeadlinePassed(
                    "Audio submission is only available for Singing, Storytelling, and Voiceover competitions."
                )
            )
        }

        val registration = try {
            val regSnap = db.collection(TalentVerseFirestoreCollections.REGISTRATIONS)
                .document(regDocId)
                .get()
                .await()
            if (!regSnap.exists()) {
                null
            } else {
                regSnap.toObject(
                    FirestoreRegistrationDocument::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.let(FirestoreTalentVerseMappers::toDomainRegistration)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "${TalentVerseFirestoreCollections.REGISTRATIONS}/$regDocId")
            return AudioSubmissionResult.StorageError(
                friendlyFirestoreMessage(e, "Unable to verify your competition registration. Please retry.")
            )
        }

        val existingRemoteSub = try {
            val subSnap = db.collection(TalentVerseFirestoreCollections.SUBMISSIONS)
                .document(subDocId)
                .get()
                .await()
            if (subSnap.exists()) {
                subSnap.toObject(
                    FirestoreSubmissionDocument::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.let(FirestoreTalentVerseMappers::toDomainSubmission)
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "${TalentVerseFirestoreCollections.SUBMISSIONS}/$subDocId")
            return AudioSubmissionResult.StorageError(
                friendlyFirestoreMessage(e, "Unable to verify prior submission status. Please retry.")
            )
        }

        val accessStatus = AudioSubmissionValidator.checkSubmissionAccess(
            competition = competition,
            existingRegistration = registration?.takeIf { it.status == RegistrationStatus.CONFIRMED },
            existingSubmissions = listOfNotNull(existingRemoteSub),
            nowMillis = now
        )
        if (accessStatus !is SubmissionAccessStatus.Allowed) {
            return AudioSubmissionResult.AccessDenied(accessStatus)
        }

        if (!competition.isPublished ||
            (competition.status != CompetitionStatus.REGISTRATION_OPEN &&
                competition.status != CompetitionStatus.SUBMISSION_OPEN)
        ) {
            return AudioSubmissionResult.AccessDenied(
                SubmissionAccessStatus.DeadlinePassed(
                    "Submissions are currently closed for this competition (${competition.status.label})."
                )
            )
        }

        // 3. Upload audio file to Firebase Storage under submissions/{uid}/{compId}/{subId}/{fileName}
        val uploadResult = mediaUploader.uploadSubmissionMedia(
            userId = uid,
            competitionId = competition.id,
            submissionId = subDocId,
            category = competition.category,
            sourceUri = request.audioFile.sourceUri,
            originalFileName = request.audioFile.fileName,
            mimeType = request.audioFile.mimeType,
            fileSizeBytes = request.audioFile.fileSizeBytes
        )

        val uploadedRef = when (uploadResult) {
            is SubmissionMediaUploadResult.Success -> uploadResult.reference
            is SubmissionMediaUploadResult.ValidationError -> {
                return AudioSubmissionResult.ValidationFailed(
                    AudioSubmissionValidationErrors(audioError = uploadResult.message)
                )
            }
            is SubmissionMediaUploadResult.Cancelled -> {
                return AudioSubmissionResult.StorageError(uploadResult.message)
            }
            is SubmissionMediaUploadResult.Failure -> {
                return AudioSubmissionResult.StorageError(uploadResult.message)
            }
        }

        // 4. Persist submission metadata & Storage reference in Firestore
        val payload = FirestoreTalentVerseMappers.toSubmissionCreatePayload(
            uid = uid,
            competition = competition,
            registrationId = regDocId,
            entryTitle = request.title,
            creatorNotes = request.description,
            uploadedMedia = uploadedRef,
            durationMillis = request.audioFile.durationMillis
        )

        val subPath = "${TalentVerseFirestoreCollections.SUBMISSIONS}/$subDocId"
        return try {
            db.collection(TalentVerseFirestoreCollections.SUBMISSIONS)
                .document(subDocId)
                .set(payload)
                .await()

            val submittedAtLabel = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.US).format(Date(now))
            val created = UserSubmission(
                id = subDocId,
                submissionId = subDocId,
                competitionId = competition.id,
                competitionTitle = competition.title,
                competitionTopic = competition.topic,
                category = competition.category,
                entryTitle = request.title.trim(),
                creatorNotes = request.description.trim(),
                storyText = "",
                attachmentName = uploadedRef.sanitizedFileName,
                attachmentUri = uploadedRef.downloadUrl,
                localFilePath = null,
                mimeType = uploadedRef.mimeType,
                fileSizeBytes = uploadedRef.fileSizeBytes,
                durationMillis = request.audioFile.durationMillis,
                submittedAtLabel = submittedAtLabel,
                submittedAtEpochMillis = now,
                status = SubmissionStatus.PENDING_REVIEW,
                statusLabel = SubmissionStatus.PENDING_REVIEW.label,
                userId = uid,
                storagePath = uploadedRef.storagePath
            )
            submissionCacheStore?.saveSubmissions(
                listOf(created) + cachedSubmissions.filterNot { it.id == created.id }
            )
            AudioSubmissionResult.Success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, subPath)
            AudioSubmissionResult.StorageError(
                friendlyFirestoreMessage(
                    e,
                    "Audio uploaded, but saving submission record failed. Please tap Submit to retry."
                )
            )
        }
    }

    suspend fun reviewSubmission(
        submissionId: String,
        newStatus: SubmissionStatus,
        rejectionReason: String?
    ): AdminActionResult {
        val adminUid = currentSignedInUidProvider()
            ?: return AdminActionResult.Error("Sign in as a verified admin to review submissions.")
        if (!isVerifiedAdminProvider()) {
            return AdminActionResult.Error("Permission denied: Only verified admins can review submissions.")
        }

        val docRef = db.collection(TalentVerseFirestoreCollections.SUBMISSIONS).document(submissionId)
        val path = "${TalentVerseFirestoreCollections.SUBMISSIONS}/$submissionId"

        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return AdminActionResult.Error("Submission could not be found in Firestore.")
            }
            val subDto = snap.toObject(
                FirestoreSubmissionDocument::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return AdminActionResult.Error("Submission data is invalid or unavailable.")

            val payload = FirestoreTalentVerseMappers.toSubmissionReviewUpdatePayload(
                adminUid = adminUid,
                newStatus = newStatus,
                rejectionReason = rejectionReason,
                reviewFeedback = rejectionReason
            )
            docRef.update(payload).await()

            val auditAction = when (newStatus) {
                SubmissionStatus.APPROVED -> "SUBMISSION_APPROVED"
                SubmissionStatus.REJECTED -> "SUBMISSION_REJECTED"
                else -> "SUBMISSION_RESET_PENDING"
            }
            val reasonSuffix = rejectionReason?.trim()?.takeIf { it.isNotBlank() }?.let { " — Feedback: $it" }.orEmpty()
            recordAuditLog(
                adminUid = adminUid,
                actionType = auditAction,
                targetCollection = TalentVerseFirestoreCollections.SUBMISSIONS,
                targetDocumentId = submissionId,
                targetUserId = subDto.userId.takeIf { it.isNotBlank() },
                summary = "$auditAction for \"${subDto.entryTitle}\" (${subDto.competitionTitle})$reasonSuffix"
            )

            var certificateNote = ""
            if (newStatus == SubmissionStatus.APPROVED && subDto.userId.isNotBlank() && subDto.competitionId.isNotBlank()) {
                val certId = TalentVerseFirestoreCollections.deterministicCertificateId(
                    competitionId = subDto.competitionId,
                    userId = subDto.userId
                )
                val certRef = db.collection(TalentVerseFirestoreCollections.CERTIFICATES).document(certId)
                val existingCert = runCatching { certRef.get().await() }.getOrNull()
                if (existingCert == null || !existingCert.exists()) {
                    val verificationCode = FirestoreTalentVerseMappers.generateCertificateVerificationCode(
                        competitionId = subDto.competitionId,
                        userId = subDto.userId
                    )
                    val certPayload = FirestoreTalentVerseMappers.toCertificateCreatePayload(
                        adminUid = adminUid,
                        userId = subDto.userId,
                        competitionId = subDto.competitionId,
                        competitionTitle = subDto.competitionTitle,
                        category = CompetitionCategory.entries.firstOrNull { it.name == subDto.category }
                            ?: CompetitionCategory.DRAWING,
                        title = "Certificate of Verified Participation — ${subDto.entryTitle}",
                        badgeLabel = "Approved Entry",
                        verificationCode = verificationCode,
                        certificateRef = FirestoreTalentVerseMappers.defaultCertificateRef(subDto.userId, certId),
                        submissionId = submissionId
                    )
                    runCatching {
                        certRef.set(certPayload).await()
                        recordAuditLog(
                            adminUid = adminUid,
                            actionType = "CERTIFICATE_ISSUED",
                            targetCollection = TalentVerseFirestoreCollections.CERTIFICATES,
                            targetDocumentId = certId,
                            targetUserId = subDto.userId,
                            summary = "Issued certificate ($verificationCode) for approved entry \"${subDto.entryTitle}\""
                        )
                        certificateNote = " & digital certificate issued"
                    }.onFailure { err ->
                        Log.w(TAG, "Auto-certificate creation skipped for $certId", err)
                    }
                }
            }

            val subCategory = CompetitionCategory.entries.firstOrNull { it.name == subDto.category }
                ?: CompetitionCategory.DRAWING
            if (subDto.userId.isNotBlank()) {
                val notifTitle = when (newStatus) {
                    SubmissionStatus.APPROVED -> "Submission Approved: ${subDto.entryTitle}"
                    SubmissionStatus.REJECTED -> "Submission Review Update: ${subDto.entryTitle}"
                    else -> "Submission Status Updated: ${subDto.entryTitle}"
                }
                val notifMessage = when (newStatus) {
                    SubmissionStatus.APPROVED ->
                        "Your entry for ${subDto.competitionTitle} has been approved by the jury$certificateNote."
                    SubmissionStatus.REJECTED ->
                        "Your entry for ${subDto.competitionTitle} was not approved.${rejectionReason?.trim()?.takeIf { it.isNotBlank() }?.let { " Feedback: $it" } ?: ""}"
                    else -> "Your submission for ${subDto.competitionTitle} was returned to Pending Review."
                }
                runCatching {
                    onDispatchNotification?.invoke(
                        subDto.userId,
                        NotificationType.SUBMISSION_REVIEW,
                        notifTitle,
                        notifMessage,
                        subDto.competitionId.takeIf { it.isNotBlank() },
                        subCategory,
                        1
                    )
                }
                if (certificateNote.isNotBlank()) {
                    runCatching {
                        onDispatchNotification?.invoke(
                            subDto.userId,
                            NotificationType.CERTIFICATE,
                            "Digital Certificate Issued!",
                            "Your verified participation certificate for \"${subDto.entryTitle}\" (${subDto.competitionTitle}) is now available in your Profile.",
                            subDto.competitionId.takeIf { it.isNotBlank() },
                            subCategory,
                            3
                        )
                    }
                }
            }

            val message = when (newStatus) {
                SubmissionStatus.APPROVED -> "Approved \"${subDto.entryTitle}\"$certificateNote."
                SubmissionStatus.REJECTED -> "Rejected \"${subDto.entryTitle}\" with review feedback."
                else -> "Moved \"${subDto.entryTitle}\" back to Pending Review."
            }
            AdminActionResult.Success(message)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            AdminActionResult.Error(
                friendlyFirestoreMessage(e, "Failed to update submission review status.")
            )
        }
    }

    suspend fun issueCertificate(
        userId: String,
        competitionId: String,
        submissionId: String?,
        recipientName: String?,
        title: String,
        badgeLabel: String
    ): AdminActionResult {
        val adminUid = currentSignedInUidProvider()
            ?: return AdminActionResult.Error("Sign in as a verified admin to issue certificates.")
        if (!isVerifiedAdminProvider()) {
            return AdminActionResult.Error("Permission denied: Only verified admins can issue certificates.")
        }
        val cleanUserId = userId.trim()
        val cleanCompId = competitionId.trim()
        val cleanTitle = title.trim()
        if (cleanUserId.isBlank() || cleanCompId.isBlank()) {
            return AdminActionResult.Error("User UID and competition are required to issue a certificate.")
        }
        if (cleanTitle.length < 2) {
            return AdminActionResult.Error("Certificate title must be at least 2 characters.")
        }

        val compSnap = try {
            db.collection(TalentVerseFirestoreCollections.COMPETITIONS).document(cleanCompId).get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "${TalentVerseFirestoreCollections.COMPETITIONS}/$cleanCompId")
            return AdminActionResult.Error(friendlyFirestoreMessage(e, "Unable to verify competition for certificate."))
        }
        val compTitle = compSnap.getString("title")?.takeIf { it.isNotBlank() } ?: cleanCompId
        val compCategory = CompetitionCategory.entries
            .firstOrNull { it.name == compSnap.getString("category") }
            ?: CompetitionCategory.DRAWING

        val certId = "cert_${cleanCompId}_${cleanUserId}_${UUID.randomUUID().toString().replace("-", "").take(6).lowercase(Locale.US)}"
        val verificationCode = FirestoreTalentVerseMappers.generateCertificateVerificationCode(cleanCompId, cleanUserId)
        val payload = FirestoreTalentVerseMappers.toCertificateCreatePayload(
            adminUid = adminUid,
            userId = cleanUserId,
            competitionId = cleanCompId,
            competitionTitle = compTitle,
            category = compCategory,
            title = cleanTitle,
            badgeLabel = badgeLabel,
            verificationCode = verificationCode,
            certificateRef = FirestoreTalentVerseMappers.defaultCertificateRef(cleanUserId, certId),
            submissionId = submissionId,
            recipientName = recipientName
        )

        val path = "${TalentVerseFirestoreCollections.CERTIFICATES}/$certId"
        return try {
            db.collection(TalentVerseFirestoreCollections.CERTIFICATES)
                .document(certId)
                .set(payload)
                .await()

            recordAuditLog(
                adminUid = adminUid,
                actionType = "CERTIFICATE_ISSUED",
                targetCollection = TalentVerseFirestoreCollections.CERTIFICATES,
                targetDocumentId = certId,
                targetUserId = cleanUserId,
                summary = "Issued \"$cleanTitle\" ($verificationCode) for $compTitle"
            )
            runCatching {
                onDispatchNotification?.invoke(
                    cleanUserId,
                    NotificationType.CERTIFICATE,
                    "New Certificate Issued: $cleanTitle",
                    "Your verified achievement certificate ($verificationCode) for $compTitle is now available in your Profile.",
                    cleanCompId,
                    compCategory,
                    3
                )
            }
            AdminActionResult.Success("Issued certificate $verificationCode.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            AdminActionResult.Error(friendlyFirestoreMessage(e, "Failed to issue certificate."))
        }
    }

    suspend fun setCertificateRevoked(
        certificateId: String,
        revoked: Boolean
    ): AdminActionResult {
        val adminUid = currentSignedInUidProvider()
            ?: return AdminActionResult.Error("Sign in as a verified admin to manage certificates.")
        if (!isVerifiedAdminProvider()) {
            return AdminActionResult.Error("Permission denied: Only verified admins can manage certificates.")
        }

        val path = "${TalentVerseFirestoreCollections.CERTIFICATES}/$certificateId"
        return try {
            val docRef = db.collection(TalentVerseFirestoreCollections.CERTIFICATES).document(certificateId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return AdminActionResult.Error("Certificate could not be found.")
            }
            val targetUserId = snap.getString("userId")
            val code = snap.getString("verificationCode") ?: certificateId

            docRef.update(FirestoreTalentVerseMappers.toCertificateRevokeUpdatePayload(revoked)).await()

            recordAuditLog(
                adminUid = adminUid,
                actionType = if (revoked) "CERTIFICATE_REVOKED" else "CERTIFICATE_ISSUED",
                targetCollection = TalentVerseFirestoreCollections.CERTIFICATES,
                targetDocumentId = certificateId,
                targetUserId = targetUserId,
                summary = if (revoked) "Revoked certificate $code" else "Reinstated certificate $code"
            )
            AdminActionResult.Success(
                if (revoked) "Certificate $code revoked." else "Certificate $code reinstated."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            AdminActionResult.Error(friendlyFirestoreMessage(e, "Failed to update certificate status."))
        }
    }

    suspend fun recordAuditLog(
        adminUid: String,
        actionType: String,
        targetCollection: String,
        targetDocumentId: String,
        summary: String,
        targetUserId: String? = null
    ) {
        val logId = "audit_${clockMillis()}_${UUID.randomUUID().toString().replace("-", "").take(6).lowercase(Locale.US)}"
        val payload = FirestoreTalentVerseMappers.toAdminAuditLogCreatePayload(
            adminUid = adminUid,
            actionType = actionType,
            targetCollection = targetCollection,
            targetDocumentId = targetDocumentId,
            summary = summary,
            targetUserId = targetUserId
        )
        runCatching {
            db.collection(TalentVerseFirestoreCollections.ADMIN_AUDIT_LOGS)
                .document(logId)
                .set(payload)
                .await()
        }.onFailure { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "Failed to append immutable admin audit log ($actionType)", err)
        }
    }

    companion object {
        private const val TAG = "FirestoreSubAdminDel"
    }
}
