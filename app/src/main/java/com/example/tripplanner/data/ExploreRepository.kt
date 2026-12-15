package com.example.tripplanner.data

import androidx.room.withTransaction
import com.example.tripplanner.data.local.CountryCacheEntity
import com.example.tripplanner.data.local.PopularPlaceCacheEntity
import com.example.tripplanner.data.local.TripDatabase
import com.example.tripplanner.data.local.toCountry
import com.example.tripplanner.data.local.toPopularPlace
import com.example.tripplanner.data.remote.BackendApi
import com.example.tripplanner.data.remote.CountryDto
import com.example.tripplanner.data.remote.retryIO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Public catalog from our backend (works for guests too): countries with visa info and popular places.
 * The screen reads the Room cache (offline), [refresh] downloads fresh data and replaces the cache.
 */
class ExploreRepository(
    private val db: TripDatabase,
    private val api: BackendApi,
) {
    private val cache = db.cacheDao()

    fun observeCountries(): Flow<List<Country>> =
        cache.observeCountries().map { rows -> rows.map { it.toCountry() } }

    fun observePopularPlaces(): Flow<List<PopularPlace>> =
        cache.observePopularPlaces().map { rows -> rows.map { it.toPopularPlace() } }

    /** Throws IOException / HttpException; the old cache stays if the download fails. */
    suspend fun refresh() {
        val countries = retryIO { loadAllCountries() }
        val popular = retryIO { api.popularPlaces(limit = 20) }
        val now = System.currentTimeMillis()

        db.withTransaction {
            cache.replaceCountries(countries.map { dto ->
                CountryCacheEntity(
                    code = dto.code,
                    name = dto.name,
                    visaFree = dto.visaFree,
                    visaFreeDays = dto.visaFreeDays,
                    tripsCount = dto.tripsCount ?: 0,     // the server counts only the trips of the logged-in user
                    updatedAt = now,
                )
            })
            cache.replacePopularPlaces(popular.mapIndexed { index, dto ->
                PopularPlaceCacheEntity(
                    id = dto.id,
                    name = dto.name,
                    address = dto.address.orEmpty(),
                    category = dto.category ?: "other",
                    tripsCount = dto.tripsCount ?: 0,
                    position = index,                     // keep the server's order (most popular first)
                    updatedAt = now,
                )
            })
        }
    }

    /** The list is paginated on the server: read every page. */
    private suspend fun loadAllCountries(): List<CountryDto> {
        val all = mutableListOf<CountryDto>()
        var page = 1
        do {
            val result = api.countries(page = page)
            all += result.results
            page++
        } while (result.next != null)
        return all
    }
}