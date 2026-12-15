package com.example.tripplanner.data

/** Domain models for data that comes from our backend (shown on the Explore and Profile screens). */

data class UserProfile(
    val id: Long,
    val username: String,
    val email: String,
    val homeCity: String,
    val bio: String,
    val dateJoined: String,      // "2026-12-12"
    val tripsCount: Int,
    val updatedAt: Long,         // when the copy in Room was refreshed (epoch millis)
)

data class Country(
    val code: String,
    val name: String,
    val visaFree: Boolean,
    val visaFreeDays: Int?,
    val tripsCount: Int,         // trips of the logged-in user; always 0 for a guest
    val updatedAt: Long,
) {
    /** "TR" → 🇹🇷 */
    val flag: String
        get() = code.uppercase().map { Character.toChars(127397 + it.code).concatToString() }.joinToString("")
}

data class PopularPlace(
    val id: Long,
    val name: String,
    val address: String,
    val category: PlaceCategory,
    val tripsCount: Int,
    val updatedAt: Long,
)

/** Result of one synchronization run. */
data class SyncReport(
    val uploaded: Int = 0,           // trips created / changed / deleted on the server
    val downloaded: Int = 0,         // new trips that came from the server (e.g. created on the website)
    val removedRemotely: Int = 0,    // trips deleted on the website → deleted on the phone
    val failed: Int = 0,             // changes the server rejected (e.g. city not found)
    val firstError: String? = null,
)