package com.example.domain.scheduler

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.R
import com.example.SnapwispApp
import com.example.data.local.ScreenshotDao
import com.example.data.local.ScreenshotEntity
import com.example.data.local.ScreenshotStatus
import com.example.data.media.DeletionResult
import com.example.data.media.MediaStoreScreenshotScanner
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@HiltWorker
class DeleteScreenshotWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val screenshotDao: ScreenshotDao,
    private val mediaStoreScanner: MediaStoreScreenshotScanner
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = workerMutex.withLock {
        val triggeredId = inputData.getLong(DeletionScheduler.EXTRA_MEDIA_STORE_ID, -1L)
        val nowMs = System.currentTimeMillis()

        val dueMap = LinkedHashMap<Long, ScreenshotEntity>()
        screenshotDao.getDueForDeletionSync(nowMs).forEach { entity ->
            dueMap[entity.mediaStoreId] = entity
        }
        if (triggeredId > 0L && !dueMap.containsKey(triggeredId)) {
            screenshotDao.getByMediaStoreId(triggeredId)?.let { entity ->
                if (entity.status == ScreenshotStatus.SCHEDULED ||
                    entity.status == ScreenshotStatus.PENDING_SYSTEM_DELETE
                ) {
                    dueMap[entity.mediaStoreId] = entity
                }
            }
        }

        val dueItems = dueMap.values.toList()
        if (dueItems.isEmpty()) {
            return@withLock Result.success()
        }

        val notificationManager = appContext.getSystemService(NotificationManager::class.java)

        // When canManageMedia (Android 12+) or legacy write permission (< Q) is granted,
        // delete directly with ContentResolver.delete and NEVER show a confirmation notification.
        if (mediaStoreScanner.canDeleteSilently()) {
            notificationManager?.cancel(CLEANUP_NOTIFICATION_ID)

            var deletedCount = 0
            var freedBytes = 0L
            var hasTransientFailure = false

            dueItems.forEach { entity ->
                when (val outcome = mediaStoreScanner.deleteSilentlyWithContentResolver(entity.uri, entity.sizeBytes)) {
                    is DeletionResult.Deleted -> {
                        screenshotDao.markDeleted(entity.mediaStoreId)
                        deletedCount++
                        freedBytes += outcome.freedBytes
                    }
                    is DeletionResult.AlreadyGone -> {
                        screenshotDao.markDeleted(entity.mediaStoreId)
                    }
                    is DeletionResult.Failed -> {
                        hasTransientFailure = true
                    }
                    is DeletionResult.RequiresConfirmation -> Unit
                }
            }

            if (deletedCount > 0) {
                screenshotDao.recordDeletionStats(deletedCount = deletedCount, freedBytes = freedBytes)
            }

            return@withLock if (hasTransientFailure && runAttemptCount < 2) {
                Result.retry()
            } else {
                Result.success()
            }
        }

        // Permission missing (Android 10-11, or user declined MANAGE_MEDIA on Android 12+):
        // Filter out already-deleted entries, batch ALL remaining expired screenshots together,
        // and show ONE single notification (never one per screenshot).
        val existingPending = mutableListOf<ScreenshotEntity>()
        var hasNewlyExpired = false

        for (entity in dueItems) {
            val uri = runCatching { Uri.parse(entity.uri) }.getOrNull()
            val scanned = if (uri != null) mediaStoreScanner.queryScreenshotByUri(uri) else null
            if (scanned == null) {
                screenshotDao.markDeleted(entity.mediaStoreId)
            } else {
                if (entity.status == ScreenshotStatus.SCHEDULED) {
                    hasNewlyExpired = true
                    screenshotDao.updateSchedule(
                        mediaStoreId = entity.mediaStoreId,
                        status = ScreenshotStatus.PENDING_SYSTEM_DELETE,
                        deleteAt = entity.deleteAt
                    )
                }
                existingPending.add(entity)
            }
        }

        if (existingPending.isEmpty()) {
            notificationManager?.cancel(CLEANUP_NOTIFICATION_ID)
            return@withLock Result.success()
        }

        val notificationAlreadyVisible = notificationManager?.activeNotifications
            ?.any { it.id == CLEANUP_NOTIFICATION_ID } == true

        if (hasNewlyExpired || !notificationAlreadyVisible) {
            postSingleBatchConfirmationNotification(existingPending.size)
        }

        Result.success()
    }

    private fun postSingleBatchConfirmationNotification(count: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent = Intent(appContext, DeleteConfirmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            CLEANUP_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = appContext.resources.getQuantityString(
            R.plurals.notif_confirm_delete_batch,
            count,
            count
        )

        val notification = NotificationCompat.Builder(appContext, SnapwispApp.CHANNEL_CLEANUP)
            .setSmallIcon(R.drawable.ic_notif_snapwisp)
            .setContentTitle(appContext.getString(R.string.notif_confirm_delete_title))
            .setContentText(bodyText)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        val manager = appContext.getSystemService(NotificationManager::class.java)
        manager?.notify(CLEANUP_NOTIFICATION_ID, notification)
    }

    companion object {
        const val CLEANUP_NOTIFICATION_ID = 7002
        private val workerMutex = Mutex()
    }
}
