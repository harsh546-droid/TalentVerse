package com.example.data.notifications

import android.content.Intent
import android.os.Bundle
import com.example.data.model.CompetitionCategory

/**
 * Type-safe navigation target extracted from a Firebase Cloud Messaging notification tap
 * (either foreground-built PendingIntent or background FCM system tray Intent extras).
 */
data class FcmNavigationTarget(
    val notificationId: String? = null,
    val targetCompetitionId: String? = null,
    val targetCategory: CompetitionCategory? = null,
    val opensWinnersGallery: Boolean = false,
    val opensProfileTab: Int? = null,
    val opensPremiumScreen: Boolean = false,
    val opensExploreScreen: Boolean = false,
    val opensNotificationsCenter: Boolean = false
) {
    val hasActionableDestination: Boolean
        get() = !targetCompetitionId.isNullOrBlank() ||
            opensWinnersGallery ||
            opensProfileTab != null ||
            opensPremiumScreen ||
            opensExploreScreen ||
            opensNotificationsCenter

    companion object {
        const val EXTRA_FROM_FCM = "tv_from_fcm"
        const val EXTRA_NOTIFICATION_ID = "notificationId"
        const val EXTRA_COMPETITION_ID = "targetCompetitionId"
        const val EXTRA_CATEGORY = "targetCategory"
        const val EXTRA_OPENS_WINNERS = "opensWinnersGallery"
        const val EXTRA_OPENS_PROFILE_TAB = "opensProfileTab"
        const val EXTRA_OPENS_PREMIUM = "opensPremiumScreen"
        const val EXTRA_OPENS_EXPLORE = "opensExploreScreen"
        const val EXTRA_TYPE = "type"

        private val SAFE_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

        fun fromDataMap(data: Map<String, String>): FcmNavigationTarget? {
            if (data.isEmpty()) return null
            val notificationId = data[EXTRA_NOTIFICATION_ID]?.trim()?.takeIf { it.matches(SAFE_ID_REGEX) }
            val competitionId = (data[EXTRA_COMPETITION_ID] ?: data["competitionId"])
                ?.trim()
                ?.takeIf { it.matches(SAFE_ID_REGEX) }
            val category = (data[EXTRA_CATEGORY] ?: data["category"])
                ?.trim()
                ?.let { raw -> CompetitionCategory.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } }
            val type = data[EXTRA_TYPE]?.trim()?.uppercase()

            val opensWinners = data[EXTRA_OPENS_WINNERS].equals("true", ignoreCase = true) ||
                type == "WINNER"
            val opensPremium = data[EXTRA_OPENS_PREMIUM].equals("true", ignoreCase = true) ||
                type == "PREMIUM_MEMBERSHIP"
            val opensExplore = data[EXTRA_OPENS_EXPLORE].equals("true", ignoreCase = true) ||
                (type == "NEW_COMPETITION" && competitionId == null)
            val parsedTab = data[EXTRA_OPENS_PROFILE_TAB]?.trim()?.toIntOrNull()?.coerceIn(0, 3)
                ?: when (type) {
                    "REGISTRATION" -> 0
                    "SUBMISSION", "SUBMISSION_REVIEW" -> 1
                    "CERTIFICATE" -> 2
                    else -> null
                }

            val hasSpecificTarget = competitionId != null ||
                opensWinners ||
                parsedTab != null ||
                opensPremium ||
                opensExplore

            val opensCenter = !hasSpecificTarget && (
                notificationId != null ||
                    type != null ||
                    data[EXTRA_FROM_FCM].equals("true", ignoreCase = true)
                )

            val target = FcmNavigationTarget(
                notificationId = notificationId,
                targetCompetitionId = competitionId,
                targetCategory = category,
                opensWinnersGallery = opensWinners,
                opensProfileTab = parsedTab,
                opensPremiumScreen = opensPremium,
                opensExploreScreen = opensExplore,
                opensNotificationsCenter = opensCenter
            )
            return target.takeIf { it.hasActionableDestination }
        }

        fun fromIntent(intent: Intent?): FcmNavigationTarget? {
            val extras: Bundle = intent?.extras ?: return null
            val map = linkedMapOf<String, String>()
            val keysToRead = listOf(
                EXTRA_FROM_FCM,
                EXTRA_NOTIFICATION_ID,
                EXTRA_COMPETITION_ID,
                "competitionId",
                EXTRA_CATEGORY,
                "category",
                EXTRA_OPENS_WINNERS,
                EXTRA_OPENS_PROFILE_TAB,
                EXTRA_OPENS_PREMIUM,
                EXTRA_OPENS_EXPLORE,
                EXTRA_TYPE
            )
            for (key in keysToRead) {
                if (!extras.containsKey(key)) continue
                @Suppress("DEPRECATION")
                val rawValue = extras.get(key)
                val asString = rawValue?.toString()?.trim()
                if (!asString.isNullOrEmpty()) {
                    map[key] = asString
                }
            }
            return fromDataMap(map)
        }

        fun writeToIntent(intent: Intent, data: Map<String, String>) {
            intent.putExtra(EXTRA_FROM_FCM, "true")
            data.forEach { (key, value) ->
                if (key.length <= 64 && value.length <= 256) {
                    intent.putExtra(key, value)
                }
            }
        }
    }
}
