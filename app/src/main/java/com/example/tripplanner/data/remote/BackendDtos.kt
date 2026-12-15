package com.example.tripplanner.data.remote

import com.google.gson.annotations.SerializedName

/*
 * Network DTOs for our Django REST API. They mirror the JSON exactly;
 * repositories turn them into Room entities and domain models.
 */

// ---------- auth ----------

data class LoginRequest(val username: String, val password: String)

data class RegisterRequest(val username: String, val email: String, val password: String)

data class RefreshRequest(val refresh: String)

data class TokenPairDto(val access: String, val refresh: String)

data class AccessTokenDto(val access: String)

data class RegisterResponseDto(val user: UserDto, val access: String, val refresh: String)

data class DetailDto(val detail: String?)

data class UserDto(
    val id: Long,
    val username: String,
    val email: String?,
    @SerializedName("date_joined") val dateJoined: String?,
    val profile: ProfileDto?,
    @SerializedName("trips_count") val tripsCount: Int?,
)

data class ProfileDto(
    @SerializedName("home_city") val homeCity: String?,
    val bio: String?,
)

// ---------- lists with pages: {"count", "total_pages", "page", "next", "results"} ----------

data class PageDto<T>(
    val count: Int,
    @SerializedName("total_pages") val totalPages: Int,
    val page: Int,
    val next: String?,
    val results: List<T>,
)

// ---------- trips ----------

data class TripDto(
    val id: Long,
    val title: String,
    val city: String,
    val country: CountryShortDto?,
    @SerializedName("start_date") val startDate: String,   // "2026-12-20"
    @SerializedName("end_date") val endDate: String,
    val notes: String?,
)

data class CountryShortDto(val id: Long, val code: String, val name: String)

/** Body of POST /api/trips/ and PATCH /api/trips/{id}/ */
data class TripRequest(
    val title: String,
    val city: String,
    @SerializedName("start_date") val startDate: String,
    @SerializedName("end_date") val endDate: String,
    val notes: String,
)

// ---------- explore ----------

data class CountryDto(
    val id: Long,
    val code: String,
    val name: String,
    @SerializedName("visa_free") val visaFree: Boolean,
    @SerializedName("visa_free_days") val visaFreeDays: Int?,
    @SerializedName("trips_count") val tripsCount: Int?,
)

data class PopularPlaceDto(
    val id: Long,
    val name: String,
    val address: String?,
    val category: String?,
    @SerializedName("trips_count") val tripsCount: Int?,
)