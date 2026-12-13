package com.example.data.model

import androidx.annotation.DrawableRes

/**
 * User-configurable preferences for the Notification Center and future FCM topic subscriptions.
 */
data class NotificationPreferences(
    val competitionAnnouncements: Boolean = true,
    val registrationAndSubmissions: Boolean = true,
    val deadlineReminders: Boolean = true,
    val winnerAndCertificates: Boolean = true,
    val premiumUpdates: Boolean = true,
    val platformAnnouncements: Boolean = true
) {
    fun isEnabledFor(type: NotificationType): Boolean = when (type) {
        NotificationType.NEW_COMPETITION -> competitionAnnouncements
        NotificationType.REGISTRATION,
        NotificationType.SUBMISSION,
        NotificationType.SUBMISSION_REVIEW -> registrationAndSubmissions
        NotificationType.DEADLINE -> deadlineReminders
        NotificationType.WINNER,
        NotificationType.CERTIFICATE -> winnerAndCertificates
        NotificationType.PREMIUM_MEMBERSHIP -> premiumUpdates
        NotificationType.PLATFORM_ANNOUNCEMENT,
        NotificationType.ANNOUNCEMENT -> platformAnnouncements
    }
}

enum class PushDeliveryMode(val badgeLabel: String) {
    LOCAL_PROTOTYPE("LOCAL IN-APP PROTOTYPE"),
    FCM_PRODUCTION("FIREBASE CLOUD MESSAGING")
}

/**
 * Transparent status descriptor distinguishing local prototype event alerts
 * from future production Firebase Cloud Messaging (FCM) push notifications.
 */
data class PushNotificationStatus(
    val mode: PushDeliveryMode = PushDeliveryMode.LOCAL_PROTOTYPE,
    val isFcmConnected: Boolean = false,
    val subscribedFcmTopics: List<String> = emptyList(),
    val bannerTitle: String = "Local In-App Notifications Active • FCM Ready",
    val bannerDetail: String = "Notifications below are triggered by real in-app actions and saved locally. Remote push delivery will connect to Firebase Cloud Messaging (FCM) in production."
)

/**
 * Public artist profile viewable from the Home Activity Feed, Trending Artwork, and Spotlights.
 */
data class PublicArtistProfile(
    val id: String,
    val displayName: String,
    val username: String,
    val city: String,
    val bio: String,
    val primaryDiscipline: CompetitionCategory,
    val membershipTier: MembershipTier,
    val isFeatured: Boolean,
    val competitionsEntered: Int,
    val winsCount: Int,
    val certificatesCount: Int,
    val juryScore: Double,
    val creativeInterests: List<String>,
    val featuredWorkTitle: String,
    @DrawableRes val featuredWorkImageRes: Int,
    val featuredWorkImageUrl: String? = null
)

/**
 * Community artwork entry featured or trending on the Home Activity Feed.
 * Single-like protection is enforced per artwork ID in persisted repository state.
 */
data class CommunityArtworkItem(
    val id: String,
    val title: String,
    val description: String,
    val artistId: String,
    val artistName: String,
    val artistUsername: String,
    val artistTier: MembershipTier,
    val category: CompetitionCategory,
    @DrawableRes val imageRes: Int,
    val imageUrl: String? = null,
    val localFilePath: String? = null,
    val competitionTitle: String,
    val likeCount: Int,
    val isFeatured: Boolean = false,
    val isTrending: Boolean = false,
    val timestampLabel: String,
    val createdAtEpochMillis: Long
)

enum class ActivityFeedItemType(val badgeLabel: String) {
    RECENT_COMPETITION("New Competition"),
    WINNER_ANNOUNCEMENT("Winner Spotlight"),
    FEATURED_ARTIST("Featured Artist"),
    TRENDING_ARTWORK("Trending Artwork"),
    RECENT_SUBMISSION("Recent Upload"),
    PREMIUM_HIGHLIGHT("Premium Highlight")
}

/**
 * Unified Home Activity Feed item driven by live competitions, winners, artworks,
 * featured artists, user submissions, and Premium creator highlights.
 */
data class ActivityFeedItem(
    val id: String,
    val type: ActivityFeedItemType,
    val title: String,
    val subtitle: String,
    val badgeLabel: String,
    val timestampLabel: String,
    val createdAtEpochMillis: Long,
    val category: CompetitionCategory? = null,
    val isPremiumHighlight: Boolean = false,
    val targetCompetitionId: String? = null,
    val targetArtistId: String? = null,
    val targetArtworkId: String? = null,
    val opensWinnersGallery: Boolean = false,
    val opensProfileSubmissions: Boolean = false,
    @DrawableRes val imageRes: Int? = null
)
