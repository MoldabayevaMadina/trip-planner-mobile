package com.example.tripplanner

import android.app.Application
import com.example.tripplanner.data.NetworkWeatherRepository
import com.example.tripplanner.data.RoomTripRepository
import com.example.tripplanner.data.TripRepository
import com.example.tripplanner.data.WeatherRepository
import com.example.tripplanner.data.local.TripDatabase
import com.example.tripplanner.data.remote.RetrofitClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TripPlannerApplication : Application() {

    /** Lives as long as the app; used for work that doesn't belong to one screen. */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Local data: trips, places, packing list, status history (Room). */
    val repository: TripRepository by lazy {
        RoomTripRepository(TripDatabase.getInstance(this))
    }

    /** Remote data: weather from the Open-Meteo REST API (Retrofit). */
    val weatherRepository: WeatherRepository by lazy {
        NetworkWeatherRepository(RetrofitClient.weatherApi)
    }

    override fun onCreate() {
        super.onCreate()

        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        if (!prefs.getBoolean("sample_added", false)) {
            applicationScope.launch {
                repository.addSampleData()
                prefs.edit().putBoolean("sample_added", true).apply()
            }
        }
    }
}