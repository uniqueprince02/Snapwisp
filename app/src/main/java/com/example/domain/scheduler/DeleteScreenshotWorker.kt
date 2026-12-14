package com.example.domain.scheduler

import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.example.R
import com.example.SnapwispApp
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class DeleteScreenshotWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val dueDeletionProcessor: DueDeletionProcessor
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val notification = NotificationCompat.Builder(appContext, SnapwispApp.CHANNEL_MONITOR)
            .setSmallIcon(R.drawable.ic_notif_snapwisp)
            .setContentTitle(appContext.getString(R.string.app_name))
            .setContentText(appContext.getString(R.string.popup_shredding))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
        return ForegroundInfo(WORKER_FOREGROUND_ID, notification)
    }

    override suspend fun doWork(): Result {
        val triggeredId = inputData.getLong(DeletionScheduler.EXTRA_MEDIA_STORE_ID, -1L)
        val outcome = dueDeletionProcessor.processDueDeletions(
            triggeredId = triggeredId,
            postNotificationIfNeeded = true
        )
        return if (outcome.needsRetry && runAttemptCount < 3) {
            Result.retry()
        } else {
            Result.success()
        }
    }

    companion object {
        const val CLEANUP_NOTIFICATION_ID = 7002
        private const val WORKER_FOREGROUND_ID = 7003
    }
}
