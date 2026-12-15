package com.example.tripplanner.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

/** All background work of the app is started here. */
class WorkScheduler(context: Context) {

    private val workManager = WorkManager.getInstance(context.applicationContext)

    /** Run only when there is internet: offline changes wait in the queue and are sent automatically later. */
    private val needsNetwork = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** Sync as soon as possible (after a change, a login or the "Sync now" button). */
    fun syncNow() {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(needsNetwork)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)   // failed → 30 s, 1 min, 2 min…
            .setInputData(workDataOf(SyncWorker.KEY_ENQUEUED_AT to System.currentTimeMillis()))
            .build()
        // a sync that is running finishes first, then the new one runs (no change is lost)
        workManager.enqueueUniqueWork(SYNC_NOW, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    /** Called once at app start: regular sync + the daily check for trip reminders. */
    fun schedulePeriodicWork() {
        val periodicSync = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(needsNetwork)
            .build()
        workManager.enqueueUniquePeriodicWork(SYNC_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, periodicSync)

        val reminders = PeriodicWorkRequestBuilder<ReminderWorker>(12, TimeUnit.HOURS).build()   // no network needed
        workManager.enqueueUniquePeriodicWork(REMINDERS, ExistingPeriodicWorkPolicy.KEEP, reminders)
    }

    fun cancelSync() {
        workManager.cancelUniqueWork(SYNC_NOW)
    }

    /** True while a sync is running — for the progress indicator on the screens. */
    fun observeSyncing(): Flow<Boolean> =
        workManager.getWorkInfosForUniqueWorkFlow(SYNC_NOW)
            .map { infos -> infos.any { it.state == WorkInfo.State.RUNNING } }

    private companion object {
        const val SYNC_NOW = "sync_now"
        const val SYNC_PERIODIC = "sync_periodic"
        const val REMINDERS = "trip_reminders"
    }
}