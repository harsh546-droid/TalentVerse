package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.auth.AuthUiState
import com.example.data.auth.AuthenticatedUser
import com.example.data.auth.FirestoreUserProfileRepository
import com.example.data.auth.UserProfileCloudRepository
import com.example.data.firebase.friendlyFirestoreMessage
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(
    private val userProfileRepository: UserProfileCloudRepository,
    private val auth: FirebaseAuth = Firebase.auth
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthUiState>(AuthUiState.CheckingSession)
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private var activeSyncJob: Job? = null
    private var syncedUid: String? = null

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val firebaseUser = firebaseAuth.currentUser
        if (firebaseUser == null) {
            activeSyncJob?.cancel()
            activeSyncJob = null
            syncedUid = null
            val current = _authState.value
            if (current !is AuthUiState.Unauthenticated) {
                _authState.value = AuthUiState.Unauthenticated()
            }
        } else {
            val authUser = AuthenticatedUser.fromFirebaseUser(firebaseUser)
            if (syncedUid != authUser.uid || _authState.value !is AuthUiState.Authenticated) {
                syncProfileForUser(authUser)
            }
        }
    }

    init {
        auth.addAuthStateListener(authStateListener)
    }

    fun onSilentCheckFinishedWithoutUser() {
        if (auth.currentUser == null && _authState.value is AuthUiState.CheckingSession) {
            _authState.value = AuthUiState.Unauthenticated()
        }
    }

    fun onSignInStarted() {
        _authState.value = AuthUiState.Unauthenticated(
            isSigningIn = true,
            infoMessage = null,
            errorMessage = null
        )
    }

    fun onSignInCancelled() {
        _authState.value = AuthUiState.Unauthenticated(
            isSigningIn = false,
            infoMessage = "Sign-in was cancelled. Tap Continue with Google whenever you're ready.",
            errorMessage = null
        )
    }

    fun onSignInError(message: String) {
        _authState.value = AuthUiState.Unauthenticated(
            isSigningIn = false,
            infoMessage = null,
            errorMessage = message
        )
    }

    fun clearBannerMessages() {
        val current = _authState.value
        if (current is AuthUiState.Unauthenticated) {
            _authState.value = current.copy(infoMessage = null, errorMessage = null)
        }
    }

    fun onGoogleSignInSucceeded(user: AuthenticatedUser) {
        syncProfileForUser(user)
    }

    fun onPreparingSignOut() {
        activeSyncJob?.cancel()
        activeSyncJob = null
        syncedUid = null
    }

    private fun syncProfileForUser(user: AuthenticatedUser) {
        activeSyncJob?.cancel()
        _authState.value = AuthUiState.SyncingProfile(user)
        activeSyncJob = viewModelScope.launch {
            val syncResult = userProfileRepository.syncUserProfileOnSignIn(user)
            if (auth.currentUser?.uid != user.uid) {
                _authState.value = AuthUiState.Unauthenticated()
                return@launch
            }
            syncedUid = user.uid
            syncResult.fold(
                onSuccess = { profile ->
                    _authState.value = AuthUiState.Authenticated(
                        user = user,
                        cloudProfile = profile,
                        syncWarning = null
                    )
                },
                onFailure = { error ->
                    val warning = friendlyFirestoreMessage(
                        error,
                        "Signed in with Google, but cloud profile sync will retry when online."
                    )
                    _authState.value = AuthUiState.Authenticated(
                        user = user,
                        cloudProfile = null,
                        syncWarning = warning
                    )
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        auth.removeAuthStateListener(authStateListener)
        activeSyncJob?.cancel()
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val repo = FirestoreUserProfileRepository(appContext)
                    return AuthViewModel(userProfileRepository = repo) as T
                }
            }
        }
    }
}
