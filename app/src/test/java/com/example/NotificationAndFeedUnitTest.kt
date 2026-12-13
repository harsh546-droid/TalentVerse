package com.example

import com.example.data.admin.InMemoryCompetitionStore
import com.example.data.feed.InMemoryActivityFeedStore
import com.example.data.model.AdminActionResult
import com.example.data.model.DrawingSubmissionRequest
import com.example.data.model.DrawingSubmissionResult
import com.example.data.model.NotificationPreferences
import com.example.data.model.NotificationType
import com.example.data.model.PushDeliveryMode
import com.example.data.model.RegistrationRequest
import com.example.data.model.RegistrationSubmitResult
import com.example.data.model.SelectedArtworkFile
import com.example.data.model.SubmissionStatus
import com.example.data.monetization.InMemoryAdConfigStore
import com.example.data.notifications.InMemoryNotificationStore
import com.example.data.profile.InMemoryProfileStore
import com.example.data.registration.InMemoryRegistrationStore
import com.example.data.repository.SampleTalentVerseRepository
import com.example.data.submission.InMemorySubmissionStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationAndFeedUnitTest {

    private fun createRepo(
        notifStore: InMemoryNotificationStore = InMemoryNotificationStore(),
        feedStore: InMemoryActivityFeedStore = InMemoryActivityFeedStore()
    ): SampleTalentVerseRepository = SampleTalentVerseRepository(
        registrationStore = InMemoryRegistrationStore(),
        submissionStore = InMemorySubmissionStore(),
        competitionStore = InMemoryCompetitionStore(),
        profileStore = InMemoryProfileStore(),
        adConfigStore = InMemoryAdConfigStore(),
        notificationStore = notifStore,
        activityFeedStore = feedStore
    )

    @Test
    fun realApplicationEventsEmitPersistedDateTimeNotificationsAndNeverFakePremiumAlerts() = runTest {
        val notifStore = InMemoryNotificationStore()
        val repo = createRepo(notifStore = notifStore)

        // 1. Successful competition registration emits REGISTRATION notification
        val regResult = repo.registerForCompetition(
            RegistrationRequest(
                competitionId = "comp_draw_gold",
                participantName = "Aarav Sen",
                emailAddress = "aarav@example.com",
                phoneNumber = "+91 9876543210",
                rulesAccepted = true
            )
        )
        assertTrue(regResult is RegistrationSubmitResult.Success)
        val afterReg = repo.notifications.first()
        assertEquals(NotificationType.REGISTRATION, afterReg.first().type)
        assertTrue(afterReg.first().dateTimeLabel.contains("•"))

        // 2. Drawing submission emits SUBMISSION notification and adds artwork to community feed
        val subResult = repo.submitDrawingArtwork(
            DrawingSubmissionRequest(
                competitionId = "comp_draw_gold",
                artworkTitle = "Monsoon Courtyard",
                artworkDescription = "Gouache and fine-liner study of monsoon reflections.",
                artworkFile = SelectedArtworkFile(
                    sourceUri = "content://test/monsoon.png",
                    fileName = "monsoon.png",
                    mimeType = "image/png",
                    fileSizeBytes = 120_000L
                )
            )
        )
        assertTrue(subResult is DrawingSubmissionResult.Success)
        val submission = (subResult as DrawingSubmissionResult.Success).submission
        assertEquals(NotificationType.SUBMISSION, repo.notifications.first().first().type)
        assertTrue(repo.communityArtworks.first().any { it.title == "Monsoon Courtyard" })

        // 3. Admin approving submission emits SUBMISSION_REVIEW + issues certificate + emits CERTIFICATE notification
        val reviewRes = repo.reviewSubmission(submission.submissionId, SubmissionStatus.APPROVED)
        assertTrue(reviewRes is AdminActionResult.Success)
        val afterApproval = repo.notifications.first()
        assertEquals(NotificationType.CERTIFICATE, afterApproval[0].type)
        assertEquals(3, afterApproval[0].opensProfileTab)
        assertEquals(NotificationType.SUBMISSION_REVIEW, afterApproval[1].type)
        assertEquals(1, afterApproval[1].opensProfileTab)
        assertTrue(repo.profile.first().certificates.any { it.id == "cert_${submission.submissionId}" })

        // 4. Disconnected Play Billing MUST NOT emit a fake Premium Membership activation notification
        val countBeforeBilling = repo.notifications.first().size
        repo.requestPremiumSubscription()
        assertEquals(countBeforeBilling, repo.notifications.first().size)
        assertFalse(repo.notifications.first().any { it.type == NotificationType.PREMIUM_MEMBERSHIP })

        // 5. Persisted in NotificationLocalStore
        assertNotNull(notifStore.loadNotifications())
        assertEquals(repo.notifications.first().size, notifStore.loadNotifications()!!.size)
    }

    @Test
    fun notificationManagementHandlesReadDeletePreferencesAndFcmPrototypeStatus() = runTest {
        val repo = createRepo()

        // FCM-ready architecture transparently distinguishes local prototype from production push
        val pushStatus = repo.currentPushNotificationStatus()
        assertEquals(PushDeliveryMode.LOCAL_PROTOTYPE, pushStatus.mode)
        assertFalse(pushStatus.isFcmConnected)
        assertEquals(6, pushStatus.subscribedFcmTopics.size)

        // Delete a notification
        val initialList = repo.notifications.first()
        val firstId = initialList.first().id
        repo.deleteNotification(firstId)
        assertFalse(repo.notifications.first().any { it.id == firstId })

        // Mark all as read clears unread count to 0
        repo.markAllNotificationsRead()
        assertEquals(0, repo.notifications.first().count { it.isUnread })

        // Disable platform announcements preference -> publishing platform announcement is suppressed for user
        repo.updateNotificationPreferences(
            NotificationPreferences(platformAnnouncements = false)
        )
        assertEquals(5, repo.currentPushNotificationStatus().subscribedFcmTopics.size)
        val countBeforeMuted = repo.notifications.first().size
        repo.publishPlatformAnnouncement(
            title = "Muted Maintenance Window",
            message = "Scheduled maintenance update for TalentVerse servers."
        )
        assertEquals(countBeforeMuted, repo.notifications.first().size)
    }

    @Test
    fun artworkLikePreventsDuplicateLikesAndPersistsCount() = runTest {
        val feedStore = InMemoryActivityFeedStore()
        val repo = createRepo(feedStore = feedStore)

        val targetArtwork = repo.communityArtworks.first().first()
        val initialLikes = targetArtwork.likeCount

        // First like succeeds and increments count by 1
        assertTrue(repo.likeArtwork(targetArtwork.id))
        assertEquals(
            initialLikes + 1,
            repo.communityArtworks.first().first { it.id == targetArtwork.id }.likeCount
        )
        assertTrue(targetArtwork.id in repo.likedArtworkIds.first())

        // Second like on same artwork is strictly prevented
        assertFalse(repo.likeArtwork(targetArtwork.id))
        assertEquals(
            initialLikes + 1,
            repo.communityArtworks.first().first { it.id == targetArtwork.id }.likeCount
        )
        assertTrue(targetArtwork.id in feedStore.loadState().likedArtworkIds)
    }

    @Test
    fun adminControlsPublishAnnouncementsWinnersAndManageFeaturedSpotlights() = runTest {
        val repo = createRepo()

        // Publish Platform Announcement
        val platformRes = repo.publishPlatformAnnouncement(
            title = "Season 5 Open Now",
            message = "All four creative categories are now open for free community participation."
        )
        assertTrue(platformRes is AdminActionResult.Success)
        assertEquals(NotificationType.PLATFORM_ANNOUNCEMENT, repo.notifications.first().first().type)

        // Send Competition Announcement
        val compRes = repo.sendCompetitionAnnouncement(
            competitionId = "comp_draw_gold",
            title = "Rubric Bonus Tips",
            message = "Check the updated lighting rubric for Golden Hour Canvas Showcase!"
        )
        assertTrue(compRes is AdminActionResult.Success)
        val compNotif = repo.notifications.first().first()
        assertEquals(NotificationType.NEW_COMPETITION, compNotif.type)
        assertEquals("comp_draw_gold", compNotif.targetCompetitionId)

        // Publish Winner Announcement -> updates Hall of Fame AND emits WINNER notification
        val winnersBefore = repo.winners.first().size
        val winRes = repo.publishWinnerAnnouncement(
            competitionId = "comp_draw_gold",
            winnerName = "Priya Nair",
            entryTitle = "Amber Monsoon Horizon",
            summary = "Exquisite atmospheric color control and storytelling."
        )
        assertTrue(winRes is AdminActionResult.Success)
        assertEquals(winnersBefore + 1, repo.winners.first().size)
        val winNotif = repo.notifications.first().first()
        assertEquals(NotificationType.WINNER, winNotif.type)
        assertTrue(winNotif.opensWinnersGallery)

        // Manage Featured Artists & Feature Selected Artwork
        val artistToggle = repo.setArtistFeatured("artist_clara", true)
        assertTrue(artistToggle is AdminActionResult.Success)
        assertTrue(repo.publicArtists.first().first { it.id == "artist_clara" }.isFeatured)

        val artToggle = repo.setArtworkFeatured("art_botanical_ink", true)
        assertTrue(artToggle is AdminActionResult.Success)
        assertTrue(repo.communityArtworks.first().first { it.id == "art_botanical_ink" }.isFeatured)
    }
}
