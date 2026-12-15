package com.example.tripplanner.data.remote

import com.example.tripplanner.BuildConfig
import com.example.tripplanner.data.session.SessionStore
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Retrofit for our backend. The address is set in app/build.gradle.kts (API_BASE_URL):
 * http://10.0.2.2:8080/ is "localhost of the computer" seen from the Android emulator.
 */
class BackendClient(sessionStore: SessionStore) {

    private val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }

    private val plainClient = OkHttpClient.Builder()
        .addInterceptor(logging)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)      // creating a trip geocodes the city on the server
        .build()

    private val refreshApi: AuthRefreshApi = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(plainClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(AuthRefreshApi::class.java)

    private val authClient = plainClient.newBuilder()
        .addInterceptor(AuthInterceptor(sessionStore))
        .authenticator(TokenAuthenticator(sessionStore, refreshApi))
        .build()

    val api: BackendApi = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(authClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(BackendApi::class.java)
}