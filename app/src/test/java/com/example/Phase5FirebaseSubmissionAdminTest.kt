package com.example

import com.example.data.firebase.FirebaseSubmissionStorageService
import com.example.data.firebase.FirestoreAdminAuditLogDocument
import com.example.data.firebase.FirestoreCertificateDocument
import com.example.data.firebase.FirestoreSubmissionDocument
import com.example.data.firebase.FirestoreTalentVerseMappers
import com.example.data.firebase.SubmissionMediaUploadResult
import com.example.data.firebase.SubmissionMediaUploader
import com.example.data.firebase.SubmissionUploadState
import com.example.data.firebase.TalentVerseFirestoreCollections
import com.example.data.admin.VerifiedAdminAccessFactory
import com.example.data.firebase.UploadedMediaReference
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionRegistration
import com.example.data.model.CompetitionStatus
import com.example.data.model.RegistrationStatus
import com.example.data.model.SubmissionAccessStatus
import com.example.data.model.SubmissionStatus
import com.example.data.submission.AudioSubmissionValidator
import com.example.data.submission.DrawingSubmissionValidator
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.storage.StorageException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

/**
 * Pure JVM unit tests covering Phase 5:
 * - Firebase Storage path organization, filename sanitization & category-specific MIME/size validation
 * - Drawing & Painting (JPG, JPEG, PNG <= 15 MB)
 * - Singing, Storytelling & Voiceover (MP3, WAV only <= 25 MB)
 * - Invalid file rejection (video, GIF, PDF, oversized, empty)
 * - Upload progress, cancellation, failure & retry state transitions
 * - Firestore submission, certificate & immutable admin audit log payload parity
 * - My Submissions status mapping (Pending, Approved, Rejected) & non-admin access denial
 */
class Phase5FirebaseSubmissionAdminTest {

    private fun sampleCompetition(
        id: String,
        category: CompetitionCategory,
        status: CompetitionStatus = CompetitionStatus.SUBMISSION_OPEN
    ): Competition = Competition(
        id = id,
        title = "TalentVerse $category Showcase",
        subtitle = "Express your original craft",
        category = category,
        description = "Official verified competition entry test.",
        topic = "Echoes of Monsoon",
        totalSlots = 100,
        availableSlots = 45,
        deadlineLabel = "5 days left",
        registrationDeadline = "Nov 10, 2026",
        submissionDeadline = "Nov 20, 2026",
        rules = listOf("Original work only"),
        eligibility = listOf("Registered creators"),
        recognitionHighlight = "Verified Digital Certificate",
        status = status,
        bannerImage = 0,
        isPublished = true,
        hostName = "TalentVerse Curators",
        scheduleDateLabel = "Nov 1 – Nov 20, 2026",
        specs = emptyList(),
        judgingCriteria = emptyList(),
        tags = listOf("test")
    )

    @Test
    fun drawingUploadValidation_acceptsJpgJpegPngWithin15Mb_andBuildsScopedPath() {
        val validCases = listOf(
            Triple("monsoon_canvas.jpg", "image/jpg", 2_500_000L),
            Triple("portrait.jpeg", "image/jpeg", 15_728_640L),
            Triple("ink_study.png", "image/png", 4_120_000L)
        )
        for ((name, mime, size) in validCases) {
            val error = FirebaseSubmissionStorageService.validateBeforeUpload(
                category = CompetitionCategory.DRAWING,
                fileName = name,
                mimeType = mime,
                fileSizeBytes = size
            )
            assertNull("Expected valid drawing file $name ($mime)", error)
        }

        val sanitized = FirebaseSubmissionStorageService.sanitizeFileName(
            "../../my sketch (final)!.PNG",
            CompetitionCategory.DRAWING
        )
        assertFalse(sanitized.contains(".."))
        assertFalse(sanitized.contains("/"))
        assertTrue(sanitized.endsWith(".PNG"))

        val subId = TalentVerseFirestoreCollections.deterministicSubmissionId("comp_draw", "uid_123")
        assertEquals("comp_draw_uid_123", subId)

        val storagePath = FirebaseSubmissionStorageService.buildStoragePath(
            userId = "uid_123",
            competitionId = "comp_draw",
            submissionId = subId,
            fileName = sanitized
        )
        assertEquals("submissions/uid_123/comp_draw/comp_draw_uid_123/$sanitized", storagePath)
        assertEquals(
            "image/png",
            FirebaseSubmissionStorageService.resolveNormalizedMimeType(CompetitionCategory.DRAWING, sanitized, "image/png")
        )
    }

