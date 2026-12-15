package com.example.tripplanner.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        TripEntity::class, PlaceEntity::class, PackingItemEntity::class, StatusChangeEntity::class,
        CountryCacheEntity::class, PopularPlaceCacheEntity::class, ProfileCacheEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class TripDatabase : RoomDatabase() {

    abstract fun tripDao(): TripDao
    abstract fun cacheDao(): CacheDao

    companion object {
        @Volatile
        private var instance: TripDatabase? = null

        /** One database for the whole app (creating several is slow and unsafe). */
        fun getInstance(context: Context): TripDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TripDatabase::class.java,
                    "trip_planner.db",
                )
                    .addMigrations(MIGRATION_1_2)     // keeps the user's data when the schema changes
                    .build()
                    .also { instance = it }
            }
    }
}