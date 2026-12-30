package com.cairn.meshcore.data.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.cairn.meshcore.BuildConfig
import com.cairn.meshcore.MainActivity
import com.cairn.meshcore.R
import com.cairn.meshcore.data.local.SettingsDataStore
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settings = SettingsDataStore(applicationContext)
        val prefs = settings.preferences.first()
        if (!prefs.autoUpdateEnabled) return Result.success()

        val result = GitHubUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
        settings.setLastUpdateCheckMs(System.currentTimeMillis())

        if (result is UpdateCheckResult.Available) {
            if (result.release.tagName != prefs.dismissedUpdateTag) {
                showUpdateNotification(result.release, prefs.languageTag.startsWith("pl"))
            }
        }
        return Result.success()
    }

    private fun showUpdateNotification(release: AppReleaseInfo, isPolish: Boolean) {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    if (isPolish) "Aktualizacje aplikacji" else "App updates",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_UPDATE_CHECK, true)
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(applicationContext, NOTIFICATION_ID, intent, piFlags)

        val title = if (isPolish) {
            "Dostępna aktualizacja: ${release.tagName}"
        } else {
            "Update available: ${release.tagName}"
        }
        val text = if (isPolish) {
            "Dotknij, aby pobrać i zainstalować nową wersję cairn-android."
        } else {
            "Tap to download and install the new version of cairn-android."
        }

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching { nm.notify(NOTIFICATION_ID, notification) }
    }

    companion object {
        const val WORK_NAME = "cairn_github_update_check"
        const val CHANNEL_ID = "cairn_updates"
        const val NOTIFICATION_ID = 9042
        const val EXTRA_OPEN_UPDATE_CHECK = "extra_open_update_check"

        fun schedule(context: Context, enabled: Boolean, intervalHours: Int) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val safeHours = intervalHours.coerceIn(1, 24).toLong()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(safeHours, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setInitialDelay(safeHours, TimeUnit.HOURS)
                .build()
            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