    @Test
    fun audioUploadValidation_acceptsMp3AndWavForSingingStorytellingVoiceover() {
        val audioCategories = listOf(
            CompetitionCategory.SINGING,
            CompetitionCategory.STORYTELLING,
            CompetitionCategory.VOICEOVER
        )
        val validAudioFiles = listOf(
            Triple("vocal_take.mp3", "audio/mpeg", 6_400_000L),
            Triple("spoken_story.wav", "audio/wav", 26_214_400L),
            Triple("character_reel.wav", "audio/x-wav", 9_100_000L)
        )

        for (category in audioCategories) {
            for ((name, mime, size) in validAudioFiles) {
                val error = FirebaseSubmissionStorageService.validateBeforeUpload(
                    category = category,
                    fileName = name,
                    mimeType = mime,
                    fileSizeBytes = size
                )
                assertNull("Expected valid audio $name ($mime) for $category", error)
            }
            val normalizedMp3 = FirebaseSubmissionStorageService.resolveNormalizedMimeType(
                category,
                "entry.mp3",
                "audio/mp3"
            )
            assertEquals("audio/mpeg", normalizedMp3)
            val normalizedWav = FirebaseSubmissionStorageService.resolveNormalizedMimeType(
                category,
                "entry.wav",
                "audio/vnd.wave"
            )
            assertEquals("audio/wav", normalizedWav)
        }
    }

    @Test
    fun invalidFiles_rejectedForBothDrawingAndAudioCategories() {
        // Drawing rejects GIF, PDF, MP3, MP4, 0-byte, and > 15 MB
        assertNotNull(
            FirebaseSubmissionStorageService.validateBeforeUpload(
                CompetitionCategory.DRAWING, "animated.gif", "image/gif", 500_000L
            )
        )
        assertNotNull(
            FirebaseSubmissionStorageService.validateBeforeUpload(
                CompetitionCategory.DRAWING, "portfolio.pdf", "application/pdf", 500_000L
            )
        )
        assertNotNull(
            FirebaseSubmissionStorageService.validateBeforeUpload(
                CompetitionCategory.DRAWING, "song.mp3", "audio/mpeg", 500_000L
            )
        )
        assertNotNull(
            FirebaseSubmissionStorageService.validateBeforeUpload(
                CompetitionCategory.DRAWING, "too_large.jpg", "image/jpeg", 15_728_641L
            )
        )
        assertNotNull(
            FirebaseSubmissionStorageService.validateBeforeUpload(
                CompetitionCategory.DRAWING, "empty.png", "image/png", 0L
            )
        )

        // Singing, Storytelling & Voiceover reject video MP4/MOV, M4A, PNG, 0-byte, and > 25 MB
        for (cat in listOf(CompetitionCategory.SINGING, CompetitionCategory.STORYTELLING, CompetitionCategory.VOICEOVER)) {
            assertNotNull(
                FirebaseSubmissionStorageService.validateBeforeUpload(cat, "clip.mp4", "video/mp4", 4_000_000L)
            )
            assertNotNull(
                FirebaseSubmissionStorageService.validateBeforeUpload(cat, "clip.mov", "video/quicktime", 4_000_000L)
            )
            assertNotNull(
                FirebaseSubmissionStorageService.validateBeforeUpload(cat, "memo.m4a", "audio/mp4", 4_000_000L)
            )
            assertNotNull(
                FirebaseSubmissionStorageService.validateBeforeUpload(cat, "cover.png", "image/png", 4_000_000L)
            )
            assertNotNull(
                FirebaseSubmissionStorageService.validateBeforeUpload(cat, "oversized.wav", "audio/wav", 26_214_401L)
            )
            assertNotNull(
                FirebaseSubmissionStorageService.validateBeforeUpload(cat, "empty.mp3", "audio/mpeg", 0L)
            )
        }
    }

