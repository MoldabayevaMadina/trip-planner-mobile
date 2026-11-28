package com.example.tripplanner.data

import java.time.LocalDate

/** Where the numbers come from. */
enum class WeatherSource(val label: String) {
    FORECAST("Forecast"),
    PAST("Actual weather"),
    LAST_YEAR("Same dates last year"),
}

/** Weather of one day of the trip. */
data class DayWeather(
    val date: LocalDate,
    val code: Int?,
    val tempMax: Double?,
    val tempMin: Double?,
    val rainChance: Int?,
    val rainMm: Double?,
) {
    val emoji: String get() = weatherEmoji(code)
    val description: String get() = weatherDescription(code)
}

/** Everything the weather screen shows. */
data class TripWeather(
    val place: String,
    val source: WeatherSource,
    val days: List<DayWeather>,
)

class CityNotFoundException(city: String) : Exception("City \"$city\" was not found")


fun weatherEmoji(code: Int?): String = when (code) {
    0 -> "☀️"
    1, 2 -> "🌤"
    3 -> "☁️"
    45, 48 -> "🌫"
    in 51..57 -> "🌦"
    in 61..67, in 80..82 -> "🌧"
    in 71..77, 85, 86 -> "❄️"
    in 95..99 -> "⛈"
    else -> "❔"
}

fun weatherDescription(code: Int?): String = when (code) {
    0 -> "Clear sky"
    1 -> "Mainly clear"
    2 -> "Partly cloudy"
    3 -> "Overcast"
    45, 48 -> "Fog"
    in 51..57 -> "Drizzle"
    in 61..67 -> "Rain"
    in 71..77 -> "Snow"
    in 80..82 -> "Rain showers"
    85, 86 -> "Snow showers"
    in 95..99 -> "Thunderstorm"
    else -> "No data"
}