package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.auth.AuthUiState
import com.example.data.auth.attemptSilentGoogleSignIn
import com.example.data.auth.launchInteractiveGoogleSignIn
import com.example.data.auth.signOutFromTalentVerse
import com.example.data.model.ThemeMode
import com.example.data.notifications.FcmNavigationTarget
import com.example.data.notifications.FcmTokenManager
import com.example.data.notifications.TalentVerseNotificationChannels
import com.example.navigation.TalentVerseApp
import com.example.navigation.TalentVerseRoutes
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.TalentVerseTheme
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.TalentVerseViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val pendingFcmNavigation = MutableStateFlow<FcmNavigationTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        TalentVerseNotificationChannels.ensureChannelsCreated(applicationContext)
        captureFcmIntent(intent)

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }

            val authViewModel: AuthViewModel = viewModel(
                factory = AuthViewModel.provideFactory(applicationContext)
            )
            val authState by authViewModel.authState.collectAsStateWithLifecycle()
            val fcmNavigationTarget by pendingFcmNavigation.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()

            // Attempt silent Google Sign-In once on cold start when an authorized account exists.
            LaunchedEffect(Unit) {
                attemptSilentGoogleSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignedIn = { user -> authViewModel.onGoogleSignInSucceeded(user) },
                    onNoSilentSession = { authViewModel.onSilentCheckFinishedWithoutUser() }
                )
            }

            when (val state = authState) {
                is AuthUiState.Authenticated -> {
                    val uid = state.user.uid
                    key(uid) {
                        val talentVerseViewModel: TalentVerseViewModel = viewModel(
                            key = uid,
                            factory = TalentVerseViewModel.provideFactory(
                                context = applicationContext,
                                authenticatedUser = state.user,
                                initialCloudProfile = state.cloudProfile,
                                initialSyncWarning = state.syncWarning
                            )
                        )
                        val uiState by talentVerseViewModel.uiState.collectAsStateWithLifecycle()
                        val isDarkTheme = when (uiState.themeMode) {
                            ThemeMode.DARK -> true
                            ThemeMode.LIGHT -> false
                            ThemeMode.SYSTEM -> systemDark
                        }

                        // Securely register or refresh the current device's FCM token under /users/{uid}/fcmTokens
                        LaunchedEffect(uid) {
                            FcmTokenManager.syncCurrentTokenForUser(
                                context = applicationContext,
                                userId = uid
                            )
                        }

                        TalentVerseTheme(darkTheme = isDarkTheme) {
                            TalentVerseApp(
                                uiState = uiState,
                                isDarkTheme = isDarkTheme,
                                viewModel = talentVerseViewModel,
                                startDestination = TalentVerseRoutes.HOME,
                                pendingFcmNavigation = fcmNavigationTarget,
                                onConsumeFcmNavigation = { pendingFcmNavigation.value = null },
                                onPushPermissionGranted = {
                                    scope.launch {
                                        FcmTokenManager.syncCurrentTokenForUser(
                                            context = applicationContext,
                                            userId = uid
                                        )
                                    }
                                },
                                onSignOut = {
                                    signOutFromTalentVerse(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onBeforeSignOut = { authViewModel.onPreparingSignOut() },
                                        onBeforeSignOutSuspend = {
                                            FcmTokenManager.unregisterCurrentDeviceToken(
                                                context = applicationContext,
                                                userId = uid
                                            )
                                        }
                                    )
                                }
                            )
                        }
                    }
                }

                else -> {
                    TalentVerseTheme(darkTheme = systemDark) {
                        AuthScreen(
                            authState = state,
                            onContinueWithGoogle = {
                                authViewModel.onSignInStarted()
                                launchInteractiveGoogleSignIn(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSuccess = { user -> authViewModel.onGoogleSignInSucceeded(user) },
                                    onCancelled = { authViewModel.onSignInCancelled() },
                                    onError = { message -> authViewModel.onSignInError(message) }
                                )
                            },
                            onDismissMessage = authViewModel::clearBannerMessages
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureFcmIntent(intent)
    }

    private fun captureFcmIntent(intent: Intent?) {
        FcmNavigationTarget.fromIntent(intent)?.let { target ->
            pendingFcmNavigation.value = target
        }
    }
}
