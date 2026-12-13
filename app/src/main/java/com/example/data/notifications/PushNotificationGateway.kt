package com.example.data.notifications

import com.example.data.model.AppNotification
import com.example.data.model.NotificationPreferences
import com.example.data.model.PushDeliveryMode
import com.example.data.model.PushNotificationStatus

/**
 * Push notification abstraction prepared for future Firebase Cloud Messaging (FCM) integration.
 * In production, an FcmPushNotificationGateway implementation can swap in here to register
 * FCM device tokens, subscribe to category topics, and receive remote push payloads without
 * changing ViewModel or UI code.
 */
interface PushNotificationGateway {
    fun currentStatus(preferences: NotificationPreferences): PushNotificationStatus
    fun syncTopicSubscriptions(preferences: NotificationPreferences): List<String>
    fun recordLocalDelivery(notification: AppNotification)
}

class FcmReadyLocalPushGateway : PushNotificationGateway {

    private var activeTopics: List<String> = computeTopics(NotificationPreferences())

    override fun currentStatus(preferences: NotificationPreferences): PushNotificationStatus {
        val topics = computeTopics(preferences)
        activeTopics = topics
        return PushNotificationStatus(
            mode = PushDeliveryMode.LOCAL_PROTOTYPE,
            isFcmConnected = false,
            subscribedFcmTopics = topics,
            bannerTitle = "Local Prototype Alerts • FCM Architecture Ready",
            bannerDetail = "Real in-app events (registrations, submissions, reviews, announcements) trigger local alerts persisted on device. Production remote push will bind these ${topics.size} preference topics to Firebase Cloud Messaging."
        )
    }

    override fun syncTopicSubscriptions(preferences: NotificationPreferences): List<String> {
        val topics = computeTopics(preferences)
        activeTopics = topics
        return topics
    }

    override fun recordLocalDelivery(notification: AppNotification) {
        // Local prototype mode delivers directly into the persisted Notification Center stream.
        // Future FCM backend integration can dispatch remote payloads via Cloud Functions.
    }

    private fun computeTopics(preferences: NotificationPreferences): List<String> = buildList {
        if (preferences.competitionAnnouncements) add("tv_competitions")
        if (preferences.registrationAndSubmissions) add("tv_submissions")
        if (preferences.deadlineReminders) add("tv_deadlines")
        if (preferences.winnerAndCertificates) add("tv_winners_certificates")
        if (preferences.premiumUpdates) add("tv_premium_updates")
        if (preferences.platformAnnouncements) add("tv_platform_announcements")
    }
}
