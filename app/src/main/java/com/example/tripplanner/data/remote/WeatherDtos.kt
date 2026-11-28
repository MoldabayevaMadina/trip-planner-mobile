package com.example.tripplanner.data.remote


import com.google.gson.annotations.SerializedName

data class GeocodingResponse(
    val results: List<GeocodingResult>?
)

data class GeocodingResult(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val country: String?
)


data class WeatherResponse(
    val daily: DailyDto?
)

data class DailyDto(
    val time: List<String>,
    @SerializedName("weather_code") val weatherCode: List<Int?>?,
    @SerializedName("temperature_2m_max") val tempMax: List<Double?>?,
    @SerializedName("temperature_2m_min") val tempMin: List<Double?>?,
    @SerializedName("precipitation_probability_max") val rainChance: List<Int?>?,
    @SerializedName("precipitation_sum") val rainMm: List<Double?>?
)