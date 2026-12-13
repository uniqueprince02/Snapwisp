package com.example.domain.scheduler

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.R
import com.example.SnapwispApp
import com.example.data.local.ScreenshotDao
import com.example.data.local.ScreenshotStatus
import com.example.data.media.DeletionResult
import com.example.data.media.MediaStoreScreenshotScanner
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class DeleteScreenshotWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val screenshotDao: ScreenshotDao,
    private val mediaStoreScanner: MediaStoreScreenshotScanner
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val mediaStoreId = inputData.getLong(DeletionScheduler.EXTRA_MEDIA_STORE_ID, -1L)
        if (mediaStoreId <= 0L) return Result.failure()

        val entity = screenshotDao.getByMediaStoreId(mediaStoreId) ?: return Result.success()
        if (entity.status != ScreenshotStatus.SCHEDULED &&
            entity.status != ScreenshotStatus.PENDING_SYSTEM_DELETE
        ) {
            return Result.success()
        }

        return when (val outcome = mediaStoreScanner.deleteScreenshot(entity.uri, entity.sizeBytes)) {
            is DeletionResult.Deleted -> {
                screenshotDao.markDeleted(mediaStoreId)
                screenshotDao.recordDeletionStats(outcome.freedBytes)
                Result.success()
            }
            is DeletionResult.AlreadyGone -> {
                screenshotDao.markDeleted(mediaStoreId)
                Result.success()
            }
            is DeletionResult.RequiresConfirmation -> {
                screenshotDao.updateSchedule(
                    mediaStoreId = mediaStoreId,
                    status = ScreenshotStatus.PENDING_SYSTEM_DELETE,
                    deleteAt = entity.deleteAt
                )
                postConfirmationNotification(mediaStoreId, entity.uri, entity.displayName, entity.sizeBytes)
                Result.success()
            }
            is DeletionResult.Failed -> {
                if (runAttemptCount < 2) Result.retry() else Result.failure()
            }
        }
    }

    private fun postConfirmationNotification(
        mediaStoreId: Long,
        uriString: String,
        displayName: String,
        sizeBytes: Long
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent = Intent(appContext, DeleteConfirmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(DeleteConfirmActivity.EXTRA_MEDIA_STORE_ID, mediaStoreId)
            putExtra(DeleteConfirmActivity.EXTRA_URI, uriString)
            putExtra(DeleteConfirmActivity.EXTRA_SIZE_BYTES, sizeBytes)
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            mediaStoreId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, SnapwispApp.CHANNEL_CLEANUP)
            .setSmallIcon(R.drawable.ic_notif_snapwisp)
            .setContentTitle(appContext.getString(R.string.notif_confirm_delete_title))
            .setContentText(appContext.getString(R.string.notif_confirm_delete_text, displayName))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = appContext.getSystemService(NotificationManager::class.java)
        manager?.notify(mediaStoreId.hashCode(), notification)
    }
}
