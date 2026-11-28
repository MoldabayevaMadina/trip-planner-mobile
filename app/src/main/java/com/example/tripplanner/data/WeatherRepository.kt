package com.example.tripplanner.data

import com.example.tripplanner.data.remote.DailyDto
import com.example.tripplanner.data.remote.WeatherApi
import java.time.LocalDate

interface WeatherRepository {
    suspend fun getTripWeather(trip: Trip): TripWeather
}

class NetworkWeatherRepository(
    private val api: WeatherApi,
) : WeatherRepository {

    override suspend fun getTripWeather(trip: Trip): TripWeather {
        // 1st request: city name -> coordinates
        val found = api.searchCity(trip.city, count = 5).results.orEmpty()
        val city = found.firstOrNull { it.country.equals(trip.country, ignoreCase = true) }
            ?: found.firstOrNull()
            ?: throw CityNotFoundException(trip.city)

        // Choose the data source by the trip dates
        val today = LocalDate.now()
        val source = when {
            trip.endDate.isAfter(today.plusDays(15)) -> WeatherSource.LAST_YEAR   // too far for a forecast
            trip.startDate.isBefore(today.minusDays(60)) -> WeatherSource.PAST    // an old trip
            else -> WeatherSource.FORECAST
        }

        // 2nd request: weather by day (waits for the 1st one - coroutines keep this simple)
        val days = when (source) {
            WeatherSource.FORECAST ->
                api.forecast(city.latitude, city.longitude, trip.startDate.toString(), trip.endDate.toString())
                    .daily.toDays()

            WeatherSource.PAST ->
                api.archive(city.latitude, city.longitude, trip.startDate.toString(), trip.endDate.toString())
                    .daily.toDays()

            WeatherSource.LAST_YEAR ->
                api.archive(
                    city.latitude, city.longitude,
                    trip.startDate.minusYears(1).toString(), trip.endDate.minusYears(1).toString(),
                ).daily.toDays().map { it.copy(date = it.date.plusYears(1)) }   // show on the trip dates
        }

        val place = listOfNotNull(city.name, city.country).joinToString(", ")
        return TripWeather(place = place, source = source, days = days)
    }
}

/** Open-Meteo sends parallel arrays; turn them into one object per day. */
private fun DailyDto?.toDays(): List<DayWeather> {
    if (this == null) return emptyList()
    return time.mapIndexed { i, date ->
        DayWeather(
            date = LocalDate.parse(date),
            code = weatherCode?.getOrNull(i),
            tempMax = tempMax?.getOrNull(i),
            tempMin = tempMin?.getOrNull(i),
            rainChance = rainChance?.getOrNull(i),
            rainMm = rainMm?.getOrNull(i),
        )
    }
}