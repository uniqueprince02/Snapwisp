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
import com.example.R
import com.example.SnapwispApp
import com.example.data.local.ScreenshotDao
import com.example.data.local.ScreenshotEntity
import com.example.data.local.ScreenshotStatus
import com.example.data.media.DeletionResult
import com.example.data.media.MediaStoreScreenshotScanner
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

data class ProcessDueOutcome(
    val deletedCount: Int = 0,
    val freedBytes: Long = 0L,
    val pendingConfirmationItems: List<ScreenshotEntity> = emptyList(),
    val needsRetry: Boolean = false
)

@Singleton
class DueDeletionProcessor @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val screenshotDao: ScreenshotDao,
    private val mediaStoreScanner: MediaStoreScreenshotScanner
) {
    private val processMutex = Mutex()

    suspend fun processDueDeletions(
        triggeredId: Long = -1L,
        postNotificationIfNeeded: Boolean = true
    ): ProcessDueOutcome = processMutex.withLock {
        val nowMs = System.currentTimeMillis()
        val dueMap = LinkedHashMap<Long, ScreenshotEntity>()
        screenshotDao.getDueForDeletionSync(nowMs).forEach { entity ->
            dueMap[entity.mediaStoreId] = entity
        }

        if (triggeredId > 0L && !dueMap.containsKey(triggeredId)) {
            screenshotDao.getByMediaStoreId(triggeredId)?.let { entity ->
                val isDueScheduled = entity.status == ScreenshotStatus.SCHEDULED &&
                    (entity.deleteAt == null || entity.deleteAt <= nowMs + ALARM_JITTER_GRACE_MS)
                if (isDueScheduled || entity.status == ScreenshotStatus.PENDING_SYSTEM_DELETE) {
                    dueMap[entity.mediaStoreId] = entity
                }
            }
        }

        val dueItems = dueMap.values.toList()
        val notificationManager = appContext.getSystemService(NotificationManager::class.java)
        if (dueItems.isEmpty()) {
            notificationManager?.cancel(DeleteScreenshotWorker.CLEANUP_NOTIFICATION_ID)
            return@withLock ProcessDueOutcome()
        }

        // When canManageMedia (Android 12+) or legacy write permission (< Q) is granted,
        // delete directly with ContentResolver.delete and NEVER show a confirmation notification.
        if (mediaStoreScanner.canDeleteSilently()) {
            notificationManager?.cancel(DeleteScreenshotWorker.CLEANUP_NOTIFICATION_ID)

            var deletedCount = 0
            var freedBytes = 0L
            var hasTransientFailure = false
            val confirmationRequiredItems = mutableListOf<ScreenshotEntity>()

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
                    is DeletionResult.RequiresConfirmation -> {
                        screenshotDao.updateSchedule(
                            mediaStoreId = entity.mediaStoreId,
                            status = ScreenshotStatus.PENDING_SYSTEM_DELETE,
                            deleteAt = entity.deleteAt
                        )
                        confirmationRequiredItems.add(entity)
                    }
                    is DeletionResult.Failed -> {
                        hasTransientFailure = true
                    }
                }
            }

            if (deletedCount > 0) {
                screenshotDao.recordDeletionStats(deletedCount = deletedCount, freedBytes = freedBytes)
            }

            if (confirmationRequiredItems.isNotEmpty() && postNotificationIfNeeded) {
                postSingleBatchConfirmationNotification(notificationManager, confirmationRequiredItems.size)
            }

            return@withLock ProcessDueOutcome(
                deletedCount = deletedCount,
                freedBytes = freedBytes,
                pendingConfirmationItems = confirmationRequiredItems,
                needsRetry = hasTransientFailure
            )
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
            notificationManager?.cancel(DeleteScreenshotWorker.CLEANUP_NOTIFICATION_ID)
            return@withLock ProcessDueOutcome()
        }

        if (postNotificationIfNeeded) {
            val notificationAlreadyVisible = notificationManager?.activeNotifications
                ?.any { it.id == DeleteScreenshotWorker.CLEANUP_NOTIFICATION_ID } == true
            if (hasNewlyExpired || !notificationAlreadyVisible) {
                postSingleBatchConfirmationNotification(notificationManager, existingPending.size)
            }
        }

        ProcessDueOutcome(pendingConfirmationItems = existingPending)
    }

    private fun postSingleBatchConfirmationNotification(
        manager: NotificationManager?,
        count: Int
    ) {
        if (manager == null) return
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
            DeleteScreenshotWorker.CLEANUP_NOTIFICATION_ID,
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

        manager.notify(DeleteScreenshotWorker.CLEANUP_NOTIFICATION_ID, notification)
    }

    companion object {
        private const val ALARM_JITTER_GRACE_MS = 2_000L
    }
}
