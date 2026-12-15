package com.example.tripplanner.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.tripplanner.TripPlannerApplication
import com.example.tripplanner.data.local.toTrip
import com.example.tripplanner.notifications.Notifications
import java.time.LocalDate

/** Twice a day (WorkManager): is there a trip that starts tomorrow? Works offline. */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        TripReminders.check(applicationContext)
        return Result.success()
    }
}

object TripReminders {

    private const val PREFS = "trip_reminders"
    private const val KEY_SENT = "sent"

    /** One notification per trip and start date, even if the check runs many times. */
    suspend fun check(context: Context) {
        val app = context.applicationContext as TripPlannerApplication
        if (app.sessionStore.current == null) return

        val tomorrow = LocalDate.now().plusDays(1)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val sent = prefs.getStringSet(KEY_SENT, emptySet()).orEmpty()

        val trips = app.database.tripDao().getTripsStartingOn(tomorrow).map { it.toTrip() }
        val newlySent = mutableSetOf<String>()
        for (trip in trips) {
            val key = "${trip.id}:${trip.startDate}"
            if (key in sent) continue
            if (Notifications.showTripReminder(context, trip)) newlySent += key
        }
        if (newlySent.isNotEmpty()) prefs.edit().putStringSet(KEY_SENT, sent + newlySent).apply()
    }
}