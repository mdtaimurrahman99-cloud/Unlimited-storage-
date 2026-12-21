package com.example.data.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.local.TelefyDatabase
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.UserSettings
import com.example.data.repository.TelefyRepository
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

object TelefyNotificationHelper {
    const val CHANNEL_SYNC_ID = "telefy_sync_channel"
    const val NOTIF_UPLOAD_ID = 4101
    const val NOTIF_INDEX_ID = 4102

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_SYNC_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_SYNC_ID,
                    "Telefy Backup & Sync",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Shows progress for background Telegram uploads and folder sync"
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun buildForegroundInfo(
        context: Context,
        notificationId: Int,
        title: String,
        content: String,
        progress: Int,
        max: Int,
        indeterminate: Boolean = false
    ): ForegroundInfo {
        ensureChannel(context)
        val cancelIntent = Intent(context, UploadActionReceiver::class.java).apply {
            action = UploadActionReceiver.ACTION_CANCEL_UPLOAD
        }
        val cancelPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_SYNC_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(max, progress, indeterminate)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Cancel",
                cancelPendingIntent
            )
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }
}

class UploadActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == ACTION_CANCEL_UPLOAD) {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.cancelUniqueWork(TelefyWorkScheduler.WORK_UPLOAD_SYNC_NOW)
            wm.cancelUniqueWork(TelefyWorkScheduler.WORK_UPLOAD_SYNC_PERIODIC)
            wm.cancelUniqueWork(TelefyWorkScheduler.WORK_DAILY_INDEX_BACKUP)
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.cancel(TelefyNotificationHelper.NOTIF_UPLOAD_ID)
            manager?.cancel(TelefyNotificationHelper.NOTIF_INDEX_ID)
        }
    }

    companion object {
        const val ACTION_CANCEL_UPLOAD = "com.example.ACTION_CANCEL_UPLOAD"
    }
}

class UploadSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = AppPreferences(applicationContext)
        prefs.migrateLegacyPlaintextSecrets()
        val settings = prefs.settingsFlow.first()
        if (!settings.isTelegramConfigured && settings.watchedFolderUris.isEmpty()) {
            return Result.success()
        }

        val db = TelefyDatabase.getInstance(applicationContext)
        val repository = TelefyRepository(applicationContext, db.telefyDao(), prefs)

        runCatching {
            setForeground(
                TelefyNotificationHelper.buildForegroundInfo(
                    context = applicationContext,
                    notificationId = TelefyNotificationHelper.NOTIF_UPLOAD_ID,
                    title = "Telefy Backup & Sync",
                    content = "Checking watched folders and pending uploads...",
                    progress = 0,
                    max = 100,
                    indeterminate = true
                )
            )
        }

        return try {
            if (settings.watchedFolderUris.isNotEmpty() && settings.autoUploadWatchedFolders) {
                repository.scanAndAutoUploadWatchedFolders { done, total, name ->
                    val pct = if (total > 0) (done * 100 / total).coerceIn(0, 100) else 0
                    runCatching {
                        setForegroundAsync(
                            TelefyNotificationHelper.buildForegroundInfo(
                                context = applicationContext,
                                notificationId = TelefyNotificationHelper.NOTIF_UPLOAD_ID,
                                title = "Syncing watched folders",
                                content = name.ifBlank { "Scanning device media..." },
                                progress = pct,
                                max = 100,
                                indeterminate = total <= 0
                            )
                        )
                    }
                }
            }

            if (settings.isTelegramConfigured) {
                repository.backupAllPendingPhotos { done, total, name ->
                    val pct = if (total > 0) (done * 100 / total).coerceIn(0, 100) else 0
                    runCatching {
                        setForegroundAsync(
                            TelefyNotificationHelper.buildForegroundInfo(
                                context = applicationContext,
                                notificationId = TelefyNotificationHelper.NOTIF_UPLOAD_ID,
                                title = "Backing up to Telegram",
                                content = name.ifBlank { "Finishing upload..." },
                                progress = pct,
                                max = 100,
                                indeterminate = total <= 0
                            )
                        )
                    }
                }
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

class DailyIndexBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = AppPreferences(applicationContext)
        prefs.migrateLegacyPlaintextSecrets()
        val settings = prefs.settingsFlow.first()
        if (!settings.isTelegramConfigured) {
            return Result.success()
        }

        val db = TelefyDatabase.getInstance(applicationContext)
        val repository = TelefyRepository(applicationContext, db.telefyDao(), prefs)

        runCatching {
            setForeground(
                TelefyNotificationHelper.buildForegroundInfo(
                    context = applicationContext,
                    notificationId = TelefyNotificationHelper.NOTIF_INDEX_ID,
                    title = "Daily Index Backup",
                    content = "Encrypting and pinning Room index to Telegram...",
                    progress = 0,
                    max = 100,
                    indeterminate = true
                )
            )
        }

        val res = repository.sendEncryptedIndexBackupAndPin()
        return if (res.isSuccess) Result.success() else Result.retry()
    }
}

object TelefyWorkScheduler {
    internal const val WORK_UPLOAD_SYNC_NOW = "telefy_upload_sync_now"
    internal const val WORK_UPLOAD_SYNC_PERIODIC = "telefy_upload_sync_periodic"
    internal const val WORK_DAILY_INDEX_BACKUP = "telefy_daily_index_backup"

    fun buildConstraints(settings: UserSettings): Constraints {
        return Constraints.Builder()
            .setRequiredNetworkType(
                if (settings.wifiOnlyUpload) NetworkType.UNMETERED else NetworkType.CONNECTED
            )
            .setRequiresCharging(settings.chargingOnlyUpload)
            .build()
    }

    fun enqueueImmediateSync(context: Context, settings: UserSettings) {
        val request = OneTimeWorkRequestBuilder<UploadSyncWorker>()
            .setConstraints(buildConstraints(settings))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_UPLOAD_SYNC_NOW,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun schedulePeriodicJobs(context: Context, settings: UserSettings) {
        val wm = WorkManager.getInstance(context)
        val constraints = buildConstraints(settings)

        if (settings.autoBackupEnabled || settings.autoUploadWatchedFolders) {
            val syncPeriodic = PeriodicWorkRequestBuilder<UploadSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(
                WORK_UPLOAD_SYNC_PERIODIC,
                ExistingPeriodicWorkPolicy.UPDATE,
                syncPeriodic
            )
        } else {
            wm.cancelUniqueWork(WORK_UPLOAD_SYNC_PERIODIC)
        }

        if (settings.isTelegramConfigured) {
            val indexPeriodic = PeriodicWorkRequestBuilder<DailyIndexBackupWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(
                WORK_DAILY_INDEX_BACKUP,
                ExistingPeriodicWorkPolicy.UPDATE,
                indexPeriodic
            )
        } else {
            wm.cancelUniqueWork(WORK_DAILY_INDEX_BACKUP)
        }
    }
}
