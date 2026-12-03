package com.example.midad.reminders

import android.Manifest
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.example.midad.MainActivity
import com.example.midad.R
import com.example.midad.data.SettingsStore
import java.time.Duration
import java.time.ZonedDateTime
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

class ReminderScheduler(private val context: Context) {
    fun schedule(enabled: Boolean) {
        val manager = WorkManager.getInstance(context)
        if (!enabled) { manager.cancelUniqueWork(WORK_NAME); return }
        val now = ZonedDateTime.now()
        val next = now.withHour(19).withMinute(0).withSecond(0).withNano(0).let { if (it.isAfter(now)) it else it.plusDays(1) }
        manager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<DailyReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS).build())
    }
    companion object { private const val WORK_NAME = "midad_daily_practice" }
}
class DailyReminderWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val settings = SettingsStore(applicationContext).settings.first()
        if (!settings.dailyReminder) return Result.success()
        val configuration = Configuration(applicationContext.resources.configuration).apply { setLocale(Locale.forLanguageTag(settings.language)) }
        val context = applicationContext.createConfigurationContext(configuration)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return Result.success()
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT))
        val pending = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL).setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle(context.getString(R.string.reminder_title)).setContentText(context.getString(R.string.reminder_body))
            .setContentIntent(pending).setAutoCancel(true).build()
        runCatching { manager.notify(41, notification) }
        return Result.success()
    }
    companion object { private const val CHANNEL = "daily_practice" }
}
