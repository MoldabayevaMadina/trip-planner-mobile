package com.example.tripplanner.ui

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.tripplanner.TripPlannerApplication
import com.example.tripplanner.ui.components.LoginPrompt

object Routes {
    const val EXPLORE = "explore"
    const val TRIPS = "trips"
    const val PROFILE = "profile"
    const val LOGIN = "login?signup={signup}"
    const val TRIP = "trip/{tripId}"
    const val TRIP_FORM = "trip_form?tripId={tripId}"
    const val WEATHER = "weather/{tripId}"

    fun login(signUp: Boolean = false) = "login?signup=$signUp"
    fun trip(id: Long) = "trip/$id"
    fun tripForm(id: Long? = null) = if (id == null) "trip_form" else "trip_form?tripId=$id"
    fun weather(id: Long) = "weather/$id"
}

/** The three tabs of the bottom bar. Explore is open to everybody, the others need an account. */
private enum class BottomTab(val route: String, val icon: String, val label: String) {
    EXPLORE(Routes.EXPLORE, "🧭", "Explore"),
    TRIPS(Routes.TRIPS, "🧳", "My trips"),
    PROFILE(Routes.PROFILE, "👤", "Profile"),
}

@Composable
fun TripPlannerNavHost(navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    val app = context.applicationContext as TripPlannerApplication

    // the session lives in DataStore, so after a restart the user is still logged in
    val session by app.sessionStore.session.collectAsStateWithLifecycle()
    val isLoggedIn = session?.username?.isNotEmpty() == true

    // chosen once, when the app starts: a logged-in user starts with the trips, a guest with Explore
    val startDestination = remember { if (isLoggedIn) Routes.TRIPS else Routes.EXPLORE }

    AskNotificationPermissionOnce(isLoggedIn)

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = BottomTab.entries.any { it.route == currentRoute }

    val openLogin = { signUp: Boolean -> navController.navigate(Routes.login(signUp)) }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    BottomTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Text(tab.icon) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { outerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            // inner screens have their own Scaffold with a top bar: here only the bottom bar's space is taken,
            // the status bar at the top is still handled by each screen's TopAppBar
            modifier = Modifier
                .padding(bottom = outerPadding.calculateBottomPadding())
                .consumeWindowInsets(PaddingValues(bottom = outerPadding.calculateBottomPadding())),
        ) {

            composable(Routes.EXPLORE) {
                ExploreRoute(onLogin = { openLogin(false) })
            }

            composable(Routes.TRIPS) {
                RequireLogin(
                    isLoggedIn = isLoggedIn,
                    title = "Plan your trips",
                    text = "Log in to create trips. They are saved on the phone, work offline " +
                            "and are synced with the website.",
                    onLogin = openLogin,
                ) {
                    TripsListRoute(
                        onTripClick = { id -> navController.navigate(Routes.trip(id)) },
                        onAddTrip = { navController.navigate(Routes.tripForm()) },
                    )
                }
            }

            composable(Routes.PROFILE) {
                ProfileRoute(
                    onLogin = { openLogin(false) },
                    onSignUp = { openLogin(true) },
                    onLoggedOut = {
                        navController.navigate(Routes.EXPLORE) {
                            popUpTo(navController.graph.id) { inclusive = true }
                        }
                    },
                )
            }

            composable(
                route = Routes.LOGIN,
                arguments = listOf(navArgument("signup") {
                    type = NavType.BoolType
                    defaultValue = false
                }),
            ) {
                LoginRoute(
                    onBack = { navController.navigateUp() },
                    onDone = {
                        navController.navigate(Routes.TRIPS) {
                            popUpTo(navController.graph.id) { inclusive = true }
                        }
                    },
                )
            }

            composable(
                route = Routes.TRIP,
                arguments = listOf(navArgument("tripId") { type = NavType.LongType }),
            ) {
                RequireLogin(isLoggedIn, onLogin = openLogin) {
                    TripDetailRoute(
                        onBack = { navController.navigateUp() },
                        onEdit = { id -> navController.navigate(Routes.tripForm(id)) },
                        onWeather = { id -> navController.navigate(Routes.weather(id)) },
                    )
                }
            }

            composable(
                route = Routes.TRIP_FORM,
                arguments = listOf(navArgument("tripId") {
                    type = NavType.LongType
                    defaultValue = TripFormViewModel.NEW_TRIP
                }),
            ) {
                RequireLogin(isLoggedIn, onLogin = openLogin) {
                    TripFormRoute(
                        onBack = { navController.navigateUp() },
                        onSaved = { id, isNew ->
                            if (isNew) {
                                navController.navigate(Routes.trip(id)) { popUpTo(Routes.TRIPS) }
                            } else {
                                navController.navigateUp()
                            }
                        },
                    )
                }
            }

            composable(
                route = Routes.WEATHER,
                arguments = listOf(navArgument("tripId") { type = NavType.LongType }),
            ) {
                RequireLogin(isLoggedIn, onLogin = openLogin) {
                    WeatherRoute(onBack = { navController.navigateUp() })
                }
            }
        }
    }
}

/**
 * Guard for restricted screens: a guest (or a user whose session expired) sees a login prompt
 * instead of the screen, even if the route was opened directly.
 */
@Composable
private fun RequireLogin(
    isLoggedIn: Boolean,
    onLogin: (signUp: Boolean) -> Unit,
    title: String = "Log in to continue",
    text: String = "This part of the app is only for registered users.",
    content: @Composable () -> Unit,
) {
    if (isLoggedIn) {
        content()
    } else {
        LoginPrompt(title = title, text = text, onLogin = { onLogin(false) }, onSignUp = { onLogin(true) })
    }
}

/** Android 13+: asks for the notification permission once, right after the first login. */
@Composable
private fun AskNotificationPermissionOnce(isLoggedIn: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(isLoggedIn) {
        val prefs = context.getSharedPreferences("app", Context.MODE_PRIVATE)
        if (isLoggedIn && !prefs.getBoolean(ASKED_KEY, false)) {
            prefs.edit().putBoolean(ASKED_KEY, true).apply()
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

private const val ASKED_KEY = "notification_permission_asked"