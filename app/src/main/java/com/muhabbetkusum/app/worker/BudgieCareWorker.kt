package com.muhabbetkusum.app.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.muhabbetkusum.app.MainActivity
import com.muhabbetkusum.app.R
import com.muhabbetkusum.app.data.BudgieRepository
import com.muhabbetkusum.app.engine.BudgieSleepAndCareLogic
import com.muhabbetkusum.app.widget.BudgieAppWidgetProvider
import java.util.concurrent.TimeUnit

/**
 * Periodic background worker that updates vitals, refreshes home screen widgets,
 * and respects user screen-off notification rules (e.g. never when screen is off, or only when hungry).
 */
class BudgieCareWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = BudgieRepository.getInstance(applicationContext)
        val state = repo.refreshVitals()

        BudgieAppWidgetProvider.updateAllWidgets(applicationContext)

        val powerManager = applicationContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        val isScreenOn = powerManager.isInteractive

        if (BudgieSleepAndCareLogic.shouldSendCareNotification(state, isScreenOn)) {
            val notifyThirsty = isScreenOn && state.isThirsty
            sendGentleReminder(state.displayNames(), state.isHungry, notifyThirsty)
        }
        return Result.success()
    }

    private fun sendGentleReminder(birdName: String, hungry: Boolean, thirsty: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(applicationContext)

        val text = when {
            hungry && thirsty -> "$birdName biraz acıktı ve susadı. Yem ve taze su ister misin?"
            hungry -> "$birdName acıktı, biraz darı yemi verebilirsin."
            else -> "$birdName biraz susadı, taze su zamanı!"
        }

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            1001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("$birdName seni bekliyor")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        NotificationManagerCompat.from(applicationContext).notify(NOTIF_ID, notification)
    }

    companion object {
        const val CHANNEL_ID = "budgie_care_reminders"
        private const val NOTIF_ID = 4401
        private const val WORK_NAME = "budgie_periodic_care"

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Yem ve Su Hatırlatmaları",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Muhabbet kuşunuz acıktığında veya susadığında nazik bildirimler."
                }
                nm.createNotificationChannel(ch)
            }
        }

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<BudgieCareWorker>(1, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}
