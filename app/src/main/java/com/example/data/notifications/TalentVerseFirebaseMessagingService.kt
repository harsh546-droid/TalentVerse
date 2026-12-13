package com.example.data.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Production Firebase Cloud Messaging service for TalentVerse.
 * - Syncs refreshed FCM tokens to `/users/{uid}/fcmTokens/{tokenHash}` when a user is signed in.
 * - Displays real incoming FCM remote messages on the matching Android notification channel
 *   with a validated deep-link PendingIntent to MainActivity.
 * - Never generates fake or locally simulated push messages.
 */
class TalentVerseFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            Log.d(TAG, "FCM token refreshed while signed out; will sync after Google Sign-In.")
            return
        }
        serviceScope.launch {
            FcmTokenManager.persistTokenDocument(
                context = applicationContext,
                userId = uid,
                token = token
            )
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: getString(R.string.app_name)
        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: remoteMessage.data["message"]
            ?: return

        // On Android 13+ (API 33), respect runtime POST_NOTIFICATIONS permission strictly.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                Log.d(TAG, "Skipping system notification display because POST_NOTIFICATIONS is not granted.")
                return
            }
        }

        TalentVerseNotificationChannels.ensureChannelsCreated(applicationContext)
        val channelId = remoteMessage.notification?.channelId
            ?.takeIf { it.isNotBlank() }
            ?: TalentVerseNotificationChannels.channelIdForType(remoteMessage.data[FcmNavigationTarget.EXTRA_TYPE])

        val tapIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            FcmNavigationTarget.writeToIntent(this, remoteMessage.data)
        }
        val requestCode = (remoteMessage.messageId ?: title).hashCode()
        val pendingIntent = PendingIntent.getActivity(
            this,
            requestCode,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(this).notify(requestCode, notification)
        }.onFailure { err ->
            Log.w(TAG, "Unable to post FCM notification", err)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "TalentVerseFcmService"
    }
}