    @Test
    fun registrationAccessGuard_blocksUnregisteredUsersAndAllowsConfirmedRegistrants() {
        val drawingComp = sampleCompetition("comp_draw", CompetitionCategory.DRAWING)
        val audioComp = sampleCompetition("comp_story", CompetitionCategory.STORYTELLING)

        val nowMillis = 1_760_000_000_000L
        val unregDraw = DrawingSubmissionValidator.checkSubmissionAccess(
            competition = drawingComp,
            existingRegistration = null,
            existingSubmissions = emptyList(),
            nowMillis = nowMillis
        )
        assertTrue(unregDraw is SubmissionAccessStatus.NotRegistered)

        val unregAudio = AudioSubmissionValidator.checkSubmissionAccess(
            competition = audioComp,
            existingRegistration = null,
            existingSubmissions = emptyList(),
            nowMillis = nowMillis
        )
        assertTrue(unregAudio is SubmissionAccessStatus.NotRegistered)

        val confirmedReg = CompetitionRegistration(
            registrationId = "comp_story_uid_1",
            competitionId = "comp_story",
            competitionName = audioComp.title,
            competitionCategory = CompetitionCategory.STORYTELLING,
            competitionTopic = audioComp.topic,
            participantName = "Aarav Sen",
            emailAddress = "aarav@example.com",
            phoneNumber = "+919876543210",
            registrationDateLabel = "Nov 1, 2026",
            registeredAtEpochMillis = nowMillis - 10_000L,
            submissionDeadline = "Nov 20, 2026",
            status = RegistrationStatus.CONFIRMED,
            rulesAccepted = true
        )
        val allowed = AudioSubmissionValidator.checkSubmissionAccess(
            competition = audioComp,
            existingRegistration = confirmedReg,
            existingSubmissions = emptyList(),
            nowMillis = nowMillis
        )
        assertTrue(allowed is SubmissionAccessStatus.Allowed)
    }

    @Test
    fun uploadLifecycle_supportsProgressCancellationFailureAndRetry() = runTest {
        val uploader = FakeTestableMediaUploader()

        // 1. Initial Idle
        assertTrue(uploader.uploadState.value is SubmissionUploadState.Idle)

        // 2. Simulated failure -> Failed(retryable = true)
        uploader.nextOutcome = FakeOutcome.FAIL
        val failResult = uploader.uploadSubmissionMedia(
            userId = "uid_1",
            competitionId = "comp_1",
            submissionId = "comp_1_uid_1",
            category = CompetitionCategory.DRAWING,
            sourceUri = "content://media/art.jpg",
            originalFileName = "art.jpg",
            mimeType = "image/jpeg",
            fileSizeBytes = 1_000_000L
        )
        assertTrue(failResult is SubmissionMediaUploadResult.Failure)
        assertTrue(uploader.uploadState.value is SubmissionUploadState.Failed)

        // 3. Simulated cancellation -> Cancelled
        uploader.nextOutcome = FakeOutcome.CANCEL
        val cancelResult = uploader.uploadSubmissionMedia(
            userId = "uid_1",
            competitionId = "comp_1",
            submissionId = "comp_1_uid_1",
            category = CompetitionCategory.DRAWING,
            sourceUri = "content://media/art.jpg",
            originalFileName = "art.jpg",
            mimeType = "image/jpeg",
            fileSizeBytes = 1_000_000L
        )
        assertTrue(cancelResult is SubmissionMediaUploadResult.Cancelled)
        assertTrue(uploader.uploadState.value is SubmissionUploadState.Cancelled)

        // 4. Retry succeeds -> Uploading progress observed -> Completed with scoped storagePath
        uploader.nextOutcome = FakeOutcome.SUCCEED
        val retryResult = uploader.uploadSubmissionMedia(
            userId = "uid_1",
            competitionId = "comp_1",
            submissionId = "comp_1_uid_1",
            category = CompetitionCategory.DRAWING,
            sourceUri = "content://media/art.jpg",
            originalFileName = "art.jpg",
            mimeType = "image/jpeg",
            fileSizeBytes = 1_000_000L
        )
        assertTrue(retryResult is SubmissionMediaUploadResult.Success)
        val ref = (retryResult as SubmissionMediaUploadResult.Success).reference
        assertEquals("submissions/uid_1/comp_1/comp_1_uid_1/art.jpg", ref.storagePath)
        assertTrue(uploader.observedProgressPercents.contains(50))
        assertTrue(uploader.uploadState.value is SubmissionUploadState.Completed)

        // 5. Reset returns to Idle
        uploader.resetState()
        assertTrue(uploader.uploadState.value is SubmissionUploadState.Idle)
    }

