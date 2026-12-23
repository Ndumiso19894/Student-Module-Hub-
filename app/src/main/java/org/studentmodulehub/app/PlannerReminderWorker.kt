package org.studentmodulehub.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

object PlannerReminderScheduler {
    private const val WORK_NAME = "scholentra-daily-planner-reminders"
    private const val PREFS = "scholentra_planner_notifications"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("enabled", false)

    fun enable(context: Context) {
        createChannel(context)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("enabled", true).apply()
        val manager = WorkManager.getInstance(context)
        val periodic = PeriodicWorkRequestBuilder<PlannerReminderWorker>(24, TimeUnit.HOURS).build()
        manager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, periodic)
        manager.enqueueUniqueWork(
            "$WORK_NAME-initial",
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<PlannerReminderWorker>().build()
        )
    }

    fun disable(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("enabled", false).apply()
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        WorkManager.getInstance(context).cancelUniqueWork("$WORK_NAME-initial")
    }

    internal fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(PlannerReminderWorker.CHANNEL_ID) != null) return
        val sound = Settings.System.DEFAULT_NOTIFICATION_URI
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val channel = NotificationChannel(
            PlannerReminderWorker.CHANNEL_ID,
            "Study planner reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Sound reminders for assignment deadlines, starting five days before they are due."
            setSound(sound, attributes)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }
}

class PlannerReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    companion object { const val CHANNEL_ID = "scholentra_planner_deadlines" }

    override suspend fun doWork(): Result {
        if (!PlannerReminderScheduler.isEnabled(applicationContext)) return Result.success()
        if (Build.VERSION.SDK_INT >= 33 &&
            applicationContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        return try {
            PlannerReminderScheduler.createChannel(applicationContext)
            val backend = Backend(applicationContext)
            val profile = backend.restore() ?: return Result.success()
            val today = LocalDate.now()
            val preferences = applicationContext.getSharedPreferences("scholentra_planner_notifications", Context.MODE_PRIVATE)
            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val intent = Intent(applicationContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pending = PendingIntent.getActivity(
                applicationContext, 7301, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            for (task in backend.plannerTasks(profile.id)) {
                if (task.completed || task.dueDate.isNullOrBlank()) continue
                val due = runCatching { LocalDate.parse(task.dueDate) }.getOrNull() ?: continue
                val days = ChronoUnit.DAYS.between(today, due)
                if (days > 5) continue
                val sentKey = "last_sent_${task.id}"
                if (preferences.getString(sentKey, "") == today.toString()) continue
                val timing = when {
                    days > 1 -> "Due in $days days"
                    days == 1L -> "Due tomorrow"
                    days == 0L -> "Due today"
                    else -> "Overdue by ${-days} day(s)"
                }
                val detail = listOf(task.moduleCode.takeIf { it.isNotBlank() }, task.title, timing)
                    .filterNotNull().joinToString(" · ")
                val builder = if (Build.VERSION.SDK_INT >= 26) {
                    Notification.Builder(applicationContext, CHANNEL_ID)
                } else {
                    Notification.Builder(applicationContext).setSound(Settings.System.DEFAULT_NOTIFICATION_URI)
                }
                val notification = builder
                    .setSmallIcon(R.drawable.ic_studymate)
                    .setContentTitle("Scholentra assignment reminder")
                    .setContentText(detail)
                    .setStyle(Notification.BigTextStyle().bigText(detail))
                    .setContentIntent(pending)
                    .setAutoCancel(true)
                    .build()
                manager.notify(task.id.hashCode(), notification)
                preferences.edit().putString(sentKey, today.toString()).apply()
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
