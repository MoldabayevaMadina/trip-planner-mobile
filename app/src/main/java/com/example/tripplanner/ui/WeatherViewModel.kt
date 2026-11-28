package com.example.tripplanner.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.tripplanner.TripPlannerApplication
import com.example.tripplanner.data.CityNotFoundException
import com.example.tripplanner.data.TripRepository
import com.example.tripplanner.data.TripWeather
import com.example.tripplanner.data.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

/** The screen is always in exactly one of these three states. */
sealed interface WeatherUiState {
    data object Loading : WeatherUiState
    data class Success(val tripTitle: String, val weather: TripWeather) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

class WeatherViewModel(
    savedStateHandle: SavedStateHandle,
    private val tripRepository: TripRepository,
    private val weatherRepository: WeatherRepository,
) : ViewModel() {

    private val tripId: Long = checkNotNull(savedStateHandle.get<Long>("tripId"))

    private val _uiState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /** "Try again" / "Refresh" button. */
    fun retry() = load()

    private fun load() {
        viewModelScope.launch {
            _uiState.value = WeatherUiState.Loading
            _uiState.value = try {
                val trip = tripRepository.observeTrip(tripId).first()
                if (trip == null) {
                    WeatherUiState.Error("Trip not found")
                } else {
                    val weather = weatherRepository.getTripWeather(trip)
                    WeatherUiState.Success(trip.title, weather)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                WeatherUiState.Error(e.toUserMessage())
            }
        }
    }

    private fun Exception.toUserMessage(): String = when (this) {
        is CityNotFoundException -> message ?: "City not found"
        is IOException -> "No internet connection. Check the network and try again."
        is HttpException -> "Weather service error (${code()}). Try again later."
        else -> "Something went wrong: ${message ?: javaClass.simpleName}"
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as TripPlannerApplication
                WeatherViewModel(createSavedStateHandle(), app.repository, app.weatherRepository)
            }
        }
    }
}