    @Test
    fun firestoreMappers_submissionPayloadAndMySubmissionsStatusesMatchRules() {
        val comp = sampleCompetition("comp_vo", CompetitionCategory.VOICEOVER)
        val uploaded = UploadedMediaReference(
            storagePath = "submissions/uid_9/comp_vo/comp_vo_uid_9/monologue.wav",
            downloadUrl = "https://firebasestorage.googleapis.com/v0/b/talentverse/o/monologue.wav",
            sanitizedFileName = "monologue.wav",
            mimeType = "audio/wav",
            fileSizeBytes = 4_800_000L
        )

        val createPayload = FirestoreTalentVerseMappers.toSubmissionCreatePayload(
            uid = "uid_9",
            competition = comp,
            registrationId = "comp_vo_uid_9",
            entryTitle = "Midnight Radio Host",
            creatorNotes = "Recorded with warm cardioid mic.",
            uploadedMedia = uploaded,
            durationMillis = 84_000L
        )

        assertEquals("uid_9", createPayload["userId"])
        assertEquals("comp_vo", createPayload["competitionId"])
        assertEquals("comp_vo_uid_9", createPayload["registrationId"])
        assertEquals("VOICEOVER", createPayload["category"])
        assertEquals("PENDING_REVIEW", createPayload["status"])
        assertEquals(uploaded.storagePath, createPayload["storagePath"])
        assertEquals(uploaded.downloadUrl, createPayload["mediaUrl"])
        assertEquals(84_000L, createPayload["durationMillis"])
        // Never allow client submission payload to include admin-only review fields
        assertFalse(createPayload.containsKey("reviewedBy"))
        assertFalse(createPayload.containsKey("reviewedAt"))
        assertFalse(createPayload.containsKey("rejectionReason"))
        assertFalse(createPayload.containsKey("reviewFeedback"))

        // Verify My Submissions mapping across Pending, Approved, and Rejected statuses
        for (status in listOf(SubmissionStatus.PENDING_REVIEW, SubmissionStatus.APPROVED, SubmissionStatus.REJECTED)) {
            val doc = FirestoreSubmissionDocument(
                id = "comp_vo_uid_9",
                userId = "uid_9",
                competitionId = "comp_vo",
                registrationId = "comp_vo_uid_9",
                competitionTitle = comp.title,
                competitionTopic = comp.topic,
                category = "VOICEOVER",
                entryTitle = "Midnight Radio Host",
                creatorNotes = "Recorded cleanly.",
                attachmentName = "monologue.wav",
                mediaUrl = uploaded.downloadUrl,
                storagePath = uploaded.storagePath,
                mimeType = "audio/wav",
                fileSizeBytes = 4_800_000L,
                durationMillis = 84_000L,
                status = status.name,
                rejectionReason = if (status == SubmissionStatus.REJECTED) "Audio clipping detected" else null,
                reviewFeedback = if (status == SubmissionStatus.APPROVED) "Crisp pacing" else null,
                createdAt = Timestamp(Date(1_760_000_000_000L)),
                updatedAt = Timestamp(Date(1_760_000_000_000L))
            )
            val domain = FirestoreTalentVerseMappers.toDomainSubmission(doc)
            assertEquals(status, domain.status)
            assertEquals(status.label, domain.statusLabel)
            assertEquals(uploaded.storagePath, domain.storagePath)
            assertEquals("uid_9", domain.userId)
        }
    }

