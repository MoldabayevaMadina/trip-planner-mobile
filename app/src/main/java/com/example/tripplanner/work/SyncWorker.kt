package com.example.tripplanner.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.tripplanner.TripPlannerApplication
import com.example.tripplanner.notifications.Notifications
import retrofit2.HttpException
import java.io.IOException

/**
 * Background sync with the server (WorkManager): runs only with internet,
 * survives app restarts, repeats with a growing pause when it fails.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as TripPlannerApplication
        if (app.sessionStore.current == null) return Result.success()      // guest: nothing to sync

        return try {
            val report = app.tripSyncer.sync()
            runCatching { app.exploreRepository.refresh() }               // keep the offline catalog fresh
            runCatching { app.authRepository.refreshProfile() }
            app.sessionStore.setLastSyncAt(System.currentTimeMillis())

            // changes that waited for the internet for more than a minute → tell the user they were sent
            val enqueuedAt = inputData.getLong(KEY_ENQUEUED_AT, 0L)
            val waitedOffline = enqueuedAt > 0 && System.currentTimeMillis() - enqueuedAt > 60_000
            Notifications.showSyncResult(applicationContext, report, waitedOffline)

            TripReminders.check(applicationContext)                       // a trip that came from the website may start tomorrow
            Result.success()
        } catch (e: IOException) {
            if (runAttemptCount < 5) Result.retry() else Result.failure()   // no connection / server down
        } catch (e: HttpException) {
            when {
                e.code() == 401 -> Result.failure()                       // logged out (refresh token expired)
                e.code() >= 500 && runAttemptCount < 5 -> Result.retry()
                else -> Result.failure()
            }
        }
    }

    companion object {
        const val KEY_ENQUEUED_AT = "enqueued_at"
    }
}