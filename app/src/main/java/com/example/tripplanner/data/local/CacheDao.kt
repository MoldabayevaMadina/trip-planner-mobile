package com.example.tripplanner.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Reads and refreshes the cached server data. Flows update the screens after every refresh. */
@Dao
interface CacheDao {

    // ---------- countries ----------

    @Query("SELECT * FROM countries_cache ORDER BY name")
    fun observeCountries(): Flow<List<CountryCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCountries(rows: List<CountryCacheEntity>)

    @Query("DELETE FROM countries_cache")
    suspend fun clearCountries()

    /** Old rows out, fresh rows in — in one transaction, so the screen never sees an empty list. */
    @Transaction
    suspend fun replaceCountries(rows: List<CountryCacheEntity>) {
        clearCountries()
        insertCountries(rows)
    }

    // ---------- popular places ----------

    @Query("SELECT * FROM popular_places_cache ORDER BY position")
    fun observePopularPlaces(): Flow<List<PopularPlaceCacheEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPopularPlaces(rows: List<PopularPlaceCacheEntity>)

    @Query("DELETE FROM popular_places_cache")
    suspend fun clearPopularPlaces()

    @Transaction
    suspend fun replacePopularPlaces(rows: List<PopularPlaceCacheEntity>) {
        clearPopularPlaces()
        insertPopularPlaces(rows)
    }

    // ---------- profile ----------

    @Query("SELECT * FROM profile_cache LIMIT 1")
    fun observeProfile(): Flow<ProfileCacheEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(row: ProfileCacheEntity)

    @Query("DELETE FROM profile_cache")
    suspend fun clearProfile()

    @Transaction
    suspend fun replaceProfile(row: ProfileCacheEntity) {
        clearProfile()
        insertProfile(row)
    }
}