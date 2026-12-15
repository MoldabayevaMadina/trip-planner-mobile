package com.example.tripplanner.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 1 → 2 (End-term): sync with the server + cache of server data.
 * Existing trips are kept: they get syncState = 'CREATE', so after the first login
 * they are uploaded to the user's account instead of being lost.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // trips: link to the server copy + what still has to be synced
        db.execSQL("ALTER TABLE `trips` ADD COLUMN `serverId` INTEGER")
        db.execSQL("ALTER TABLE `trips` ADD COLUMN `syncState` TEXT NOT NULL DEFAULT 'CREATE'")
        db.execSQL("ALTER TABLE `trips` ADD COLUMN `syncError` TEXT")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_trips_serverId` ON `trips` (`serverId`)")

        // new tables: cached server data
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `countries_cache` (" +
                    "`code` TEXT NOT NULL, `name` TEXT NOT NULL, `visaFree` INTEGER NOT NULL, " +
                    "`visaFreeDays` INTEGER, `tripsCount` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`code`))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `popular_places_cache` (" +
                    "`id` INTEGER NOT NULL, `name` TEXT NOT NULL, `address` TEXT NOT NULL, " +
                    "`category` TEXT NOT NULL, `tripsCount` INTEGER NOT NULL, `position` INTEGER NOT NULL, " +
                    "`updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `profile_cache` (" +
                    "`id` INTEGER NOT NULL, `username` TEXT NOT NULL, `email` TEXT NOT NULL, " +
                    "`homeCity` TEXT NOT NULL, `bio` TEXT NOT NULL, `dateJoined` TEXT NOT NULL, " +
                    "`tripsCount` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
    }
}