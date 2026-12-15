package com.example.tripplanner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.tripplanner.TripPlannerApplication
import com.example.tripplanner.data.Country
import com.example.tripplanner.data.ExploreRepository
import com.example.tripplanner.data.PopularPlace
import com.example.tripplanner.data.remote.toUserMessage
import com.example.tripplanner.data.session.SessionStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ExploreTab(val label: String) { PLACES("📍 Popular places"), COUNTRIES("🌍 Countries") }

data class ExploreUiState(
    val tab: ExploreTab = ExploreTab.PLACES,
    val places: List<PopularPlace> = emptyList(),
    val countries: List<Country> = emptyList(),
    val visaFreeOnly: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: String? = null,          // the last refresh failed (the cached data is still shown)
    val updatedAt: Long? = null,
) {
    val hasData: Boolean get() = places.isNotEmpty() || countries.isNotEmpty()
}

private data class ExploreControls(
    val tab: ExploreTab = ExploreTab.PLACES,
    val visaFreeOnly: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: String? = null,
)

/** Public catalog for guests and users: read from Room, refreshed from the server when the screen opens. */
class ExploreViewModel(
    private val repository: ExploreRepository,
    sessionStore: SessionStore,
) : ViewModel() {

    private val controls = MutableStateFlow(ExploreControls())

    val uiState: StateFlow<ExploreUiState> = combine(
        repository.observePopularPlaces(),
        repository.observeCountries(),
        sessionStore.session,
        controls,
    ) { places, countries, session, c ->
        ExploreUiState(
            tab = c.tab,
            places = places,
            countries = if (c.visaFreeOnly) countries.filter { it.visaFree } else countries,
            visaFreeOnly = c.visaFreeOnly,
            isLoggedIn = session != null,
            isRefreshing = c.isRefreshing,
            error = c.error,
            updatedAt = (places.map { it.updatedAt } + countries.map { it.updatedAt }).maxOrNull(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExploreUiState(isRefreshing = true))

    init {
        refresh()                                   // automatic refresh when the screen is opened
        viewModelScope.launch {                     // login / logout → the trip counts per country change
            sessionStore.session.map { it?.username }.distinctUntilChanged().drop(1).collect { refresh() }
        }
    }

    fun refresh() {
        if (controls.value.isRefreshing && uiState.value.hasData) return
        controls.update { it.copy(isRefreshing = true, error = null) }
        viewModelScope.launch {
            val error = try {
                repository.refresh()
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.toUserMessage()
            }
            controls.update { it.copy(isRefreshing = false, error = error) }
        }
    }

    fun selectTab(tab: ExploreTab) = controls.update { it.copy(tab = tab) }

    fun setVisaFreeOnly(value: Boolean) = controls.update { it.copy(visaFreeOnly = value) }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as TripPlannerApplication
                ExploreViewModel(app.exploreRepository, app.sessionStore)
            }
        }
    }
}