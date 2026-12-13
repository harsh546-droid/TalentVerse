package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.admin.AdminAccessDescriptor
import com.example.data.admin.AdminCompetitionValidator
import com.example.data.admin.CompetitionLocalStore
import com.example.data.admin.VerifiedAdminAccessFactory
import com.example.data.auth.AuthenticatedUser
import com.example.data.auth.FirestoreUserProfile
import com.example.data.auth.FirestoreUserProfileRepository
import com.example.data.auth.UserProfileCloudRepository
import com.example.data.firebase.FirebaseSubmissionStorageService
import com.example.data.firebase.FirestoreAdminAuditLogDocument
import com.example.data.firebase.FirestoreArtworkDocument
import com.example.data.firebase.FirestoreCertificateDocument
import com.example.data.firebase.FirestoreCommunityAndMembershipMappers
import com.example.data.firebase.FirestoreCommunityDelegate
import com.example.data.firebase.FirestoreCompetitionDocument
import com.example.data.firebase.FirestoreLeaderboardDocument
import com.example.data.firebase.FirestoreMembershipDocument
import com.example.data.firebase.FirestoreMembershipHistoryDocument
import com.example.data.firebase.FirestoreNotificationDocument
import com.example.data.firebase.FirestoreRegistrationDocument
import com.example.data.firebase.FirestoreSubmissionAndAdminDelegate
import com.example.data.firebase.FirestoreSubmissionDocument
import com.example.data.firebase.FirestoreTalentVerseMappers
import com.example.data.firebase.FirestoreWinnerDocument
import com.example.data.firebase.OperationType
import com.example.data.firebase.SubmissionMediaUploader
import com.example.data.firebase.SubmissionUploadState
import com.example.data.firebase.TalentVerseFirestoreCollections
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AchievementCertificate
import com.example.data.model.AdminActionResult
import com.example.data.model.AdminAuditLogRecord
import com.example.data.model.AdminCompetitionDraft
import com.example.data.model.AdminCompetitionSaveResult
import com.example.data.model.AppNotification
import com.example.data.model.AudioSubmissionRequest
import com.example.data.model.AudioSubmissionResult
import com.example.data.model.CommunityArtworkItem
import com.example.data.model.Competition
import com.example.data.model.CompetitionCategory
import com.example.data.model.CompetitionDetailUiState
import com.example.data.model.CompetitionRegistration
import com.example.data.model.CompetitionStatus
import com.example.data.model.CompetitionsLoadState
import com.example.data.model.CreatorProfile
import com.example.data.model.DrawingSubmissionRequest
import com.example.data.model.DrawingSubmissionResult
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MembershipStatusSummary
import com.example.data.model.MembershipTier
import com.example.data.model.NotificationPreferences
import com.example.data.model.ProfileThemePreset
import com.example.data.model.PublicArtistProfile
import com.example.data.model.PushDeliveryMode
import com.example.data.model.PushNotificationStatus
import com.example.data.model.RegistrationRequest
import com.example.data.model.RegistrationStatus
import com.example.data.model.RegistrationSubmitResult
import com.example.data.model.SubmissionStatus
import com.example.data.model.UserSubmission
import com.example.data.model.WinnerEntry
import com.example.data.registration.RegistrationLocalStore
import com.example.data.registration.RegistrationValidator
import com.example.data.submission.LocalFileSubmissionStore
import com.example.data.submission.SubmissionLocalStore
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Phase 4 Firestore-backed implementation of [TalentVerseRepository].
 *
 * Connects User Profiles (`users/{uid}`), Competitions (`competitions/{competitionId}`),
 * and Registrations (`registrations/{competitionId}_{uid}`) to Cloud Firestore while
 * delegating Phase 5+ features (submissions, winners, leaderboard, artworks, local notifications,
 * ads, Play Billing) to [localDelegate] and preserving existing local stores during migration.
 *
 * Security invariants:
 * - Always uses the named Firestore database from `firebase_applet_config.xml`.
 * - Non-admin competition queries always filter `published == true` to match `firestore.rules`.
 * - Registration queries always filter `userId == uid` to match `firestore.rules`.
 * - Never weakens security rules: non-admin registration creates `/registrations/{competitionId}_{uid}`
 *   inside a Firestore transaction checking competition status/deadline/slots and duplicate existence,
 *   without mutating protected `/competitions` fields (atomic slot decrement requires a server-side
 *   Cloud Function / Admin SDK trigger).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FirestoreTalentVerseRepository(
    private val authenticatedUser: AuthenticatedUser,
    private val localDelegate: TalentVerseRepository,
    private val db: FirebaseFirestore,
    private val cloudProfileRepository: UserProfileCloudRepository,
    private val mediaUploader: SubmissionMediaUploader? = null,
    private val competitionCacheStore: CompetitionLocalStore? = null,
    private val registrationCacheStore: RegistrationLocalStore? = null,
    private val submissionCacheStore: SubmissionLocalStore? = null,
    private val auth: FirebaseAuth = Firebase.auth,
    initialCloudProfile: FirestoreUserProfile? = null,
    initialSyncWarning: String? = null,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) : TalentVerseRepository by localDelegate {

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _cloudSyncWarning = MutableStateFlow(initialSyncWarning)
    val cloudSyncWarning: StateFlow<String?> = _cloudSyncWarning.asStateFlow()

    private val _isVerifiedAdmin = MutableStateFlow(isBootstrappedOwnerEmail(authenticatedUser))
    val isVerifiedAdmin: StateFlow<Boolean> = _isVerifiedAdmin.asStateFlow()

    val adminAccessDescriptor: StateFlow<AdminAccessDescriptor> = _isVerifiedAdmin
        .map { VerifiedAdminAccessFactory.descriptorFor(it) }
        .stateIn(
            scope = repoScope,
            started = SharingStarted.Eagerly,
            initialValue = VerifiedAdminAccessFactory.descriptorFor(_isVerifiedAdmin.value)
        )

    private val idleUploadState = MutableStateFlow<SubmissionUploadState>(SubmissionUploadState.Idle)
    override val submissionUploadState: StateFlow<SubmissionUploadState>
        get() = mediaUploader?.uploadState ?: idleUploadState

    private val communityDelegate: FirestoreCommunityDelegate by lazy {
        FirestoreCommunityDelegate(
            db = db,
            currentSignedInUidProvider = ::currentSignedInUid,
            expectedAuthenticatedUid = authenticatedUser.uid,
            isVerifiedAdminProvider = { _isVerifiedAdmin.value },
            recordAuditLog = { adminUid, actionType, targetCollection, targetDocumentId, summary, targetUserId ->
                submissionAndAdminDelegate?.recordAuditLog(
                    adminUid = adminUid,
                    actionType = actionType,
                    targetCollection = targetCollection,
                    targetDocumentId = targetDocumentId,
                    summary = summary,
                    targetUserId = targetUserId
                )
            },
            clockMillis = clockMillis
        )
    }

    private val submissionAndAdminDelegate: FirestoreSubmissionAndAdminDelegate? by lazy {
        mediaUploader?.let { uploader ->
            FirestoreSubmissionAndAdminDelegate(
                db = db,
                mediaUploader = uploader,
                submissionCacheStore = submissionCacheStore,
                currentSignedInUidProvider = ::currentSignedInUid,
                expectedAuthenticatedUid = authenticatedUser.uid,
                isVerifiedAdminProvider = { _isVerifiedAdmin.value },
                onDispatchNotification = { recipientUid, type, title, message, competitionId, category, opensProfileTab ->
                    communityDelegate.dispatchAdminNotification(
                        recipientUserId = recipientUid,
                        type = type,
                        title = title,
                        message = message,
                        targetCompetitionId = competitionId,
                        targetCategory = category,
                        opensProfileTab = opensProfileTab
                    )
                },
                clockMillis = clockMillis
            )
        }
    }

    private val _competitionsLoadState = MutableStateFlow<CompetitionsLoadState>(CompetitionsLoadState.Loading)
    override val competitionsLoadState: Flow<CompetitionsLoadState> = _competitionsLoadState.asStateFlow()

    private val _competitionsRefreshTick = MutableStateFlow(0)

    // Single shared snapshot listener for User Profile (`users/{uid}`)
    private val cloudProfileState: StateFlow<FirestoreUserProfile?> =
        cloudProfileRepository.observeUserProfile(authenticatedUser.uid)
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing Firestore user profile", rootError)
                _cloudSyncWarning.value = friendlyFirestoreMessage(
                    rootError,
                    "Unable to refresh cloud profile right now. Showing local studio profile."
                )
                emit(initialCloudProfile)
            }
            .stateIn(
                scope = repoScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = initialCloudProfile
            )

    // Single shared snapshot listener for User Certificates (`certificates` where userId == uid)
    private val cloudUserCertificatesState: StateFlow<List<AchievementCertificate>> =
        db.collection(TalentVerseFirestoreCollections.CERTIFICATES)
            .whereEqualTo("userId", authenticatedUser.uid)
            .snapshots()
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { doc ->
                        doc.toObject(
                            FirestoreCertificateDocument::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.let(FirestoreTalentVerseMappers::toDomainCertificate)
                    }
            }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                if (rootError is Exception && isCurrentUserMatching()) {
                    handleFirestoreError(
                        rootError,
                        OperationType.LIST,
                        TalentVerseFirestoreCollections.CERTIFICATES
                    )
                }
                emit(emptyList())
            }
            .stateIn(
                scope = repoScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyList()
            )

    override val certificates: Flow<List<AchievementCertificate>> =
        cloudUserCertificatesState.map { list -> list.filterNot { it.isRevoked } }

    // Single shared snapshot listener for Server-Verified Premium Membership (`/memberships/{uid}`)
    private val cloudMembershipDocState: StateFlow<FirestoreMembershipDocument?> =
        db.collection(TalentVerseFirestoreCollections.MEMBERSHIPS)
            .document(authenticatedUser.uid)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) {
                    null
                } else {
                    snapshot.toObject(
                        FirestoreMembershipDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                if (rootError is Exception && isCurrentUserMatching()) {
                    handleFirestoreError(
                        rootError,
                        OperationType.GET,
                        "${TalentVerseFirestoreCollections.MEMBERSHIPS}/${authenticatedUser.uid}"
                    )
                }
                emit(null)
            }
            .stateIn(
                scope = repoScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = null
            )

    // Read-only server-written billing & renewal history (`/memberships/{uid}/history`)
    private val cloudMembershipHistoryState: StateFlow<List<FirestoreMembershipHistoryDocument>> =
        db.collection(TalentVerseFirestoreCollections.MEMBERSHIPS)
            .document(authenticatedUser.uid)
            .collection(TalentVerseFirestoreCollections.MEMBERSHIP_HISTORY_SUBCOLLECTION)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreMembershipHistoryDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(
                scope = repoScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyList()
            )

    private val cloudMembershipStatusState: StateFlow<MembershipStatusSummary> = combine(
        cloudMembershipDocState,
        cloudMembershipHistoryState
    ) { doc, historyDocs ->
        FirestoreCommunityAndMembershipMappers.toMembershipStatusSummary(
            doc = doc,
            historyDocs = historyDocs,
            nowMillis = clockMillis()
        )
    }.stateIn(
        scope = repoScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = MembershipStatusSummary()
    )

    override val membershipStatus: Flow<MembershipStatusSummary> = cloudMembershipStatusState

    override val profile: Flow<CreatorProfile> = combine(
        localDelegate.profile,
        cloudProfileState,
        cloudUserCertificatesState,
        cloudMembershipStatusState
    ) { localProfile, cloudProfile, cloudCerts, membershipSummary ->
        val merged = FirestoreTalentVerseMappers.mergeProfileWithCloudAccount(
            local = localProfile,
            authUser = authenticatedUser,
            cloud = cloudProfile
        )
        val cloudCertIds = cloudCerts.map { it.id }.toSet()
        val activeCloudCerts = cloudCerts.filterNot { it.isRevoked }
        val preservedLocalCerts = merged.certificates.filterNot { it.id in cloudCertIds }
        val requestedTheme = cloudProfile?.resolvedProfileTheme() ?: ProfileThemePreset.CLASSIC_STUDIO
        val effectiveTheme = if (membershipSummary.isActivePremium || !requestedTheme.isPremiumExclusive) {
            requestedTheme
        } else {
            ProfileThemePreset.CLASSIC_STUDIO
        }
        merged.copy(
            membershipTier = membershipSummary.effectiveTier,
            selectedProfileTheme = effectiveTheme,
            certificates = activeCloudCerts + preservedLocalCerts
        )
    }

    override val notificationPreferences: Flow<NotificationPreferences> = combine(
        localDelegate.notificationPreferences,
        cloudProfileState
    ) { localPrefs, cloudProfile ->
        cloudProfile?.resolvedNotificationPreferences() ?: localPrefs
    }

    // Single shared snapshot listener for Competitions (`competitions`)
    private val cloudCompetitionsState: StateFlow<List<Competition>> = combine(
        _isVerifiedAdmin,
        _competitionsRefreshTick
    ) { adminVerified, _ -> adminVerified }
        .flatMapLatest { adminVerified ->
            _competitionsLoadState.value = CompetitionsLoadState.Loading
            val query = if (adminVerified) {
                db.collection(TalentVerseFirestoreCollections.COMPETITIONS)
            } else {
                db.collection(TalentVerseFirestoreCollections.COMPETITIONS)
                    .whereEqualTo("published", true)
            }
            query.snapshots()
                .map { snapshot ->
                    val now = clockMillis()
                    val mapped = snapshot.documents
                        .mapNotNull { doc ->
                            doc.toObject(
                                FirestoreCompetitionDocument::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )?.let { dto ->
                                FirestoreTalentVerseMappers.toDomainCompetition(dto, now)
                            }
                        }
                        .sortedByDescending { it.createdAtEpochMillis }

                    if (mapped.isNotEmpty()) {
                        // Mirror cloud competitions locally without deleting pre-existing data if empty
                        competitionCacheStore?.saveCompetitions(mapped)
                        _competitionsLoadState.value = CompetitionsLoadState.Ready
                    } else {
                        _competitionsLoadState.value = CompetitionsLoadState.Empty
                    }
                    mapped
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    if (rootError is Exception && isCurrentUserMatching()) {
                        handleFirestoreError(
                            rootError,
                            OperationType.LIST,
                            TalentVerseFirestoreCollections.COMPETITIONS
                        )
                    }
                    val cached = competitionCacheStore?.loadCompetitions().orEmpty()
                    if (cached.isNotEmpty()) {
                        _cloudSyncWarning.value = friendlyFirestoreMessage(
                            rootError,
                            "Offline mode: showing cached competitions."
                        )
                        _competitionsLoadState.value = CompetitionsLoadState.Ready
                        emit(cached)
                    } else {
                        _competitionsLoadState.value = CompetitionsLoadState.Error(
                            friendlyFirestoreMessage(
                                rootError,
                                "Unable to load competitions from Firestore. Please retry."
                            )
                        )
                        emit(emptyList())
                    }
                }
        }
        .stateIn(
            scope = repoScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    override val competitions: Flow<List<Competition>> = cloudCompetitionsState

    // Single shared snapshot listener for User Registrations (`registrations` where userId == uid)
    private val cloudRegistrationsState: StateFlow<List<CompetitionRegistration>> =
        db.collection(TalentVerseFirestoreCollections.REGISTRATIONS)
            .whereEqualTo("userId", authenticatedUser.uid)
            .snapshots()
            .map { snapshot ->
                val mapped = snapshot.documents
                    .mapNotNull { doc ->
                        doc.toObject(
                            FirestoreRegistrationDocument::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.let(FirestoreTalentVerseMappers::toDomainRegistration)
                    }
                    .sortedByDescending { it.registeredAtEpochMillis }
                if (mapped.isNotEmpty()) {
                    registrationCacheStore?.saveRegistrations(mapped)
                }
                mapped
            }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                if (rootError is Exception && isCurrentUserMatching()) {
                    handleFirestoreError(
                        rootError,
                        OperationType.LIST,
                        TalentVerseFirestoreCollections.REGISTRATIONS
                    )
                }
                val cached = registrationCacheStore?.loadRegistrations().orEmpty()
                _cloudSyncWarning.value = friendlyFirestoreMessage(
                    rootError,
                    "Unable to sync registrations right now."
                )
                emit(cached)
            }
            .stateIn(
                scope = repoScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyList()
            )

    override val registrations: Flow<List<CompetitionRegistration>> = cloudRegistrationsState

    // Single shared snapshot listener for User's Own Submissions (`submissions` where userId == uid)
    private val cloudUserSubmissionsState: StateFlow<List<UserSubmission>> =
        db.collection(TalentVerseFirestoreCollections.SUBMISSIONS)
            .whereEqualTo("userId", authenticatedUser.uid)
            .snapshots()
            .map { snapshot ->
                val mapped = snapshot.documents
                    .mapNotNull { doc ->
                        doc.toObject(
                            FirestoreSubmissionDocument::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.let(FirestoreTalentVerseMappers::toDomainSubmission)
                    }
                    .sortedByDescending { it.submittedAtEpochMillis }
                if (mapped.isNotEmpty()) {
                    submissionCacheStore?.saveSubmissions(mapped)
                }
                mapped
            }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                if (rootError is Exception && isCurrentUserMatching()) {
                    handleFirestoreError(
                        rootError,
                        OperationType.LIST,
                        TalentVerseFirestoreCollections.SUBMISSIONS
                    )
                }
                val cached = submissionCacheStore?.loadSubmissions().orEmpty()
                _cloudSyncWarning.value = friendlyFirestoreMessage(
                    rootError,
                    "Unable to sync submissions right now."
                )
                emit(cached)
            }
            .stateIn(
                scope = repoScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyList()
            )

    override val submissions: Flow<List<UserSubmission>> = cloudUserSubmissionsState

    // Verified Admin snapshot listener for ALL Registrations across participants
    private val cloudAdminRegistrationsState: StateFlow<List<CompetitionRegistration>> =
        _isVerifiedAdmin.flatMapLatest { adminVerified ->
            if (!adminVerified) {
                flowOf(emptyList())
            } else {
                db.collection(TalentVerseFirestoreCollections.REGISTRATIONS)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.documents
                            .mapNotNull { doc ->
                                doc.toObject(
                                    FirestoreRegistrationDocument::class.java,
                                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                )?.let(FirestoreTalentVerseMappers::toDomainRegistration)
                            }
                            .sortedByDescending { it.registeredAtEpochMillis }
                    }
                    .catch { error ->
                        val firestoreError = unwrapFirestoreException(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }.stateIn(
            scope = repoScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    override val adminRegistrations: Flow<List<CompetitionRegistration>> = cloudAdminRegistrationsState

    // Verified Admin snapshot listener for ALL Submissions across participants
    private val cloudAdminSubmissionsState: StateFlow<List<UserSubmission>> =
        _isVerifiedAdmin.flatMapLatest { adminVerified ->
            if (!adminVerified) {
                flowOf(emptyList())
            } else {
                db.collection(TalentVerseFirestoreCollections.SUBMISSIONS)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.documents
                            .mapNotNull { doc ->
                                doc.toObject(
                                    FirestoreSubmissionDocument::class.java,
                                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                )?.let(FirestoreTalentVerseMappers::toDomainSubmission)
                            }
                            .sortedByDescending { it.submittedAtEpochMillis }
                    }
                    .catch { error ->
                        val firestoreError = unwrapFirestoreException(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }.stateIn(
            scope = repoScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    override val adminSubmissions: Flow<List<UserSubmission>> = cloudAdminSubmissionsState

    // Verified Admin snapshot listener for ALL Certificates
    private val cloudAdminCertificatesState: StateFlow<List<AchievementCertificate>> =
        _isVerifiedAdmin.flatMapLatest { adminVerified ->
            if (!adminVerified) {
                flowOf(emptyList())
            } else {
                db.collection(TalentVerseFirestoreCollections.CERTIFICATES)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.documents
                            .mapNotNull { doc ->
                                doc.toObject(
                                    FirestoreCertificateDocument::class.java,
                                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                )?.let(FirestoreTalentVerseMappers::toDomainCertificate)
                            }
                    }
                    .catch { error ->
                        val firestoreError = unwrapFirestoreException(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }.stateIn(
            scope = repoScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    override val adminCertificates: Flow<List<AchievementCertificate>> = cloudAdminCertificatesState

    // Verified Admin snapshot listener for Immutable Admin Audit Trail
    private val cloudAdminAuditLogsState: StateFlow<List<AdminAuditLogRecord>> =
        _isVerifiedAdmin.flatMapLatest { adminVerified ->
            if (!adminVerified) {
                flowOf(emptyList())
            } else {
                db.collection(TalentVerseFirestoreCollections.ADMIN_AUDIT_LOGS)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.documents
                            .mapNotNull { doc ->
                                doc.toObject(
                                    FirestoreAdminAuditLogDocument::class.java,
                                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                                )?.let(FirestoreTalentVerseMappers::toDomainAuditLog)
                            }
                            .sortedByDescending { it.createdAtEpochMillis }
                            .take(40)
                    }
                    .catch { error ->
                        val firestoreError = unwrapFirestoreException(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }.stateIn(
            scope = repoScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    override val adminAuditLogs: Flow<List<AdminAuditLogRecord>> = cloudAdminAuditLogsState

    // =========================================================================
    // Phase 6 Live Cloud Listeners: Winners, Leaderboard, Notifications, Artworks
    // =========================================================================

    private val cloudWinnersState: StateFlow<List<WinnerEntry>> =
        combine(_isVerifiedAdmin, cloudCompetitionsState) { adminVerified, competitions ->
            adminVerified to competitions.associate { it.id to it.title }
        }.flatMapLatest { (adminVerified, compTitles) ->
            val query = if (adminVerified) {
                db.collection(TalentVerseFirestoreCollections.WINNERS)
            } else {
                db.collection(TalentVerseFirestoreCollections.WINNERS)
                    .whereEqualTo("published", true)
            }
            query.snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { doc ->
                            doc.toObject(
                                FirestoreWinnerDocument::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )?.takeIf { it.published || adminVerified }
                                ?.let { dto ->
                                    FirestoreCommunityAndMembershipMappers.toDomainWinner(dto, compTitles)
                                }
                        }
                        .sortedWith(
                            compareByDescending<WinnerEntry> { it.createdAtEpochMillis }
                                .thenBy { it.rank }
                        )
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    if (rootError is Exception && isCurrentUserMatching()) {
                        handleFirestoreError(rootError, OperationType.LIST, TalentVerseFirestoreCollections.WINNERS)
                    }
                    emit(emptyList())
                }
        }.stateIn(
            scope = repoScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    override val winners: Flow<List<WinnerEntry>> = cloudWinnersState

    private val cloudLeaderboardState: StateFlow<List<LeaderboardEntry>> =
        _isVerifiedAdmin.flatMapLatest { adminVerified ->
            val query = if (adminVerified) {
                db.collection(TalentVerseFirestoreCollections.LEADERBOARD)
            } else {
                db.collection(TalentVerseFirestoreCollections.LEADERBOARD)
                    .whereEqualTo("publicVisible", true)
            }
            query.snapshots()
                .map { snapshot ->
                    val dtos = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            FirestoreLeaderboardDocument::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                    FirestoreCommunityAndMembershipMappers.rankCloudLeaderboard(dtos)
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    if (rootError is Exception && isCurrentUserMatching()) {
                        handleFirestoreError(rootError, OperationType.LIST, TalentVerseFirestoreCollections.LEADERBOARD)
                    }
                    emit(emptyList())
                }
        }.stateIn(
            scope = repoScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    override val leaderboardEntries: Flow<List<LeaderboardEntry>> = cloudLeaderboardState

    private val cloudNotificationsState: StateFlow<List<AppNotification>> =
        db.collection(TalentVerseFirestoreCollections.NOTIFICATIONS)
            .whereEqualTo("userId", authenticatedUser.uid)
            .snapshots()
            .map { snapshot ->
                val now = clockMillis()
                snapshot.documents
                    .mapNotNull { doc ->
                        doc.toObject(
                            FirestoreNotificationDocument::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.let { dto ->
                            FirestoreCommunityAndMembershipMappers.toDomainNotification(dto, now)
                        }
                    }
                    .sortedByDescending { it.createdAtEpochMillis }
            }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                if (rootError is Exception && isCurrentUserMatching()) {
                    handleFirestoreError(rootError, OperationType.LIST, TalentVerseFirestoreCollections.NOTIFICATIONS)
                }
                emit(emptyList())
            }
            .stateIn(
                scope = repoScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyList()
            )

    override val notifications: Flow<List<AppNotification>> = cloudNotificationsState

    private val _cloudLikedArtworkIds = MutableStateFlow<Set<String>>(emptySet())
    override val likedArtworkIds: Flow<Set<String>> = _cloudLikedArtworkIds.asStateFlow()

    private val cloudArtworksState: StateFlow<List<CommunityArtworkItem>> =
        _isVerifiedAdmin.flatMapLatest { adminVerified ->
            val query = if (adminVerified) {
                db.collection(TalentVerseFirestoreCollections.ARTWORKS)
            } else {
                db.collection(TalentVerseFirestoreCollections.ARTWORKS)
                    .whereEqualTo("published", true)
            }
            query.snapshots()
                .map { snapshot ->
                    val now = clockMillis()
                    val items = snapshot.documents
                        .mapNotNull { doc ->
                            doc.toObject(
                                FirestoreArtworkDocument::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )?.takeIf { it.published || adminVerified }
                                ?.let { dto ->
                                    FirestoreCommunityAndMembershipMappers.toDomainArtwork(dto, now)
                                }
                        }
                        .sortedByDescending { it.createdAtEpochMillis }

                    val ids = items.map { it.id }
                    if (ids.isNotEmpty()) {
                        repoScope.launch {
                            val liked = communityDelegate.fetchLikedArtworkIds(ids)
                            _cloudLikedArtworkIds.value = _cloudLikedArtworkIds.value + liked
                        }
                    }
                    items
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    if (rootError is Exception && isCurrentUserMatching()) {
                        handleFirestoreError(rootError, OperationType.LIST, TalentVerseFirestoreCollections.ARTWORKS)
                    }
                    emit(emptyList())
                }
        }.stateIn(
            scope = repoScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    override val communityArtworks: Flow<List<CommunityArtworkItem>> = cloudArtworksState

    override val publicArtists: Flow<List<PublicArtistProfile>> = combine(
        cloudLeaderboardState,
        cloudWinnersState,
        cloudArtworksState
    ) { leaderboard, winners, artworks ->
        FirestoreCommunityAndMembershipMappers.derivePublicArtistsFromCloud(
            leaderboard = leaderboard,
            winners = winners,
            artworks = artworks
        )
    }

    init {
        verifyAdminStatusFromServer()
    }

    private fun verifyAdminStatusFromServer() {
        val uid = authenticatedUser.uid
        if (uid.isBlank()) return
        repoScope.launch {
            val ownerVerified = isBootstrappedOwnerEmail(authenticatedUser)
            val markerExists = runCatching {
                val snap = db.collection(TalentVerseFirestoreCollections.ADMINS)
                    .document(uid)
                    .get()
                    .await()
                snap.exists()
            }.getOrDefault(false)
            _isVerifiedAdmin.value = ownerVerified || markerExists
        }
    }

    override fun observeCompetitionDetail(competitionId: String): Flow<CompetitionDetailUiState> {
        return combine(cloudCompetitionsState, _competitionsLoadState) { list, loadState ->
            when (loadState) {
                is CompetitionsLoadState.Loading -> CompetitionDetailUiState.Loading
                is CompetitionsLoadState.Error -> CompetitionDetailUiState.Error(loadState.message)
                is CompetitionsLoadState.Empty -> CompetitionDetailUiState.Empty(
                    "No competitions are currently published."
                )
                is CompetitionsLoadState.Ready -> {
                    if (competitionId.isBlank()) {
                        CompetitionDetailUiState.Error("Invalid competition reference.")
                    } else {
                        val found = list.firstOrNull { it.id == competitionId }
                        if (found != null) {
                            CompetitionDetailUiState.Success(found)
                        } else {
                            CompetitionDetailUiState.Empty(
                                "This competition could not be found or is no longer listed."
                            )
                        }
                    }
                }
            }
        }
    }

    override suspend fun refreshCompetitions() {
        _competitionsLoadState.value = CompetitionsLoadState.Loading
        _competitionsRefreshTick.value += 1
    }

    override suspend fun registerForCompetition(
        request: RegistrationRequest
    ): RegistrationSubmitResult {
        // 1. Validate form fields before touching Firestore
        val formErrors = RegistrationValidator.validateForm(request)
        if (formErrors.hasErrors) {
            return RegistrationSubmitResult.ValidationFailed(formErrors)
        }

        val uid = currentSignedInUid()
            ?: return RegistrationSubmitResult.RegistrationUnavailable(
                "Please sign in with Google to register for competitions."
            )
        if (uid != authenticatedUser.uid) {
            return RegistrationSubmitResult.RegistrationUnavailable(
                "Account session changed. Please reload and try again."
            )
        }

        val regDocId = TalentVerseFirestoreCollections.deterministicRegistrationId(
            competitionId = request.competitionId,
            userId = uid
        )
        val compRef = db.collection(TalentVerseFirestoreCollections.COMPETITIONS)
            .document(request.competitionId)
        val regRef = db.collection(TalentVerseFirestoreCollections.REGISTRATIONS)
            .document(regDocId)
        val now = clockMillis()

        return try {
            val outcome = db.runTransaction { transaction ->
                val compSnap = transaction.get(compRef)
                if (!compSnap.exists()) {
                    return@runTransaction RegistrationTxOutcome.Unavailable(
                        "This competition could not be found."
                    )
                }
                val compDto = compSnap.toObject(
                    FirestoreCompetitionDocument::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: return@runTransaction RegistrationTxOutcome.Unavailable(
                    "Competition data is unavailable right now."
                )
                val competition = FirestoreTalentVerseMappers.toDomainCompetition(compDto, now)

                // Check deterministic registration doc inside transaction to prevent duplicates
                val existingRegSnap = transaction.get(regRef)
                if (existingRegSnap.exists()) {
                    val existingDto = existingRegSnap.toObject(
                        FirestoreRegistrationDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    val existing = existingDto?.let(FirestoreTalentVerseMappers::toDomainRegistration)
                        ?: CompetitionRegistration(
                            registrationId = regDocId,
                            competitionId = competition.id,
                            competitionName = competition.title,
                            competitionCategory = competition.category,
                            competitionTopic = competition.topic,
                            participantName = request.participantName.trim(),
                            emailAddress = request.emailAddress.trim(),
                            phoneNumber = request.phoneNumber.trim(),
                            registrationDateLabel = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(now)),
                            registeredAtEpochMillis = now,
                            submissionDeadline = competition.submissionDeadline,
                            status = RegistrationStatus.CONFIRMED,
                            rulesAccepted = true
                        )
                    return@runTransaction RegistrationTxOutcome.Duplicate(existing)
                }

                // Validate published state, competition status, registration deadline, and slots
                if (!competition.isPublished) {
                    return@runTransaction RegistrationTxOutcome.Unavailable(
                        "This competition is not currently open for public registration."
                    )
                }
                if (competition.status != CompetitionStatus.REGISTRATION_OPEN) {
                    return@runTransaction RegistrationTxOutcome.Unavailable(
                        "Registration is currently closed (${competition.status.label})."
                    )
                }
                val eligibilityIssue = RegistrationValidator.checkCompetitionEligibility(
                    competition = competition,
                    existingRegistrations = emptyList(),
                    nowMillis = now
                )
                if (eligibilityIssue is RegistrationSubmitResult.RegistrationUnavailable) {
                    return@runTransaction RegistrationTxOutcome.Unavailable(eligibilityIssue.reason)
                }

                // Strictly write ONLY /registrations/{competitionId}_{uid}.
                // Protected /competitions/{competitionId}.availableSlots must be decremented
                // by a trusted backend Cloud Function (Admin SDK) so rules are never weakened.
                val payload = FirestoreTalentVerseMappers.toRegistrationCreatePayload(
                    uid = uid,
                    competition = competition,
                    participantName = request.participantName,
                    emailAddress = request.emailAddress,
                    phoneNumber = request.phoneNumber,
                    rulesAccepted = request.rulesAccepted
                )
                transaction.set(regRef, payload)

                val confirmed = CompetitionRegistration(
                    registrationId = regDocId,
                    competitionId = competition.id,
                    competitionName = competition.title,
                    competitionCategory = competition.category,
                    competitionTopic = competition.topic,
                    participantName = request.participantName.trim(),
                    emailAddress = request.emailAddress.trim(),
                    phoneNumber = request.phoneNumber.trim(),
                    registrationDateLabel = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(now)),
                    registeredAtEpochMillis = now,
                    submissionDeadline = competition.submissionDeadline,
                    status = RegistrationStatus.CONFIRMED,
                    rulesAccepted = request.rulesAccepted
                )
                RegistrationTxOutcome.Created(confirmed)
            }.await()

            when (outcome) {
                is RegistrationTxOutcome.Created -> {
                    val updatedCache = listOf(outcome.registration) +
                        cloudRegistrationsState.value.filterNot { it.registrationId == outcome.registration.registrationId }
                    registrationCacheStore?.saveRegistrations(updatedCache)
                    RegistrationSubmitResult.Success(outcome.registration)
                }
                is RegistrationTxOutcome.Duplicate -> {
                    RegistrationSubmitResult.DuplicateRegistration(outcome.existing)
                }
                is RegistrationTxOutcome.Unavailable -> {
                    RegistrationSubmitResult.RegistrationUnavailable(outcome.reason)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                OperationType.CREATE,
                "${TalentVerseFirestoreCollections.REGISTRATIONS}/$regDocId"
            )
            RegistrationSubmitResult.RegistrationUnavailable(
                friendlyFirestoreMessage(
                    e,
                    "Unable to complete registration right now. Please verify your connection and try again."
                )
            )
        }
    }

    override fun cancelActiveUpload(): Boolean = mediaUploader?.cancelActiveUpload() ?: false

    override fun resetUploadState() {
        mediaUploader?.resetState()
    }

    override suspend fun submitDrawingArtwork(
        request: DrawingSubmissionRequest
    ): DrawingSubmissionResult {
        val delegate = submissionAndAdminDelegate
            ?: return localDelegate.submitDrawingArtwork(request)
        return delegate.submitDrawingArtwork(
            request = request,
            cachedSubmissions = cloudUserSubmissionsState.value
        )
    }

    override suspend fun submitAudioEntry(
        request: AudioSubmissionRequest
    ): AudioSubmissionResult {
        val delegate = submissionAndAdminDelegate
            ?: return localDelegate.submitAudioEntry(request)
        return delegate.submitAudioEntry(
            request = request,
            cachedSubmissions = cloudUserSubmissionsState.value
        )
    }

    override suspend fun reviewSubmission(
        submissionId: String,
        newStatus: SubmissionStatus,
        rejectionReason: String?
    ): AdminActionResult {
        val delegate = submissionAndAdminDelegate
            ?: return AdminActionResult.Error("Cloud review service is unavailable.")
        return delegate.reviewSubmission(
            submissionId = submissionId,
            newStatus = newStatus,
            rejectionReason = rejectionReason
        )
    }

    override suspend fun issueCertificate(
        userId: String,
        competitionId: String,
        submissionId: String?,
        recipientName: String?,
        title: String,
        badgeLabel: String
    ): AdminActionResult {
        val delegate = submissionAndAdminDelegate
            ?: return AdminActionResult.Error("Cloud certificate service is unavailable.")
        return delegate.issueCertificate(
            userId = userId,
            competitionId = competitionId,
            submissionId = submissionId,
            recipientName = recipientName,
            title = title,
            badgeLabel = badgeLabel
        )
    }

    override suspend fun setCertificateRevoked(
        certificateId: String,
        revoked: Boolean
    ): AdminActionResult {
        val delegate = submissionAndAdminDelegate
            ?: return AdminActionResult.Error("Cloud certificate service is unavailable.")
        return delegate.setCertificateRevoked(
            certificateId = certificateId,
            revoked = revoked
        )
    }

    override suspend fun updateProfile(
        displayName: String,
        bio: String,
        city: String,
        primaryDiscipline: CompetitionCategory,
        username: String?,
        creativeInterests: List<String>?,
        profileBannerTagline: String?
    ) {
        // Persist locally immediately for seamless offline UX
        localDelegate.updateProfile(
            displayName = displayName,
            bio = bio,
            city = city,
            primaryDiscipline = primaryDiscipline,
            username = username,
            creativeInterests = creativeInterests,
            profileBannerTagline = profileBannerTagline
        )
        val currentCloud = cloudProfileState.value
        val result = cloudProfileRepository.updateProfileDetails(
            userId = authenticatedUser.uid,
            displayName = displayName,
            handle = username ?: currentCloud?.handle ?: "@creator",
            bio = bio,
            city = city,
            primaryDiscipline = primaryDiscipline,
            profileBannerTagline = profileBannerTagline ?: currentCloud?.profileBannerTagline.orEmpty(),
            creativeInterests = creativeInterests ?: currentCloud?.creativeInterests.orEmpty()
        )
        result.fold(
            onSuccess = { _cloudSyncWarning.value = null },
            onFailure = { err ->
                _cloudSyncWarning.value = friendlyFirestoreMessage(
                    err,
                    "Saved locally. Cloud profile sync will retry when online."
                )
            }
        )
    }

    override suspend fun updateProfileAvatar(sourceUri: String?) {
        localDelegate.updateProfileAvatar(sourceUri)
        val trimmed = sourceUri?.trim()
        // Only write HTTPS image URLs or explicit clear to Firestore photoUrl;
        // device-local URIs remain persisted locally until Firebase Storage upload is wired.
        if (trimmed == null || trimmed.startsWith("https://")) {
            val result = cloudProfileRepository.updateProfilePhotoUrl(authenticatedUser.uid, trimmed)
            result.onFailure { err ->
                _cloudSyncWarning.value = friendlyFirestoreMessage(
                    err,
                    "Avatar saved locally. Cloud photo sync failed."
                )
            }
        }
    }

    override suspend fun updateNotificationPreferences(preferences: NotificationPreferences) {
        localDelegate.updateNotificationPreferences(preferences)
        val result = cloudProfileRepository.updateNotificationPreferences(
            userId = authenticatedUser.uid,
            preferences = preferences
        )
        result.fold(
            onSuccess = { _cloudSyncWarning.value = null },
            onFailure = { err ->
                _cloudSyncWarning.value = friendlyFirestoreMessage(
                    err,
                    "Notification preferences saved locally. Cloud sync will retry when online."
                )
            }
        )
    }

    override fun currentPushNotificationStatus(): PushNotificationStatus = PushNotificationStatus(
        mode = PushDeliveryMode.FCM_PRODUCTION,
        isFcmConnected = true,
        subscribedFcmTopics = listOf("user_${authenticatedUser.uid}"),
        bannerTitle = "FCM Device Sync & Cloud Notifications Active",
        bannerDetail = "Your Notification Center syncs in real time with Cloud Firestore and registers this device's FCM token securely under your private account. Deploy the TalentVerse Cloud Functions module to send remote background push alerts."
    )

    override suspend fun markNotificationRead(notificationId: String) {
        communityDelegate.markNotificationRead(notificationId).onFailure { err ->
            _cloudSyncWarning.value = friendlyFirestoreMessage(err, "Unable to mark notification as read.")
        }
    }

    override suspend fun markAllNotificationsRead() {
        val unreadIds = cloudNotificationsState.value
            .filter { it.isUnread }
            .map { it.id }
        communityDelegate.markAllNotificationsRead(unreadIds).onFailure { err ->
            _cloudSyncWarning.value = friendlyFirestoreMessage(err, "Unable to mark all notifications as read.")
        }
    }

    override suspend fun deleteNotification(notificationId: String) {
        communityDelegate.deleteNotification(notificationId).onFailure { err ->
            _cloudSyncWarning.value = friendlyFirestoreMessage(err, "Unable to delete notification.")
        }
    }

    override suspend fun likeArtwork(artworkId: String): Boolean {
        if (artworkId in _cloudLikedArtworkIds.value) return false
        val liked = communityDelegate.likeArtwork(artworkId)
        if (liked) {
            _cloudLikedArtworkIds.value = _cloudLikedArtworkIds.value + artworkId
        }
        return liked
    }

    override suspend fun toggleWinnerApplause(winnerId: String) {
        // Keep applause reaction local-only so non-admin users never attempt writes to admin-only /winners.
        localDelegate.toggleWinnerApplause(winnerId)
    }

    override suspend fun selectProfileTheme(theme: ProfileThemePreset): Result<Unit> {
        val summary = cloudMembershipStatusState.value
        if (theme.isPremiumExclusive && !summary.isActivePremium) {
            return Result.failure(
                IllegalStateException(
                    "Exclusive profile themes require an active server-verified TalentVerse Premium membership (₹29/month)."
                )
            )
        }
        return cloudProfileRepository.updateSelectedProfileTheme(
            userId = authenticatedUser.uid,
            theme = theme
        ).onFailure { err ->
            _cloudSyncWarning.value = friendlyFirestoreMessage(
                err,
                "Unable to save profile theme. Exclusive themes require verified Premium status."
            )
        }
    }

    override suspend fun publishWinnerAnnouncement(
        competitionId: String,
        winnerName: String,
        entryTitle: String,
        summary: String
    ): AdminActionResult {
        val competition = cloudCompetitionsState.value.firstOrNull { it.id == competitionId }
            ?: return AdminActionResult.Error("Competition could not be found in Firestore.")
        val matchingSub = cloudAdminSubmissionsState.value.firstOrNull { sub ->
            sub.competitionId == competitionId &&
                sub.entryTitle.equals(entryTitle.trim(), ignoreCase = true)
        }
        val participantUids = cloudAdminRegistrationsState.value
            .filter { it.competitionId == competitionId }
            .mapNotNull { reg ->
                reg.registrationId.substringAfter("${competitionId}_", "").takeIf { it.isNotBlank() }
            }
            .toSet()

        return communityDelegate.publishWinnerAnnouncement(
            competition = competition,
            winnerName = winnerName,
            entryTitle = entryTitle,
            summary = summary,
            winnerUserId = matchingSub?.userId,
            imageUrl = matchingSub?.attachmentUri?.takeIf { it.startsWith("https://") },
            notifyUserIds = participantUids
        )
    }

    override suspend fun upsertLeaderboardEntry(
        userId: String,
        creatorName: String,
        creatorHandle: String,
        category: CompetitionCategory,
        score: Double,
        competitionsWon: Int,
        competitionsEntered: Int,
        certificatesCount: Int,
        city: String?,
        signatureWorkTitle: String?,
        membershipTier: MembershipTier,
        seasonLabel: String
    ): AdminActionResult {
        return communityDelegate.upsertLeaderboardEntry(
            userId = userId,
            creatorName = creatorName,
            creatorHandle = creatorHandle,
            category = category,
            score = score,
            competitionsWon = competitionsWon,
            competitionsEntered = competitionsEntered,
            certificatesCount = certificatesCount,
            city = city,
            signatureWorkTitle = signatureWorkTitle,
            membershipTier = membershipTier,
            seasonLabel = seasonLabel
        )
    }

    override suspend fun publishPlatformAnnouncement(
        title: String,
        message: String
    ): AdminActionResult {
        val knownParticipantUids = buildSet {
            cloudAdminSubmissionsState.value.mapNotNullTo(this) { it.userId?.takeIf { uid -> uid.isNotBlank() } }
            cloudAdminCertificatesState.value.mapNotNullTo(this) { it.userId?.takeIf { uid -> uid.isNotBlank() } }
            cloudLeaderboardState.value.mapNotNullTo(this) { it.userId?.takeIf { uid -> uid.isNotBlank() } }
            cloudWinnersState.value.mapNotNullTo(this) { it.userId?.takeIf { uid -> uid.isNotBlank() } }
        }
        return communityDelegate.publishPlatformAnnouncement(
            title = title,
            message = message,
            recipientUserIds = knownParticipantUids
        )
    }

    override suspend fun sendCompetitionAnnouncement(
        competitionId: String,
        title: String,
        message: String
    ): AdminActionResult {
        val competition = cloudCompetitionsState.value.firstOrNull { it.id == competitionId }
            ?: return AdminActionResult.Error("Competition could not be found in Firestore.")
        val recipientUids = cloudAdminRegistrationsState.value
            .filter { it.competitionId == competitionId }
            .mapNotNull { reg ->
                reg.registrationId.substringAfter("${competitionId}_", "").takeIf { it.isNotBlank() }
            }
            .toSet()
        return communityDelegate.sendCompetitionAnnouncement(
            competition = competition,
            title = title,
            message = message,
            recipientUserIds = recipientUids
        )
    }

    override suspend fun setArtworkFeatured(
        artworkId: String,
        featured: Boolean
    ): AdminActionResult = communityDelegate.setArtworkFeatured(artworkId, featured)

    override suspend fun setArtistFeatured(
        artistId: String,
        featured: Boolean
    ): AdminActionResult {
        if (!_isVerifiedAdmin.value) {
            return AdminActionResult.Error("Permission denied: Only verified admins can curate spotlights.")
        }
        val matchingArtwork = cloudArtworksState.value.firstOrNull { it.artistId == artistId }
        return if (matchingArtwork != null) {
            communityDelegate.setArtworkFeatured(matchingArtwork.id, featured)
        } else {
            AdminActionResult.Error(
                "Featured Artists are automatically derived from top Leaderboard ranks, Winners, and Featured Artworks in Firestore."
            )
        }
    }

    override suspend fun saveAdminCompetition(
        draft: AdminCompetitionDraft
    ): AdminCompetitionSaveResult {
        val uid = currentSignedInUid()
            ?: return AdminCompetitionSaveResult.Error("Sign in as a verified admin to manage competitions.")
        if (!_isVerifiedAdmin.value) {
            return AdminCompetitionSaveResult.Error(
                "Permission denied: Only verified admins can create or edit competitions."
            )
        }

        val existing = draft.id?.let { id -> cloudCompetitionsState.value.firstOrNull { it.id == id } }
        val occupiedSlots = existing?.registeredCount ?: 0
        val validationErrors = AdminCompetitionValidator.validateDraft(
            draft = draft,
            occupiedSlots = occupiedSlots,
            requirePublishChecks = draft.isPublished
        )
        if (validationErrors.hasErrors) {
            return AdminCompetitionSaveResult.ValidationFailed(validationErrors)
        }

        val generatedId = existing?.id ?: run {
            val prefix = when (draft.category) {
                CompetitionCategory.DRAWING -> "comp_draw"
                CompetitionCategory.SINGING -> "comp_sing"
                CompetitionCategory.STORYTELLING -> "comp_story"
                CompetitionCategory.VOICEOVER -> "comp_voice"
            }
            val suffix = UUID.randomUUID().toString().replace("-", "").take(8).lowercase(Locale.US)
            "${prefix}_$suffix"
        }

        val savedCompetition = AdminCompetitionValidator.buildCompetitionFromDraft(
            draft = draft,
            existing = existing,
            generatedId = generatedId,
            nowMillis = clockMillis(),
            persistedBannerUrl = draft.bannerImageUrl?.takeIf { it.startsWith("https://") }
        )

        val docRef = db.collection(TalentVerseFirestoreCollections.COMPETITIONS).document(generatedId)
        val path = "${TalentVerseFirestoreCollections.COMPETITIONS}/$generatedId"
        return try {
            val remoteSnap = docRef.get().await()
            if (!remoteSnap.exists()) {
                val payload = FirestoreTalentVerseMappers.toCompetitionCreatePayload(
                    competition = savedCompetition,
                    adminUid = uid
                )
                docRef.set(payload).await()
                submissionAndAdminDelegate?.recordAuditLog(
                    adminUid = uid,
                    actionType = "COMPETITION_CREATED",
                    targetCollection = TalentVerseFirestoreCollections.COMPETITIONS,
                    targetDocumentId = generatedId,
                    summary = "Created competition \"${savedCompetition.title}\" (${savedCompetition.category.shortTitle})"
                )
            } else {
                val origCreatedBy = remoteSnap.getString("createdBy")?.takeIf { it.isNotBlank() } ?: uid
                val origCreatedAt = remoteSnap.getTimestamp("createdAt")
                val payload = FirestoreTalentVerseMappers.toCompetitionUpdatePayload(
                    competition = savedCompetition,
                    originalCreatedBy = origCreatedBy,
                    originalCreatedAt = origCreatedAt
                )
                docRef.set(payload).await()
                submissionAndAdminDelegate?.recordAuditLog(
                    adminUid = uid,
                    actionType = "COMPETITION_UPDATED",
                    targetCollection = TalentVerseFirestoreCollections.COMPETITIONS,
                    targetDocumentId = generatedId,
                    summary = "Updated competition \"${savedCompetition.title}\" (${savedCompetition.status.label})"
                )
            }
            AdminCompetitionSaveResult.Success(savedCompetition)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            AdminCompetitionSaveResult.Error(
                friendlyFirestoreMessage(e, "Failed to save competition to Firestore.")
            )
        }
    }

    override suspend fun setCompetitionPublished(
        competitionId: String,
        publish: Boolean
    ): AdminCompetitionSaveResult {
        val uid = currentSignedInUid()
            ?: return AdminCompetitionSaveResult.Error("Sign in as a verified admin to publish competitions.")
        if (!_isVerifiedAdmin.value) {
            return AdminCompetitionSaveResult.Error(
                "Permission denied: Only verified admins can publish or unpublish competitions."
            )
        }
        val target = cloudCompetitionsState.value.firstOrNull { it.id == competitionId }
            ?: return AdminCompetitionSaveResult.Error("Competition could not be found.")
        if (publish) {
            val errors = AdminCompetitionValidator.validateExistingForPublish(target)
            if (errors.hasErrors) {
                return AdminCompetitionSaveResult.ValidationFailed(errors)
            }
        }

        val updated = target.copy(isPublished = publish)
        val docRef = db.collection(TalentVerseFirestoreCollections.COMPETITIONS).document(competitionId)
        val path = "${TalentVerseFirestoreCollections.COMPETITIONS}/$competitionId"
        return try {
            val remoteSnap = docRef.get().await()
            if (!remoteSnap.exists()) {
                return AdminCompetitionSaveResult.Error("Competition no longer exists in Firestore.")
            }
            val origCreatedBy = remoteSnap.getString("createdBy")?.takeIf { it.isNotBlank() } ?: uid
            val origCreatedAt = remoteSnap.getTimestamp("createdAt")
            val payload = FirestoreTalentVerseMappers.toCompetitionUpdatePayload(
                competition = updated,
                originalCreatedBy = origCreatedBy,
                originalCreatedAt = origCreatedAt
            )
            docRef.set(payload).await()
            submissionAndAdminDelegate?.recordAuditLog(
                adminUid = uid,
                actionType = if (publish) "COMPETITION_PUBLISHED" else "COMPETITION_UNPUBLISHED",
                targetCollection = TalentVerseFirestoreCollections.COMPETITIONS,
                targetDocumentId = competitionId,
                summary = if (publish) "Published \"${updated.title}\"" else "Unpublished \"${updated.title}\""
            )
            AdminCompetitionSaveResult.Success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            AdminCompetitionSaveResult.Error(
                friendlyFirestoreMessage(e, "Failed to update competition publication status.")
            )
        }
    }

    override suspend fun deleteDraftCompetition(competitionId: String): AdminActionResult {
        val adminUid = currentSignedInUid()
        if (adminUid == null || !_isVerifiedAdmin.value) {
            return AdminActionResult.Error(
                "Permission denied: Only verified admins can delete competitions."
            )
        }
        val target = cloudCompetitionsState.value.firstOrNull { it.id == competitionId }
            ?: return AdminActionResult.Error("Competition could not be found.")
        if (target.isPublished) {
            return AdminActionResult.Error("Only draft competitions can be deleted. Unpublish it first.")
        }

        val path = "${TalentVerseFirestoreCollections.COMPETITIONS}/$competitionId"
        return try {
            db.collection(TalentVerseFirestoreCollections.COMPETITIONS)
                .document(competitionId)
                .delete()
                .await()
            submissionAndAdminDelegate?.recordAuditLog(
                adminUid = adminUid,
                actionType = "COMPETITION_DELETED",
                targetCollection = TalentVerseFirestoreCollections.COMPETITIONS,
                targetDocumentId = competitionId,
                summary = "Deleted draft competition \"${target.title}\""
            )
            AdminActionResult.Success("Draft \"${target.title}\" deleted from Firestore.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            AdminActionResult.Error(
                friendlyFirestoreMessage(e, "Failed to delete competition draft.")
            )
        }
    }

    fun close() {
        repoScope.cancel()
    }

    private fun currentSignedInUid(): String? = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    private fun isCurrentUserMatching(): Boolean = auth.currentUser?.uid == authenticatedUser.uid

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private sealed interface RegistrationTxOutcome {
        data class Created(val registration: CompetitionRegistration) : RegistrationTxOutcome
        data class Duplicate(val existing: CompetitionRegistration) : RegistrationTxOutcome
        data class Unavailable(val reason: String) : RegistrationTxOutcome
    }

    companion object {
        private const val TAG = "FirestoreTVRepo"
        private const val STOP_TIMEOUT_MS = 5_000L
        private const val BOOTSTRAPPED_OWNER_EMAIL = "harshmahato150@gmail.com"

        fun isBootstrappedOwnerEmail(user: AuthenticatedUser): Boolean {
            return user.isEmailVerified &&
                user.email?.equals(BOOTSTRAPPED_OWNER_EMAIL, ignoreCase = true) == true
        }

        fun create(
            context: Context,
            authenticatedUser: AuthenticatedUser,
            localDelegate: TalentVerseRepository,
            competitionCacheStore: CompetitionLocalStore,
            registrationCacheStore: RegistrationLocalStore,
            submissionCacheStore: SubmissionLocalStore = LocalFileSubmissionStore(context.applicationContext, authenticatedUser.uid),
            initialCloudProfile: FirestoreUserProfile? = null,
            initialSyncWarning: String? = null
        ): FirestoreTalentVerseRepository {
            val appCtx = context.applicationContext
            val db = FirebaseFirestore.getInstance(
                appCtx.getString(R.string.firestore_database_id)
            )
            return FirestoreTalentVerseRepository(
                authenticatedUser = authenticatedUser,
                localDelegate = localDelegate,
                db = db,
                cloudProfileRepository = FirestoreUserProfileRepository(db),
                mediaUploader = FirebaseSubmissionStorageService(appCtx),
                competitionCacheStore = competitionCacheStore,
                registrationCacheStore = registrationCacheStore,
                submissionCacheStore = submissionCacheStore,
                initialCloudProfile = initialCloudProfile,
                initialSyncWarning = initialSyncWarning
            )
        }
    }
}
