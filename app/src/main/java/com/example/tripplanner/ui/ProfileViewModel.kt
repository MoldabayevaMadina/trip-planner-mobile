package com.example.tripplanner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.tripplanner.TripPlannerApplication
import com.example.tripplanner.data.AuthRepository
import com.example.tripplanner.data.TripRepository
import com.example.tripplanner.data.UserProfile
import com.example.tripplanner.data.remote.toUserMessage
import com.example.tripplanner.data.session.SessionStore
import com.example.tripplanner.work.WorkScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val isLoggedIn: Boolean = false,
    val profile: UserProfile? = null,        // from Room: also visible offline
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val pendingCount: Int = 0,
    val isSyncing: Boolean = false,
    val lastSyncAt: Long? = null,
    val isLoggingOut: Boolean = false,
    val loggedOut: Boolean = false,          // one-time event: the screen navigates to Explore
)

private data class ProfileControls(
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val isLoggingOut: Boolean = false,
    val loggedOut: Boolean = false,
)

class ProfileViewModel(
    private val authRepository: AuthRepository,
    tripRepository: TripRepository,
    sessionStore: SessionStore,
    private val workScheduler: WorkScheduler,
) : ViewModel() {

    private val controls = MutableStateFlow(ProfileControls())

    private val syncInfo = combine(
        tripRepository.observePendingCount(),
        workScheduler.observeSyncing(),
        sessionStore.lastSyncAt,
    ) { pending, syncing, lastSync -> Triple(pending, syncing, lastSync) }

    val uiState: StateFlow<ProfileUiState> = combine(
        authRepository.session,
        authRepository.observeProfile(),
        syncInfo,
        controls,
    ) { session, profile, (pending, syncing, lastSync), c ->
        ProfileUiState(
            isLoggedIn = session != null && session.username.isNotEmpty(),
            profile = profile,
            isRefreshing = c.isRefreshing,
            error = c.error,
            pendingCount = pending,
            isSyncing = syncing,
            lastSyncAt = lastSync,
            isLoggingOut = c.isLoggingOut,
            loggedOut = c.loggedOut,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())

    init {
        refresh()     // fresh profile every time the screen is opened
    }

    fun refresh() {
        if (authRepository.session.value == null) return
        controls.update { it.copy(isRefreshing = true, error = null) }
        viewModelScope.launch {
            val error = try {
                authRepository.refreshProfile()
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.toUserMessage()
            }
            controls.update { it.copy(isRefreshing = false, error = error) }
        }
    }

    fun syncNow() = workScheduler.syncNow()

    fun logout() {
        controls.update { it.copy(isLoggingOut = true) }
        viewModelScope.launch {
            authRepository.logout()           // finishes before the screen leaves (else it would be cancelled)
            controls.update { ProfileControls(loggedOut = true) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as TripPlannerApplication
                ProfileViewModel(app.authRepository, app.repository, app.sessionStore, app.workScheduler)
            }
        }
    }
}