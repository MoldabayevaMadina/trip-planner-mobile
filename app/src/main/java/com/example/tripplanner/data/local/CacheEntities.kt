package com.example.tripplanner.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/*
 * Copies of data downloaded from our backend (added in database version 2).
 * The screens always read these tables, so the data is also shown offline.
 * A refresh replaces the rows with fresh ones from the server.
 */

/** Table "countries_cache": GET /api/countries/ */
@Entity(tableName = "countries_cache")
data class CountryCacheEntity(
    @PrimaryKey val code: String,
    val name: String,
    val visaFree: Boolean,
    val visaFreeDays: Int?,
    val tripsCount: Int,
    val updatedAt: Long,
)

/** Table "popular_places_cache": GET /api/places/popular/ */
@Entity(tableName = "popular_places_cache")
data class PopularPlaceCacheEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val address: String,
    val category: String,
    val tripsCount: Int,
    val position: Int,
    val updatedAt: Long,
)

/** Table "profile_cache": GET /api/auth/me/ (one row: the logged-in user). */
@Entity(tableName = "profile_cache")
data class ProfileCacheEntity(
    @PrimaryKey val id: Long,
    val username: String,
    val email: String,
    val homeCity: String,
    val bio: String,
    val dateJoined: String,
    val tripsCount: Int,
    val updatedAt: Long,
)