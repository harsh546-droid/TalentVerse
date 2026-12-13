package com.example.data.auth

import androidx.annotation.Keep
import com.example.data.model.CompetitionCategory
import com.example.data.model.NotificationPreferences
import com.example.data.model.ProfileThemePreset
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

data class AuthenticatedUser(
    val uid: String,
    val displayName: String,
    val email: String?,
    val photoUrl: String?,
    val isEmailVerified: Boolean = false,
    val providerId: String = "google.com"
) {
    companion object {
        fun fromFirebaseUser(user: FirebaseUser): AuthenticatedUser {
            val resolvedName = user.displayName?.trim().takeUnless { it.isNullOrBlank() }
                ?: user.email?.substringBefore('@')?.trim().takeUnless { it.isNullOrBlank() }
                ?: "TalentVerse Creator"
            return AuthenticatedUser(
                uid = user.uid,
                displayName = resolvedName.take(80),
                email = user.email?.trim()?.takeIf { it.isNotBlank() }?.take(254),
                photoUrl = user.photoUrl?.toString()?.trim()?.takeIf { it.isNotBlank() }?.take(1024),
                isEmailVerified = user.isEmailVerified,
                providerId = "google.com"
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreNotificationPreferences(
    val competitionAnnouncements: Boolean = true,
    val registrationAndSubmissions: Boolean = true,
    val deadlineReminders: Boolean = true,
    val winnerAndCertificates: Boolean = true,
    val premiumUpdates: Boolean = true,
    val platformAnnouncements: Boolean = true
) {
    fun toDomain(): NotificationPreferences = NotificationPreferences(
        competitionAnnouncements = competitionAnnouncements,
        registrationAndSubmissions = registrationAndSubmissions,
        deadlineReminders = deadlineReminders,
        winnerAndCertificates = winnerAndCertificates,
        premiumUpdates = premiumUpdates,
        platformAnnouncements = platformAnnouncements
    )

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "competitionAnnouncements" to competitionAnnouncements,
        "registrationAndSubmissions" to registrationAndSubmissions,
        "deadlineReminders" to deadlineReminders,
        "winnerAndCertificates" to winnerAndCertificates,
        "premiumUpdates" to premiumUpdates,
        "platformAnnouncements" to platformAnnouncements
    )

    companion object {
        fun fromDomain(prefs: NotificationPreferences): FirestoreNotificationPreferences =
            FirestoreNotificationPreferences(
                competitionAnnouncements = prefs.competitionAnnouncements,
                registrationAndSubmissions = prefs.registrationAndSubmissions,
                deadlineReminders = prefs.deadlineReminders,
                winnerAndCertificates = prefs.winnerAndCertificates,
                premiumUpdates = prefs.premiumUpdates,
                platformAnnouncements = prefs.platformAnnouncements
            )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val bio: String = "",
    val city: String = "",
    val primaryDiscipline: String = CompetitionCategory.DRAWING.name,
    val profileBannerTagline: String = "",
    val creativeInterests: List<String> = emptyList(),
    val selectedProfileTheme: String? = null,
    val notificationPreferences: FirestoreNotificationPreferences? = null,
    val authProvider: String = "google.com",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val lastLoginAt: Timestamp? = null
) {
    fun resolvedDiscipline(): CompetitionCategory =
        CompetitionCategory.entries.firstOrNull { it.name == primaryDiscipline }
            ?: CompetitionCategory.DRAWING

    fun resolvedProfileTheme(): ProfileThemePreset =
        ProfileThemePreset.entries.firstOrNull { it.name == selectedProfileTheme }
            ?: ProfileThemePreset.CLASSIC_STUDIO

    fun resolvedNotificationPreferences(): NotificationPreferences? =
        notificationPreferences?.toDomain()
}

sealed interface AuthUiState {
    data object CheckingSession : AuthUiState
    data class Unauthenticated(
        val isSigningIn: Boolean = false,
        val infoMessage: String? = null,
        val errorMessage: String? = null
    ) : AuthUiState

    data class SyncingProfile(
        val user: AuthenticatedUser
    ) : AuthUiState

    data class Authenticated(
        val user: AuthenticatedUser,
        val cloudProfile: FirestoreUserProfile? = null,
        val syncWarning: String? = null
    ) : AuthUiState
}
