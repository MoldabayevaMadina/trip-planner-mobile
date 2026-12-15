package com.example.tripplanner.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.tripplanner.MainActivity
import com.example.tripplanner.R
import com.example.tripplanner.data.SyncReport
import com.example.tripplanner.data.Trip

/**
 * Two channels (the user can turn each of them off in the system settings):
 * - trip reminders: "Your trip starts tomorrow";
 * - sync: results of the background synchronization.
 */
object Notifications {

    const val CHANNEL_REMINDERS = "trip_reminders"
    const val CHANNEL_SYNC = "sync"

    private const val ID_SYNC = 1
    private const val ID_REMINDER_BASE = 1000

    /** Android 8+ needs a channel before a notification can be shown. Called in Application.onCreate. */
    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDERS, "Trip reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "A reminder the day before a trip starts"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_SYNC, "Synchronization", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Trips sent to or received from the server"
            }
        )
    }

    /** Android 13+ asks the user (POST_NOTIFICATIONS); the user can also turn notifications off. */
    fun canPost(context: Context): Boolean {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Returns true if the notification was shown. */
    fun showTripReminder(context: Context, trip: Trip): Boolean {
        val toPack = trip.packing.size - trip.packedCount
        val text = when {
            trip.packing.isEmpty() -> "Your packing list is empty — time to pack!"
            toPack > 0 -> "$toPack item${if (toPack == 1) "" else "s"} still to pack."
            else -> "Everything is packed. Have a great trip!"
        }
        return show(
            context, ID_REMINDER_BASE + (trip.id % 1000).toInt(), CHANNEL_REMINDERS,
            "✈️ ${trip.title} starts tomorrow", text,
        )
    }

    /** Only when something worth telling happened, so the user is not disturbed after every edit. */
    fun showSyncResult(context: Context, report: SyncReport, waitedOffline: Boolean) {
        val lines = buildList {
            if (report.downloaded > 0) add("${report.downloaded} new trip${s(report.downloaded)} from the website")
            if (report.removedRemotely > 0) add("${report.removedRemotely} trip${s(report.removedRemotely)} deleted on the website")
            if (waitedOffline && report.uploaded > 0) add("${report.uploaded} offline change${s(report.uploaded)} uploaded")
            if (report.failed > 0) add("Not synced: ${report.firstError}")
        }
        if (lines.isEmpty()) return
        show(
            context, ID_SYNC, CHANNEL_SYNC,
            if (report.failed > 0) "⚠ Some trips were not synced" else "☁ Trips synchronized",
            lines.joinToString("\n"),
        )
    }

    private fun s(count: Int) = if (count == 1) "" else "s"

    @SuppressLint("MissingPermission")   // checked in canPost()
    private fun show(context: Context, id: Int, channel: String, title: String, text: String): Boolean {
        if (!canPost(context)) return false
        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(id, notification)
            true
        } catch (e: SecurityException) {
            false
        }
    }
}