    @Test
    fun firestoreMappers_adminReviewCertificateAndAuditLogPayloadsMatchSchema() {
        val approvePayload = FirestoreTalentVerseMappers.toSubmissionReviewUpdatePayload(
            adminUid = "admin_1",
            newStatus = SubmissionStatus.APPROVED,
            rejectionReason = null,
            reviewFeedback = "Remarkable storytelling craft"
        )
        assertEquals("APPROVED", approvePayload["status"])
        assertEquals("admin_1", approvePayload["reviewedBy"])
        assertEquals("Remarkable storytelling craft", approvePayload["reviewFeedback"])
        assertEquals(FieldValue.delete(), approvePayload["rejectionReason"])

        val rejectPayload = FirestoreTalentVerseMappers.toSubmissionReviewUpdatePayload(
            adminUid = "admin_1",
            newStatus = SubmissionStatus.REJECTED,
            rejectionReason = "Needs cleaner mic levels",
            reviewFeedback = "Needs cleaner mic levels"
        )
        assertEquals("REJECTED", rejectPayload["status"])
        assertEquals("Needs cleaner mic levels", rejectPayload["rejectionReason"])
        assertEquals("Needs cleaner mic levels", rejectPayload["reviewFeedback"])

        // Certificate payload & verification code format
        val certId = TalentVerseFirestoreCollections.deterministicCertificateId("comp_draw", "uid_5")
        assertEquals("cert_comp_draw_uid_5", certId)
        val code = FirestoreTalentVerseMappers.generateCertificateVerificationCode("comp_draw", "uid_5")
        assertTrue(Regex("^[A-Z0-9\\-]+$").matches(code))
        assertTrue(code.startsWith("TV-CERT-2026-"))

        val certPayload = FirestoreTalentVerseMappers.toCertificateCreatePayload(
            adminUid = "admin_1",
            userId = "uid_5",
            competitionId = "comp_draw",
            competitionTitle = "Monsoon Watercolor Challenge",
            category = CompetitionCategory.DRAWING,
            title = "Certificate of Excellence",
            badgeLabel = "Approved Entry",
            verificationCode = code,
            certificateRef = FirestoreTalentVerseMappers.defaultCertificateRef("uid_5", certId),
            submissionId = "comp_draw_uid_5",
            recipientName = "Aarav Sen"
        )
        assertEquals("uid_5", certPayload["userId"])
        assertEquals("admin_1", certPayload["issuedBy"])
        assertEquals(false, certPayload["revoked"])
        assertTrue((certPayload["certificateRef"] as String).startsWith("certificates/uid_5/$certId/"))

        val mappedCert = FirestoreTalentVerseMappers.toDomainCertificate(
            FirestoreCertificateDocument(
                id = certId,
                userId = "uid_5",
                competitionId = "comp_draw",
                submissionId = "comp_draw_uid_5",
                recipientName = "Aarav Sen",
                title = "Certificate of Excellence",
                competitionTitle = "Monsoon Watercolor Challenge",
                category = "DRAWING",
                badgeLabel = "Approved Entry",
                verificationCode = code,
                certificateRef = "certificates/uid_5/$certId/certificate.pdf",
                issuedBy = "admin_1",
                revoked = false,
                issuedAt = Timestamp(Date(1_760_000_000_000L))
            )
        )
        assertEquals(certId, mappedCert.id)
        assertEquals(code, mappedCert.verificationCode)
        assertFalse(mappedCert.isRevoked)

        // Revoke payload
        val revokePayload = FirestoreTalentVerseMappers.toCertificateRevokeUpdatePayload(true)
        assertEquals(true, revokePayload["revoked"])

        // Audit log payload & domain mapping
        val auditPayload = FirestoreTalentVerseMappers.toAdminAuditLogCreatePayload(
            adminUid = "admin_1",
            actionType = "CERTIFICATE_ISSUED",
            targetCollection = TalentVerseFirestoreCollections.CERTIFICATES,
            targetDocumentId = certId,
            summary = "Issued certificate $code",
            targetUserId = "uid_5"
        )
        assertEquals("admin_1", auditPayload["adminUid"])
        assertEquals("CERTIFICATE_ISSUED", auditPayload["actionType"])
        assertEquals("certificates", auditPayload["targetCollection"])

        val mappedAudit = FirestoreTalentVerseMappers.toDomainAuditLog(
            FirestoreAdminAuditLogDocument(
                id = "audit_001",
                adminUid = "admin_1",
                actionType = "CERTIFICATE_ISSUED",
                targetCollection = "certificates",
                targetDocumentId = certId,
                targetUserId = "uid_5",
                summary = "Issued certificate $code",
                createdAt = Timestamp(Date(1_760_000_000_000L))
            )
        )
        assertEquals("CERTIFICATE_ISSUED", mappedAudit.actionType)
        assertEquals("uid_5", mappedAudit.targetUserId)
    }

