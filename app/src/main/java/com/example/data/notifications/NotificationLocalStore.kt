package com.example.data.notifications

import android.content.Context
import com.example.data.model.AppNotification
import com.example.data.model.CompetitionCategory
import com.example.data.model.NotificationPreferences
import com.example.data.model.NotificationType
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local persistence contract for notifications and notification preferences,
 * matching the existing SharedPreferences architecture and ready for Firestore sync later.
 */
interface NotificationLocalStore {
    fun loadNotifications(): List<AppNotification>?
    fun saveNotifications(notifications: List<AppNotification>)
    fun loadPreferences(): NotificationPreferences
    fun savePreferences(preferences: NotificationPreferences)
}

class InMemoryNotificationStore(
    initialNotifications: List<AppNotification>? = null,
    initialPreferences: NotificationPreferences = NotificationPreferences()
) : NotificationLocalStore {
    private var storedNotifications: List<AppNotification>? = initialNotifications
    private var storedPreferences: NotificationPreferences = initialPreferences

    override fun loadNotifications(): List<AppNotification>? = storedNotifications

    override fun saveNotifications(notifications: List<AppNotification>) {
        storedNotifications = notifications
    }

    override fun loadPreferences(): NotificationPreferences = storedPreferences

    override fun savePreferences(preferences: NotificationPreferences) {
        storedPreferences = preferences
    }
}

class SharedPreferencesNotificationStore(
    context: Context,
    userId: String? = null
) : NotificationLocalStore {

    private val safeUid = userId?.replace(Regex("[^A-Za-z0-9_-]"), "_")?.takeIf { it.isNotBlank() }
    private val prefs = context.applicationContext.getSharedPreferences(
        if (safeUid != null) "${PREFS_NAME}_$safeUid" else PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun loadNotifications(): List<AppNotification>? {
        val raw = prefs.getString(KEY_NOTIFICATIONS, null) ?: return null
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val type = runCatching {
                        NotificationType.valueOf(obj.getString("type"))
                    }.getOrDefault(NotificationType.PLATFORM_ANNOUNCEMENT)
                    val category = obj.optString("targetCategory", "")
                        .takeIf { it.isNotBlank() }
                        ?.let { runCatching { CompetitionCategory.valueOf(it) }.getOrNull() }
                    val profileTab = if (obj.has("opensProfileTab") && !obj.isNull("opensProfileTab")) {
                        obj.optInt("opensProfileTab")
                    } else {
                        null
                    }
                    add(
                        AppNotification(
                            id = obj.getString("id"),
                            type = type,
                            title = obj.getString("title"),
                            message = obj.getString("message"),
                            timestampLabel = obj.getString("timestampLabel"),
                            isUnread = obj.optBoolean("isUnread", false),
                            targetCompetitionId = obj.optString("targetCompetitionId", "").ifBlank { null },
                            targetCategory = category,
                            opensWinnersGallery = obj.optBoolean("opensWinnersGallery", false),
                            opensProfileTab = profileTab,
                            opensPremiumScreen = obj.optBoolean("opensPremiumScreen", false),
                            opensExploreScreen = obj.optBoolean("opensExploreScreen", false),
                            createdAtEpochMillis = obj.optLong("createdAtEpochMillis", System.currentTimeMillis()),
                            dateTimeLabel = obj.optString("dateTimeLabel", obj.getString("timestampLabel")),
                            deliveryChannelLabel = obj.optString("deliveryChannelLabel", "Local In-App Event")
                        )
                    )
                }
            }
        }.getOrNull()
    }

    override fun saveNotifications(notifications: List<AppNotification>) {
        val array = JSONArray()
        notifications.forEach { n ->
            val obj = JSONObject()
            obj.put("id", n.id)
            obj.put("type", n.type.name)
            obj.put("title", n.title)
            obj.put("message", n.message)
            obj.put("timestampLabel", n.timestampLabel)
            obj.put("isUnread", n.isUnread)
            obj.put("targetCompetitionId", n.targetCompetitionId ?: "")
            obj.put("targetCategory", n.targetCategory?.name ?: "")
            obj.put("opensWinnersGallery", n.opensWinnersGallery)
            if (n.opensProfileTab != null) {
                obj.put("opensProfileTab", n.opensProfileTab)
            }
            obj.put("opensPremiumScreen", n.opensPremiumScreen)
            obj.put("opensExploreScreen", n.opensExploreScreen)
            obj.put("createdAtEpochMillis", n.createdAtEpochMillis)
            obj.put("dateTimeLabel", n.dateTimeLabel)
            obj.put("deliveryChannelLabel", n.deliveryChannelLabel)
            array.put(obj)
        }
        prefs.edit().putString(KEY_NOTIFICATIONS, array.toString()).apply()
    }

    override fun loadPreferences(): NotificationPreferences {
        val raw = prefs.getString(KEY_PREFERENCES, null) ?: return NotificationPreferences()
        return runCatching {
            val obj = JSONObject(raw)
            NotificationPreferences(
                competitionAnnouncements = obj.optBoolean("competitionAnnouncements", true),
                registrationAndSubmissions = obj.optBoolean("registrationAndSubmissions", true),
                deadlineReminders = obj.optBoolean("deadlineReminders", true),
                winnerAndCertificates = obj.optBoolean("winnerAndCertificates", true),
                premiumUpdates = obj.optBoolean("premiumUpdates", true),
                platformAnnouncements = obj.optBoolean("platformAnnouncements", true)
            )
        }.getOrDefault(NotificationPreferences())
    }

    override fun savePreferences(preferences: NotificationPreferences) {
        val obj = JSONObject().apply {
            put("competitionAnnouncements", preferences.competitionAnnouncements)
            put("registrationAndSubmissions", preferences.registrationAndSubmissions)
            put("deadlineReminders", preferences.deadlineReminders)
            put("winnerAndCertificates", preferences.winnerAndCertificates)
            put("premiumUpdates", preferences.premiumUpdates)
            put("platformAnnouncements", preferences.platformAnnouncements)
        }
        prefs.edit().putString(KEY_PREFERENCES, obj.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "talentverse_notifications_store"
        private const val KEY_NOTIFICATIONS = "notifications_json_v1"
        private const val KEY_PREFERENCES = "notification_preferences_json_v1"
    }
}
