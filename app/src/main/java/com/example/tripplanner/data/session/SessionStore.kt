package com.example.tripplanner.data.session

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

/** The logged-in user: JWT tokens from our backend + the username. */
data class Session(val access: String, val refresh: String, val username: String)

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "session")

/**
 * Keeps the session in DataStore, so the user stays logged in after the app is closed or restarted.
 * [current] is a copy in memory for the OkHttp interceptor (it can't wait for a coroutine).
 */
class SessionStore(context: Context) {

    private val store = context.applicationContext.sessionDataStore

    private val _session = MutableStateFlow<Session?>(null)
    val session: StateFlow<Session?> = _session.asStateFlow()

    val current: Session? get() = _session.value

    /** When the last successful sync finished (epoch millis), for the Profile screen. */
    val lastSyncAt: Flow<Long?> = store.data.map { it[LAST_SYNC_AT] }

    init {
        // read once at start-up: the first screen must already know if the user is logged in
        _session.value = runBlocking { readSession(store.data.first()) }
    }

    private fun readSession(prefs: Preferences): Session? {
        val access = prefs[ACCESS] ?: return null
        val refresh = prefs[REFRESH] ?: return null
        return Session(access, refresh, prefs[USERNAME].orEmpty())
    }

    suspend fun save(session: Session) {
        store.edit {
            it[ACCESS] = session.access
            it[REFRESH] = session.refresh
            it[USERNAME] = session.username
            if (session.username.isNotEmpty()) it[LAST_USERNAME] = session.username
        }
        _session.value = session
    }

    suspend fun updateAccess(access: String) {
        val old = current ?: return
        store.edit { it[ACCESS] = access }
        _session.value = old.copy(access = access)
    }

    suspend fun clear() {
        store.edit {
            it.remove(ACCESS)
            it.remove(REFRESH)
            it.remove(USERNAME)
        }
        _session.value = null
    }

    /** The user whose trips are on this phone (kept after logout to detect another account). */
    suspend fun lastUsername(): String? = store.data.first()[LAST_USERNAME]

    suspend fun setLastSyncAt(millis: Long) {
        store.edit { it[LAST_SYNC_AT] = millis }
    }

    // OkHttp's authenticator runs on a background thread and is not a coroutine
    fun updateAccessBlocking(access: String) = runBlocking { updateAccess(access) }
    fun clearBlocking() = runBlocking { clear() }

    private companion object {
        val ACCESS = stringPreferencesKey("access")
        val REFRESH = stringPreferencesKey("refresh")
        val USERNAME = stringPreferencesKey("username")
        val LAST_USERNAME = stringPreferencesKey("last_username")
        val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
    }
}