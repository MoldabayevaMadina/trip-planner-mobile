package com.example.tripplanner.data

import kotlinx.coroutines.flow.Flow

/**
 * Single source of truth for trips. Only ViewModels use it, screens never touch it.
 * The screens always read Room (works offline); changes of the trip itself
 * (title, city, dates, notes, delete) are marked for sync and sent to the server by SyncWorker.
 */
interface TripRepository {

    // ---------- read ----------
    fun observeTrips(): Flow<List<Trip>>
    fun observeTrip(id: Long): Flow<Trip?>
    suspend fun getTrip(id: Long): Trip?

    /** How many trips still have changes that are not on the server yet. */
    fun observePendingCount(): Flow<Int>

    // ---------- trips (synced with the server) ----------
    /** Insert a new trip (id == 0) or update title, city, dates and notes of an existing one. Returns the id. */
    suspend fun saveTrip(trip: Trip): Long
    suspend fun deleteTrip(id: Long)

    // ---------- places (kept on the phone) ----------
    suspend fun addPlace(tripId: Long, name: String, category: PlaceCategory)
    suspend fun togglePlaceVisited(placeId: Long)
    suspend fun deletePlace(placeId: Long)
    /** Undo: put a deleted place back with its old id and position. */
    suspend fun restorePlace(tripId: Long, place: Place)

    // ---------- packing list (kept on the phone) ----------
    suspend fun addPackingItems(tripId: Long, names: List<String>)
    suspend fun togglePacked(itemId: Long)
    suspend fun deletePackingItem(itemId: Long)
    suspend fun restorePackingItem(tripId: Long, item: PackingItem)

    // ---------- status workflow (kept on the phone) ----------
    /** Moves the trip to [target] if TripWorkflow allows it and records the change. Returns false if not allowed. */
    suspend fun changeStatus(tripId: Long, target: TripStatus): Boolean
}