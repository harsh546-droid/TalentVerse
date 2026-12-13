package com.example.data.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.data.model.NotificationType

/**
 * Defines and registers Android 8.0+ NotificationChannels for TalentVerse FCM delivery.
 * Channel IDs match the server-side Cloud Functions `android.notification.channelId` values.
 */
object TalentVerseNotificationChannels {

    const val CHANNEL_COMPETITIONS = "talentverse_competitions"
    const val CHANNEL_SUBMISSIONS = "talentverse_submissions"
    const val CHANNEL_WINNERS = "talentverse_winners"
    const val CHANNEL_PLATFORM = "talentverse_platform"

    fun ensureChannelsCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val channels = listOf(
            NotificationChannel(
                CHANNEL_COMPETITIONS,
                "Competitions & Deadlines",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "New free competitions, open registration windows, and deadline reminders."
            },
            NotificationChannel(
                CHANNEL_SUBMISSIONS,
                "Registrations & Submissions",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Registration confirmations, upload status, and admin submission review decisions."
            },
            NotificationChannel(
                CHANNEL_WINNERS,
                "Winners & Certificates",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Hall of Fame winner announcements, leaderboard updates, and verified certificates."
            },
            NotificationChannel(
                CHANNEL_PLATFORM,
                "Announcements & Membership",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Platform announcements, creative spotlights, and server-verified membership updates."
            }
        )

        manager.createNotificationChannels(channels)
    }

    fun channelIdForType(typeRaw: String?): String {
        val parsed = NotificationType.entries.firstOrNull {
            it.name.equals(typeRaw?.trim(), ignoreCase = true)
        }
        return when (parsed) {
            NotificationType.NEW_COMPETITION,
            NotificationType.DEADLINE -> CHANNEL_COMPETITIONS

            NotificationType.REGISTRATION,
            NotificationType.SUBMISSION,
            NotificationType.SUBMISSION_REVIEW -> CHANNEL_SUBMISSIONS

            NotificationType.WINNER,
            NotificationType.CERTIFICATE -> CHANNEL_WINNERS

            NotificationType.PREMIUM_MEMBERSHIP,
            NotificationType.PLATFORM_ANNOUNCEMENT,
            NotificationType.ANNOUNCEMENT,
            null -> CHANNEL_PLATFORM
        }
    }
}
