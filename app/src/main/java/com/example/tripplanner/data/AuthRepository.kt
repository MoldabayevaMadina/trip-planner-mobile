package com.example.tripplanner.data

import androidx.room.withTransaction
import com.example.tripplanner.data.local.ProfileCacheEntity
import com.example.tripplanner.data.local.TripDatabase
import com.example.tripplanner.data.local.toUserProfile
import com.example.tripplanner.data.remote.BackendApi
import com.example.tripplanner.data.remote.LoginRequest
import com.example.tripplanner.data.remote.RefreshRequest
import com.example.tripplanner.data.remote.RegisterRequest
import com.example.tripplanner.data.remote.UserDto
import com.example.tripplanner.data.remote.retryIO
import com.example.tripplanner.data.session.Session
import com.example.tripplanner.data.session.SessionStore
import com.example.tripplanner.work.WorkScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

/** Sign up, log in, log out and the profile of the logged-in user (from our backend, cached in Room). */
class AuthRepository(
    private val db: TripDatabase,
    private val api: BackendApi,
    private val sessionStore: SessionStore,
    private val workScheduler: WorkScheduler,
    private val exploreRepository: ExploreRepository,
) {
    val session: StateFlow<Session?> = sessionStore.session

    fun observeProfile(): Flow<UserProfile?> = db.cacheDao().observeProfile().map { it?.toUserProfile() }

    suspend fun login(username: String, password: String) {
        val tokens = api.login(LoginRequest(username, password))
        finishLogin(tokens.access, tokens.refresh)
    }

    suspend fun register(username: String, email: String, password: String) {
        val result = api.register(RegisterRequest(username, email, password))
        finishLogin(result.access, result.refresh)
    }

    private suspend fun finishLogin(access: String, refresh: String) {
        val previousUser = sessionStore.lastUsername()
        sessionStore.save(Session(access, refresh, username = ""))   // tokens first: /auth/me/ needs them
        val me = try {
            api.me()
        } catch (e: Exception) {
            sessionStore.clear()
            throw e
        }
        // another account logged in on this phone → the old trips must not be mixed in
        if (previousUser != null && previousUser != me.username) wipeLocalData()
        db.cacheDao().replaceProfile(me.toCache())
        sessionStore.save(Session(access, refresh, me.username))

        workScheduler.syncNow()                         // download this user's trips from the server
        runCatching { exploreRepository.refresh() }     // the countries now show the user's trip counts
    }

    /** GET /api/auth/me/ → Room. Throws if there is no connection (the cached profile stays). */
    suspend fun refreshProfile() {
        val me = retryIO { api.me() }
        db.cacheDao().replaceProfile(me.toCache())
    }

    /**
     * Revokes the refresh token on the server (if possible), forgets the session
     * and removes this account's data from the phone.
     */
    suspend fun logout() {
        sessionStore.current?.let { session ->
            runCatching { api.logout(RefreshRequest(session.refresh)) }   // offline: log out locally anyway
        }
        sessionStore.clear()
        workScheduler.cancelSync()
        wipeLocalData()
        runCatching { exploreRepository.refresh() }     // guest view: no personal trip counts
    }

    private suspend fun wipeLocalData() {
        db.withTransaction {
            db.tripDao().deleteAllTrips()                // places, packing, history go too (CASCADE)
            db.cacheDao().clearProfile()
        }
    }

    private fun UserDto.toCache() = ProfileCacheEntity(
        id = id,
        username = username,
        email = email.orEmpty(),
        homeCity = profile?.homeCity.orEmpty(),
        bio = profile?.bio.orEmpty(),
        dateJoined = dateJoined?.take(10).orEmpty(),     // "2026-12-12T10:00:00+05:00" → "2026-12-12"
        tripsCount = tripsCount ?: 0,
        updatedAt = System.currentTimeMillis(),
    )
}