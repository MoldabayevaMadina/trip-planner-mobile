package com.example.tripplanner.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.tripplanner.notifications.Notifications
import com.example.tripplanner.ui.components.ErrorState
import com.example.tripplanner.ui.components.LoadingState
import com.example.tripplanner.ui.components.LoginPrompt
import com.example.tripplanner.ui.components.OfflineBanner
import com.example.tripplanner.ui.components.formatTime

@Composable
fun ProfileRoute(
    onLogin: () -> Unit,
    onSignUp: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // notification status is read again every time the user comes back (e.g. from the system settings)
    var notificationsOn by remember { mutableStateOf(Notifications.canPost(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { notificationsOn = Notifications.canPost(context) }

    val openSettings = {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsOn = Notifications.canPost(context)
        // refused earlier → Android shows no dialog any more: open the app's notification settings
        if (!notificationsOn) openSettings()
    }
    val enableNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openSettings()
        }
    }

    LaunchedEffect(state.loggedOut) {
        if (state.loggedOut) onLoggedOut()
    }

    if (!state.isLoggedIn) {
        LoginPrompt(
            title = "Your profile",
            text = "Create an account to save your trips on the server and open them on the website too.",
            onLogin = onLogin,
            onSignUp = onSignUp,
        )
        return
    }

    ProfileScreen(
        state = state,
        notificationsOn = notificationsOn,
        onEnableNotifications = enableNotifications,
        onRefresh = viewModel::refresh,
        onSync = viewModel::syncNow,
        onLogout = viewModel::logout,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    state: ProfileUiState,
    notificationsOn: Boolean,
    onEnableNotifications: () -> Unit,
    onRefresh: () -> Unit,
    onSync: () -> Unit,
    onLogout: () -> Unit,
) {
    var confirmLogout by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile") },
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
        val profile = state.profile
        when {
            profile == null && state.isRefreshing -> LoadingState("Loading the profile…", Modifier.padding(padding))
            profile == null -> ErrorState(
                message = state.error ?: "The profile is not loaded yet",
                onRetry = onRefresh,
                modifier = Modifier.padding(padding),
            )
            else -> Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.error != null) OfflineBanner(updatedAt = profile.updatedAt, onRetry = onRefresh)

                // ----- account (from GET /api/auth/me/) -----
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("👤 ${profile.username}", style = MaterialTheme.typography.headlineSmall)
                        if (profile.email.isNotBlank()) Text(profile.email, style = MaterialTheme.typography.bodyMedium)
                        if (profile.homeCity.isNotBlank()) Text("🏠 ${profile.homeCity}", style = MaterialTheme.typography.bodyMedium)
                        if (profile.bio.isNotBlank()) Text(profile.bio, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Member since ${profile.dateJoined} · ${profile.tripsCount} trips on the server",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // ----- synchronization -----
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("🔄 Synchronization", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = state.lastSyncAt?.let { "Last sync: ${formatTime(it)}" } ?: "Not synced yet",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = if (state.pendingCount == 0) "✅ All changes are on the server"
                            else "⏳ ${state.pendingCount} change(s) waiting for the internet",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = onSync, enabled = !state.isSyncing) { Text("Sync now") }
                            if (state.isSyncing) {
                                Spacer(Modifier.width(12.dp))
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                }

                // ----- notifications -----
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("🔔 Notifications", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (notificationsOn) "On: reminders the day before a trip and sync results"
                            else "Off: you won't get trip reminders",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (!notificationsOn) {
                            OutlinedButton(onClick = onEnableNotifications) { Text("Turn on notifications") }
                        }
                    }
                }

                Spacer(Modifier.size(8.dp))
                Button(
                    onClick = { confirmLogout = true },
                    enabled = !state.isLoggingOut,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (state.isLoggingOut) "Logging out…" else "Log out") }
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Log out?") },
            text = {
                Text(
                    if (state.pendingCount > 0) {
                        "⚠ ${state.pendingCount} change(s) are not on the server yet and will be lost. " +
                                "Connect to the internet and press \"Sync now\" first."
                    } else {
                        "Your trips stay on the server. They will be downloaded again when you log in."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmLogout = false; onLogout() }) { Text("Log out") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("Cancel") }
            },
        )
    }
}