    @Test
    fun unauthorizedAccess_nonAdminBlockedAndStorageErrorsTranslatedCleanly() {
        val nonAdmin = VerifiedAdminAccessFactory.descriptorFor(isVerifiedAdmin = false)
        assertFalse(nonAdmin.isAdminEnabled)

        val verifiedAdmin = VerifiedAdminAccessFactory.descriptorFor(isVerifiedAdmin = true)
        assertTrue(verifiedAdmin.isAdminEnabled)

        val authMsg = FirebaseSubmissionStorageService.friendlyStorageMessageForCode(
            StorageException.ERROR_NOT_AUTHORIZED,
            "Fallback"
        )
        assertTrue(authMsg.contains("security rules", ignoreCase = true))

        val bucketMsg = FirebaseSubmissionStorageService.friendlyStorageMessageForCode(
            StorageException.ERROR_BUCKET_NOT_FOUND,
            "Fallback"
        )
        assertTrue(bucketMsg.contains("Firebase Storage", ignoreCase = true))

        val canceledMsg = FirebaseSubmissionStorageService.friendlyStorageMessageForCode(
            StorageException.ERROR_CANCELED,
            "Fallback"
        )
        assertTrue(canceledMsg.contains("cancelled", ignoreCase = true))
    }

    private enum class FakeOutcome { SUCCEED, CANCEL, FAIL }

    private class FakeTestableMediaUploader : SubmissionMediaUploader {
        private val _uploadState = MutableStateFlow<SubmissionUploadState>(SubmissionUploadState.Idle)
        override val uploadState: StateFlow<SubmissionUploadState> = _uploadState.asStateFlow()

        var nextOutcome: FakeOutcome = FakeOutcome.SUCCEED
        val observedProgressPercents = mutableListOf<Int>()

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
            val validationError = FirebaseSubmissionStorageService.validateBeforeUpload(
                category, originalFileName, mimeType, fileSizeBytes
            )
            if (validationError != null) {
                _uploadState.value = SubmissionUploadState.Failed(validationError, retryable = false)
                return SubmissionMediaUploadResult.ValidationError(validationError)
            }

            val sanitized = FirebaseSubmissionStorageService.sanitizeFileName(originalFileName, category)
            val uploading = SubmissionUploadState.Uploading(
                fileName = sanitized,
                progressFraction = 0.5f,
                bytesTransferred = fileSizeBytes / 2,
                totalBytes = fileSizeBytes
            )
            _uploadState.value = uploading
            observedProgressPercents.add(uploading.percentInt)

            return when (nextOutcome) {
                FakeOutcome.FAIL -> {
                    val msg = "Network interrupted. Tap Submit to retry."
                    _uploadState.value = SubmissionUploadState.Failed(msg, retryable = true)
                    SubmissionMediaUploadResult.Failure(msg, retryable = true)
                }
                FakeOutcome.CANCEL -> {
                    val msg = "Upload cancelled."
                    _uploadState.value = SubmissionUploadState.Cancelled(msg)
                    SubmissionMediaUploadResult.Cancelled(msg)
                }
                FakeOutcome.SUCCEED -> {
                    val path = FirebaseSubmissionStorageService.buildStoragePath(
                        userId, competitionId, submissionId, sanitized
                    )
                    val normalizedMime = FirebaseSubmissionStorageService.resolveNormalizedMimeType(
                        category, sanitized, mimeType
                    )
                    val ref = UploadedMediaReference(
                        storagePath = path,
                        downloadUrl = "https://firebasestorage.googleapis.com/v0/b/talentverse/o/$sanitized",
                        sanitizedFileName = sanitized,
                        mimeType = normalizedMime,
                        fileSizeBytes = fileSizeBytes
                    )
                    _uploadState.value = SubmissionUploadState.Completed(
                        storagePath = ref.storagePath,
                        downloadUrl = ref.downloadUrl,
                        fileName = ref.sanitizedFileName,
                        mimeType = ref.mimeType,
                        fileSizeBytes = ref.fileSizeBytes
                    )
                    SubmissionMediaUploadResult.Success(ref)
                }
            }
        }

        override fun cancelActiveUpload(): Boolean {
            _uploadState.value = SubmissionUploadState.Cancelled("Upload cancelled.")
            return true
        }

        override fun resetState() {
            _uploadState.value = SubmissionUploadState.Idle
        }
    }
}
