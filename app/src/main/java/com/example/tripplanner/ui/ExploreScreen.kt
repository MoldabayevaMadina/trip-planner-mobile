package com.example.tripplanner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.tripplanner.data.Country
import com.example.tripplanner.data.PopularPlace
import com.example.tripplanner.ui.components.EmptyState
import com.example.tripplanner.ui.components.ErrorState
import com.example.tripplanner.ui.components.LoadingState
import com.example.tripplanner.ui.components.OfflineBanner

@Composable
fun ExploreRoute(
    onLogin: () -> Unit,
    viewModel: ExploreViewModel = viewModel(factory = ExploreViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ExploreScreen(
        state = state,
        onTabChange = viewModel::selectTab,
        onVisaFreeOnlyChange = viewModel::setVisaFreeOnly,
        onRefresh = viewModel::refresh,
        onLogin = onLogin,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    state: ExploreUiState,
    onTabChange: (ExploreTab) -> Unit,
    onVisaFreeOnlyChange: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onLogin: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Explore") },
                actions = {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.padding(end = 16.dp).size(20.dp), strokeWidth = 2.dp)
                    } else {
                        TextButton(onClick = onRefresh) { Text("⟳ Refresh") }
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = state.tab.ordinal) {
                ExploreTab.entries.forEach { tab ->
                    Tab(selected = state.tab == tab, onClick = { onTabChange(tab) }, text = { Text(tab.label) })
                }
            }
            when {
                // nothing saved yet: a full-screen state
                !state.hasData && state.isRefreshing -> LoadingState("Loading the catalog…")
                !state.hasData && state.error != null -> ErrorState(state.error, onRetry = onRefresh)
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.error != null) {
                        item { OfflineBanner(updatedAt = state.updatedAt, onRetry = onRefresh) }
                    }
                    if (!state.isLoggedIn) {
                        item {
                            Card(onClick = onLogin, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "👋 You are browsing as a guest. Log in to plan your own trips, " +
                                            "sync them with the website and see your trips in every country.",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }
                    when (state.tab) {
                        ExploreTab.PLACES -> placesSection(state.places)
                        ExploreTab.COUNTRIES -> countriesSection(state, onVisaFreeOnlyChange)
                    }
                }
            }
        }
    }
}

private fun LazyListScope.placesSection(places: List<PopularPlace>) {
    item {
        Text("Places planned in the most trips", style = MaterialTheme.typography.titleMedium)
    }
    if (places.isEmpty()) {
        item { EmptyState(message = "No popular places yet") }
    }
    items(places, key = { "place-${it.id}" }) { place ->
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(place.category.emoji, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(place.name, style = MaterialTheme.typography.titleSmall)
                    if (place.address.isNotBlank()) {
                        Text(place.address, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                    }
                }
                Text(
                    "${place.tripsCount} trip${if (place.tripsCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private fun LazyListScope.countriesSection(state: ExploreUiState, onVisaFreeOnlyChange: (Boolean) -> Unit) {
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !state.visaFreeOnly, onClick = { onVisaFreeOnlyChange(false) }, label = { Text("All") })
            FilterChip(selected = state.visaFreeOnly, onClick = { onVisaFreeOnlyChange(true) }, label = { Text("🛂 Visa-free") })
        }
    }
    item {
        Text(
            "⚠ Visa rules change: always check the official rules before a trip.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    if (state.countries.isEmpty()) {
        item { EmptyState(message = "No countries match the filter") }
    }
    items(state.countries, key = { "country-${it.code}" }) { country ->
        CountryRow(country = country, showMyTrips = state.isLoggedIn)
    }
}

@Composable
private fun CountryRow(country: Country, showMyTrips: Boolean) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(country.flag, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(country.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = if (country.visaFree) {
                        "🛂 Visa-free" + (country.visaFreeDays?.let { " · $it days" } ?: "")
                    } else {
                        "Visa required"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            // only for a logged-in user: the server counts the trips of this user
            if (showMyTrips && country.tripsCount > 0) {
                Text(
                    "${country.tripsCount} my trip${if (country.tripsCount == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}