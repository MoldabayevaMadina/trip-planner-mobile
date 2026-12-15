package com.example.tripplanner

import android.app.Application
import com.example.tripplanner.data.AuthRepository
import com.example.tripplanner.data.ExploreRepository
import com.example.tripplanner.data.NetworkWeatherRepository
import com.example.tripplanner.data.RoomTripRepository
import com.example.tripplanner.data.TripRepository
import com.example.tripplanner.data.WeatherRepository
import com.example.tripplanner.data.local.TripDatabase
import com.example.tripplanner.data.remote.BackendClient
import com.example.tripplanner.data.remote.RetrofitClient
import com.example.tripplanner.data.session.SessionStore
import com.example.tripplanner.data.sync.TripSyncer
import com.example.tripplanner.notifications.Notifications
import com.example.tripplanner.work.WorkScheduler

/**
 * Manual dependency injection: every repository is created once here
 * and passed to the ViewModels through their factories.
 */
class TripPlannerApplication : Application() {

    // ---------- local storage ----------
    val database: TripDatabase by lazy { TripDatabase.getInstance(this) }
    val sessionStore: SessionStore by lazy { SessionStore(this) }

    // ---------- network ----------
    private val backend: BackendClient by lazy { BackendClient(sessionStore) }

    // ---------- background work ----------
    val workScheduler: WorkScheduler by lazy { WorkScheduler(this) }

    // ---------- repositories ----------

    /** Trips: Room is the source for the screens; changes are synced with the server in the background. */
    val repository: TripRepository by lazy {
        RoomTripRepository(database, onTripsChanged = { workScheduler.syncNow() })
    }

    val tripSyncer: TripSyncer by lazy { TripSyncer(database, backend.api) }

    val exploreRepository: ExploreRepository by lazy { ExploreRepository(database, backend.api) }

    val authRepository: AuthRepository by lazy {
        AuthRepository(database, backend.api, sessionStore, workScheduler, exploreRepository)
    }

    /** Weather from the Open-Meteo REST API (Retrofit). */
    val weatherRepository: WeatherRepository by lazy {
        NetworkWeatherRepository(RetrofitClient.weatherApi)
    }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        workScheduler.schedulePeriodicWork()
        if (sessionStore.current != null) workScheduler.syncNow()     // send what is waiting, get fresh trips
    }
}