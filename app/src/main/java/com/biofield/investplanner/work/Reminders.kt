package com.biofield.investplanner.work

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
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.biofield.investplanner.MainActivity
import com.biofield.investplanner.R
import com.biofield.investplanner.data.db.ReminderDao
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.LocalDate
import java.util.concurrent.TimeUnit

object NotificationChannels {
    const val GOAL_REVIEW = "reminders_goal_review"
    const val ADMIN = "reminders_admin"
    const val SIP = "reminders_sip"

    fun ensure(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        listOf(
            NotificationChannel(GOAL_REVIEW, context.getString(R.string.channel_goal_review), NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(ADMIN, context.getString(R.string.channel_admin), NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(SIP, context.getString(R.string.channel_sip), NotificationManager.IMPORTANCE_LOW),
        ).forEach { it.setShowBadge(false); it.enableVibration(false); nm.createNotificationChannel(it) }
    }

    fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
}

object ReminderScheduler {
    private const val WORK = "reminder_daily"

    /** Daily, inexact, battery-friendly. The only background work in the app. */
    fun schedule(context: Context) {
        val req = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS, 6, TimeUnit.HOURS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun cancel(context: Context) = WorkManager.getInstance(context).cancelUniqueWork(WORK)
}

/** Reads due reminders and posts calm, price-free local notifications. */
@HiltWorker
class ReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val reminderDao: ReminderDao,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val today = LocalDate.now().toEpochDay()
        val due = reminderDao.due(today)
        if (due.isEmpty()) return Result.success()
        NotificationChannels.ensure(applicationContext)
        val canPost = NotificationChannels.canPost(applicationContext)
        for (r in due) {
            if (canPost) post(r.id.toInt(), r.type, r.title)
            // Roll forward past today so a missed window does not fire repeatedly.
            var next = r.nextFireAtEpochDay + r.intervalDays
            while (next <= today) next += r.intervalDays
            reminderDao.update(r.copy(nextFireAtEpochDay = next, lastFiredAtEpochDay = today))
        }
        return Result.success()
    }

    private fun post(id: Int, type: String, title: String) {
        val channel = when (type) {
            "GOAL_REVIEW" -> NotificationChannels.GOAL_REVIEW
            "SIP_DATE", "EMERGENCY_TOPUP" -> NotificationChannels.SIP
            else -> NotificationChannels.ADMIN
        }
        val body = when (type) {
            "GOAL_REVIEW" -> applicationContext.getString(R.string.notif_goal_review)
            "SIP_DATE" -> applicationContext.getString(R.string.notif_sip)
            "NOMINEE_KYC" -> applicationContext.getString(R.string.notif_nominee)
            "EMERGENCY_TOPUP" -> applicationContext.getString(R.string.notif_emergency)
            "UNCLAIMED" -> applicationContext.getString(R.string.notif_unclaimed)
            else -> applicationContext.getString(R.string.notif_generic)
        }
        val intent = Intent(applicationContext, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP }
        val pi = PendingIntent.getActivity(applicationContext, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(applicationContext, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        try { NotificationManagerCompat.from(applicationContext).notify(id, n) } catch (_: SecurityException) { }
    }
}
