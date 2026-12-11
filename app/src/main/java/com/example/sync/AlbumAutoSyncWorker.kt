package com.example.sync

import android.Manifest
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
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.repository.TaskRepository

class AlbumAutoSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (AlbumAutoSyncManager.currentUserId() == null) {
            return Result.success()
        }
        val repository = runCatching { TaskRepository.create(applicationContext) }.getOrNull()
            ?: return Result.retry()

        val outcome = AlbumAutoSyncManager.syncConnectedAlbums(
            context = applicationContext,
            repository = repository
        )

        if (outcome.uploadedCount > 0) {
            showSyncNotification(outcome.uploadedCount, outcome.syncedAlbumNames)
        }

        val err = outcome.errorMessage.orEmpty()
        val isQuotaError = err.contains("quota", ignoreCase = true) ||
            err.contains("resource_exhausted", ignoreCase = true)
        return if (outcome.errorMessage != null && outcome.uploadedCount == 0 && !isQuotaError) {
            Result.retry()
        } else {
            Result.success()
        }
    }

    private fun showSyncNotification(count: Int, albumNames: List<String>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Album Auto-Sync",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Notifies when new photos from connected phone albums are uploaded"
            }
            manager.createNotificationChannel(channel)
        }

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            4091,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val albumLabel = albumNames.take(2).joinToString(", ").ifBlank { "connected album" }
        val text = if (count == 1) {
            "Uploaded 1 new photo from $albumLabel"
        } else {
            "Uploaded $count new photos from $albumLabel"
        }

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("ShopKeep Album Sync")
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "shopkeep_album_auto_sync"
        private const val NOTIFICATION_ID = 4092
    }
}
