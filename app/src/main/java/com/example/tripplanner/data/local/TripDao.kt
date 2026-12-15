package com.example.tripplanner.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.tripplanner.data.SyncState
import com.example.tripplanner.data.TripStatus
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface TripDao {

    // A trip deleted on the phone keeps its row (syncState = 'DELETE') until the server confirms the delete,
    // so every query for the screens hides those rows.

    @Transaction
    @Query("SELECT * FROM trips WHERE syncState != 'DELETE' ORDER BY startDate, id")
    fun observeTrips(): Flow<List<TripWithDetails>>

    @Transaction
    @Query("SELECT * FROM trips WHERE id = :id AND syncState != 'DELETE'")
    fun observeTrip(id: Long): Flow<TripWithDetails?>

    @Transaction
    @Query("SELECT * FROM trips WHERE id = :id AND syncState != 'DELETE'")
    suspend fun getTrip(id: Long): TripWithDetails?

    @Query("SELECT * FROM trips WHERE id = :id")
    suspend fun getTripEntity(id: Long): TripEntity?

    // ---------- trips ----------

    @Insert
    suspend fun insertTrip(trip: TripEntity): Long

    @Update
    suspend fun updateTrip(trip: TripEntity)

    @Query("UPDATE trips SET status = :status WHERE id = :tripId")
    suspend fun updateStatus(tripId: Long, status: TripStatus)

    @Query("DELETE FROM trips WHERE id = :id")
    suspend fun deleteTrip(id: Long)

    /** Logout: the trips of this account must not stay on the phone. */
    @Query("DELETE FROM trips")
    suspend fun deleteAllTrips()

    // ---------- sync with the server ----------

    @Query("SELECT * FROM trips WHERE syncState != 'SYNCED' ORDER BY id")
    suspend fun getPendingTrips(): List<TripEntity>

    @Query("SELECT COUNT(*) FROM trips WHERE syncState != 'SYNCED'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM trips WHERE serverId = :serverId")
    suspend fun getByServerId(serverId: Long): TripEntity?

    @Query("SELECT * FROM trips WHERE syncState = 'SYNCED' AND serverId IS NOT NULL")
    suspend fun getSyncedTrips(): List<TripEntity>

    @Query("UPDATE trips SET syncState = :state, syncError = NULL WHERE id = :id")
    suspend fun setSyncState(id: Long, state: SyncState)

    @Query("UPDATE trips SET serverId = :serverId, country = :country, syncState = 'SYNCED', syncError = NULL WHERE id = :id")
    suspend fun markSynced(id: Long, serverId: Long, country: String)

    @Query("UPDATE trips SET syncError = :error WHERE id = :id")
    suspend fun setSyncError(id: Long, error: String)

    /** A change made on the website: only the fields the server knows; status, places and packing stay. */
    @Query(
        "UPDATE trips SET title = :title, city = :city, country = :country, startDate = :startDate, " +
                "endDate = :endDate, notes = :notes WHERE id = :id"
    )
    suspend fun updateFromServer(
        id: Long, title: String, city: String, country: String,
        startDate: LocalDate, endDate: LocalDate, notes: String,
    )

    /** Trips that start on [date] and are still going to happen (for the reminder notification). */
    @Transaction
    @Query(
        "SELECT * FROM trips WHERE startDate = :date AND syncState != 'DELETE' " +
                "AND status NOT IN ('COMPLETED', 'CANCELLED')"
    )
    suspend fun getTripsStartingOn(date: LocalDate): List<TripWithDetails>

    // ---------- places ----------

    @Insert
    suspend fun insertPlace(place: PlaceEntity): Long

    @Query("UPDATE places SET visited = NOT visited WHERE id = :id")
    suspend fun togglePlaceVisited(id: Long)

    @Query("DELETE FROM places WHERE id = :id")
    suspend fun deletePlace(id: Long)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM places WHERE tripId = :tripId")
    suspend fun nextPlacePosition(tripId: Long): Int

    // ---------- packing list ----------

    @Insert
    suspend fun insertPackingItem(item: PackingItemEntity): Long

    @Insert
    suspend fun insertPackingItems(items: List<PackingItemEntity>)

    @Query("UPDATE packing_items SET packed = NOT packed WHERE id = :id")
    suspend fun togglePacked(id: Long)

    @Query("DELETE FROM packing_items WHERE id = :id")
    suspend fun deletePackingItem(id: Long)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM packing_items WHERE tripId = :tripId")
    suspend fun nextPackingPosition(tripId: Long): Int

    // ---------- status history ----------

    @Insert
    suspend fun insertStatusChange(change: StatusChangeEntity)
}