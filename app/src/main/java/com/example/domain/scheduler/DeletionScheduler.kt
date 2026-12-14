package com.example.domain.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.local.ScreenshotDao
import com.example.data.local.ScreenshotEntity
import com.example.data.local.ScreenshotStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeletionScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val alarmManager: AlarmManager,
    private val workManager: WorkManager,
    private val screenshotDao: ScreenshotDao
) {
    suspend fun scheduleDeletion(
        entity: ScreenshotEntity,
        delayMinutes: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Long {
        val deleteAt = nowMs + delayMinutes.coerceAtLeast(1L) * 60_000L
        val updated = entity.copy(
            deleteAt = deleteAt,
            status = ScreenshotStatus.SCHEDULED
        )
        screenshotDao.upsert(updated)
        enqueuePlatformTimers(entity.mediaStoreId, deleteAt, nowMs)
        ensurePeriodicSweepScheduled()
        return deleteAt
    }

    suspend fun scheduleDeletionAt(
        mediaStoreId: Long,
        deleteAt: Long,
        nowMs: Long = System.currentTimeMillis()
    ) {
        screenshotDao.updateSchedule(mediaStoreId, ScreenshotStatus.SCHEDULED, deleteAt)
        enqueuePlatformTimers(mediaStoreId, deleteAt, nowMs)
        ensurePeriodicSweepScheduled()
    }

    suspend fun markKeep(entity: ScreenshotEntity) {
        cancelPlatformTimers(entity.mediaStoreId)
        screenshotDao.upsert(
            entity.copy(
                deleteAt = null,
                status = ScreenshotStatus.KEPT
            )
        )
    }

    suspend fun cancelTimer(mediaStoreId: Long) {
        cancelPlatformTimers(mediaStoreId)
        screenshotDao.updateSchedule(mediaStoreId, ScreenshotStatus.KEPT, null)
    }

    suspend fun rescheduleAllPending(nowMs: Long = System.currentTimeMillis()) {
        val scheduled = screenshotDao.getScheduledScreenshotsSync()
        scheduled.forEach { entity ->
            val targetAt = entity.deleteAt ?: return@forEach
            if (targetAt <= nowMs) {
                enqueueImmediateWorker(entity.mediaStoreId)
            } else {
                enqueuePlatformTimers(entity.mediaStoreId, targetAt, nowMs)
            }
        }
        ensurePeriodicSweepScheduled()
    }

    fun ensurePeriodicSweepScheduled() {
        val periodicRequest = PeriodicWorkRequestBuilder<DeleteScreenshotWorker>(
            15L,
            TimeUnit.MINUTES
        ).build()
        workManager.enqueueUniquePeriodicWork(
            PERIODIC_SWEEP_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            periodicRequest
        )
    }

    fun enqueueImmediateWorker(mediaStoreId: Long) {
        val request = OneTimeWorkRequestBuilder<DeleteScreenshotWorker>()
            .setInputData(workData(mediaStoreId))
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        workManager.enqueueUniqueWork(
            uniqueWorkName(mediaStoreId),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    private fun enqueuePlatformTimers(mediaStoreId: Long, deleteAt: Long, nowMs: Long) {
        val delayMs = (deleteAt - nowMs).coerceAtLeast(1_000L)

        // 1. WorkManager backup / durable schedule
        val workRequest = OneTimeWorkRequestBuilder<DeleteScreenshotWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(workData(mediaStoreId))
            .build()
        workManager.enqueueUniqueWork(
            uniqueWorkName(mediaStoreId),
            ExistingWorkPolicy.REPLACE,
            workRequest
        )

        // 2. Exact alarm (or inexact idle-safe fallback if permission not yet granted on Android 12+)
        val pendingIntent = buildAlarmPendingIntent(mediaStoreId)
        if (canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                deleteAt,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                deleteAt,
                pendingIntent
            )
        }
    }

    private fun cancelPlatformTimers(mediaStoreId: Long) {
        workManager.cancelUniqueWork(uniqueWorkName(mediaStoreId))
        alarmManager.cancel(buildAlarmPendingIntent(mediaStoreId))
    }

    private fun buildAlarmPendingIntent(mediaStoreId: Long): PendingIntent {
        val intent = Intent(context, DeletionAlarmReceiver::class.java).apply {
            action = ACTION_DELETE_ALARM
            putExtra(EXTRA_MEDIA_STORE_ID, mediaStoreId)
        }
        return PendingIntent.getBroadcast(
            context,
            mediaStoreId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun workData(mediaStoreId: Long): Data =
        Data.Builder().putLong(EXTRA_MEDIA_STORE_ID, mediaStoreId).build()

    companion object {
        const val ACTION_DELETE_ALARM = "com.aistudio.snapwisp.ACTION_DELETE_ALARM"
        const val EXTRA_MEDIA_STORE_ID = "extra_media_store_id"
        private const val PERIODIC_SWEEP_WORK_NAME = "snapwisp_periodic_due_sweep"

        fun uniqueWorkName(mediaStoreId: Long): String = "delete_screenshot_$mediaStoreId"
    }
}
