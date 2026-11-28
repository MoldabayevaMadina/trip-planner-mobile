package com.example.tripplanner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.tripplanner.data.DayWeather
import com.example.tripplanner.data.TripWeather
import com.example.tripplanner.data.WeatherSource
import com.example.tripplanner.ui.components.EmptyState
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun WeatherRoute(
    onBack: () -> Unit,
    viewModel: WeatherViewModel = viewModel(factory = WeatherViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    WeatherScreen(state = state, onBack = onBack, onRetry = viewModel::retry)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    state: WeatherUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (state is WeatherUiState.Success) "Weather · ${state.tripTitle}" else "Weather",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { TextButton(onClick = onBack) { Text("←") } },
                actions = {
                    if (state is WeatherUiState.Success) TextButton(onClick = onRetry) { Text("Refresh") }
                },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                WeatherUiState.Loading -> LoadingContent()
                is WeatherUiState.Error -> ErrorContent(message = state.message, onRetry = onRetry)
                is WeatherUiState.Success -> WeatherList(weather = state.weather)
            }
        }
    }
}

@Composable
private fun LoadingContent() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text("Loading weather…", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ErrorContent(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("⚠️", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(12.dp))
        Text(message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRetry) { Text("Try again") }
    }
}

@Composable
private fun WeatherList(weather: TripWeather) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { WeatherHeader(weather) }
        if (weather.days.isEmpty()) {
            item { EmptyState(message = "No weather data for these dates.") }
        }
        itemsIndexed(weather.days, key = { _, day -> day.date.toString() }) { index, day ->
            DayWeatherCard(dayNumber = index + 1, day = day)
        }
    }
}

@Composable
private fun WeatherHeader(weather: TripWeather) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("📍 ${weather.place}", style = MaterialTheme.typography.titleMedium)
            Text(weather.source.label, style = MaterialTheme.typography.bodyMedium)
            val note = when (weather.source) {
                WeatherSource.FORECAST -> "Forecast from Open-Meteo."
                WeatherSource.PAST -> "The weather that actually was on the trip days."
                WeatherSource.LAST_YEAR ->
                    "The trip is more than 16 days away, so there is no forecast yet. " +
                            "This is the real weather on the same dates last year."
            }
            Text(note, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private val dayFormat = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)

@Composable
private fun DayWeatherCard(dayNumber: Int, day: DayWeather) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(day.emoji, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Day $dayNumber · ${day.date.format(dayFormat)}", style = MaterialTheme.typography.titleSmall)
                Text(day.description, style = MaterialTheme.typography.bodyMedium)
                rainText(day)?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(temp(day.tempMax), style = MaterialTheme.typography.titleMedium)
                Text(temp(day.tempMin), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun temp(value: Double?): String = value?.let { "${it.roundToInt()}°" } ?: "–"

private fun rainText(day: DayWeather): String? =
    day.rainChance?.let { "💧 $it% chance of rain" }
        ?: day.rainMm?.let { "💧 ${String.format(Locale.US, "%.1f", it)} mm" }