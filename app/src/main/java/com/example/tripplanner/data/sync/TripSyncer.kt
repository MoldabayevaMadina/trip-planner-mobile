package com.example.tripplanner.data.sync

import androidx.room.withTransaction
import com.example.tripplanner.data.SyncReport
import com.example.tripplanner.data.SyncState
import com.example.tripplanner.data.TripStatus
import com.example.tripplanner.data.local.StatusChangeEntity
import com.example.tripplanner.data.local.TripDatabase
import com.example.tripplanner.data.local.TripEntity
import com.example.tripplanner.data.remote.BackendApi
import com.example.tripplanner.data.remote.TripDto
import com.example.tripplanner.data.remote.TripRequest
import com.example.tripplanner.data.remote.retryIO
import com.example.tripplanner.data.remote.toUserMessage
import retrofit2.HttpException
import java.time.LocalDate

/**
 * Two-way synchronization of trips between Room and the server.
 *
 * 1. PUSH — changes made on the phone (also offline) go to the server:
 *    CREATE → POST, UPDATE → PATCH, DELETE → DELETE.
 * 2. PULL — the server's list comes back: trips created or changed on the website appear on the phone,
 *    trips deleted on the website disappear.
 *
 * Only the trip itself is synced (title, city, dates, notes). Places, packing list and status
 * are phone features and stay in Room. Conflicts: a trip with unsent local changes is not
 * overwritten by the server (the phone's change wins and is sent next time).
 *
 * Throws IOException when there is no connection → SyncWorker repeats later.
 */
class TripSyncer(
    private val db: TripDatabase,
    private val api: BackendApi,
) {
    private val dao = db.tripDao()

    suspend fun sync(): SyncReport {
        val pushed = push()
        val pulled = pull()
        return pushed.copy(downloaded = pulled.downloaded, removedRemotely = pulled.removedRemotely)
    }

    // ---------- 1. phone → server ----------

    private suspend fun push(): SyncReport {
        var uploaded = 0
        var failed = 0
        var firstError: String? = null

        for (trip in dao.getPendingTrips()) {
            val serverId = trip.serverId
            try {
                when {
                    trip.syncState == SyncState.DELETE -> {
                        serverId?.let { id ->
                            val response = api.deleteTrip(id)
                            // 404: already deleted on the website — that's fine
                            if (!response.isSuccessful && response.code() != 404) throw HttpException(response)
                        }
                        dao.deleteTrip(trip.id)
                    }
                    serverId == null -> {                           // CREATE
                        val created = api.createTrip(trip.toRequest())
                        dao.markSynced(trip.id, created.id, created.country?.name.orEmpty())
                    }
                    else -> {                                       // UPDATE
                        val updated = try {
                            api.updateTrip(serverId, trip.toRequest())
                        } catch (e: HttpException) {
                            // deleted on the website while it was changed on the phone → create it again
                            if (e.code() == 404) api.createTrip(trip.toRequest()) else throw e
                        }
                        dao.markSynced(trip.id, updated.id, updated.country?.name.orEmpty())
                    }
                }
                uploaded++
            } catch (e: HttpException) {
                if (e.code() == 401 || e.code() >= 500) throw e     // not this trip's fault: stop and retry later
                // 400: the server rejected the data (e.g. city not found) → show it on the trip card
                val message = e.toUserMessage()
                dao.setSyncError(trip.id, message)
                failed++
                if (firstError == null) firstError = "${trip.title}: $message"
            }
        }
        return SyncReport(uploaded = uploaded, failed = failed, firstError = firstError)
    }

    // ---------- 2. server → phone ----------

    private suspend fun pull(): SyncReport {
        val serverTrips = retryIO { loadAllServerTrips() }
        var downloaded = 0
        var removed = 0

        db.withTransaction {
            for (dto in serverTrips) {
                val local = dao.getByServerId(dto.id)
                when {
                    local == null -> {                              // new on the server (e.g. made on the website)
                        val id = dao.insertTrip(dto.toNewEntity())
                        dao.insertStatusChange(
                            StatusChangeEntity(
                                tripId = id, fromStatus = null, toStatus = TripStatus.PLANNING,
                                changedAt = System.currentTimeMillis(),
                            )
                        )
                        downloaded++
                    }
                    local.syncState == SyncState.SYNCED ->          // no local changes → take the server's version
                        dao.updateFromServer(
                            id = local.id, title = dto.title, city = dto.city,
                            country = dto.country?.name.orEmpty(),
                            startDate = LocalDate.parse(dto.startDate), endDate = LocalDate.parse(dto.endDate),
                            notes = dto.notes.orEmpty(),
                        )
                    else -> Unit                                    // local change not sent yet: the phone wins
                }
            }
            // synced before, but gone from the server → deleted on the website
            val serverIds = serverTrips.map { it.id }.toSet()
            for (local in dao.getSyncedTrips()) {
                if (local.serverId !in serverIds) {
                    dao.deleteTrip(local.id)
                    removed++
                }
            }
        }
        return SyncReport(downloaded = downloaded, removedRemotely = removed)
    }

    private suspend fun loadAllServerTrips(): List<TripDto> {
        val all = mutableListOf<TripDto>()
        var page = 1
        do {
            val result = api.trips(page = page)
            all += result.results
            page++
        } while (result.next != null)
        return all
    }

    private fun TripEntity.toRequest() = TripRequest(
        title = title,
        city = city,
        startDate = startDate.toString(),
        endDate = endDate.toString(),
        notes = notes,
    )

    private fun TripDto.toNewEntity() = TripEntity(
        title = title,
        city = city,
        country = country?.name.orEmpty(),
        startDate = LocalDate.parse(startDate),
        endDate = LocalDate.parse(endDate),
        notes = notes.orEmpty(),
        status = TripStatus.PLANNING,
        serverId = id,
        syncState = SyncState.SYNCED,
    )
}