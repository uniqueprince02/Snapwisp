package com.example.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.SnapwispApp
import com.example.data.local.PreferencesRepository
import com.example.data.local.ScreenshotDao
import com.example.data.local.ScreenshotEntity
import com.example.data.local.ScreenshotStatus
import com.example.data.media.MediaStoreScreenshotScanner
import com.example.domain.scheduler.DueDeletionProcessor
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ScreenshotMonitorService : Service() {

    @Inject
    lateinit var mediaStoreScanner: MediaStoreScreenshotScanner

    @Inject
    lateinit var screenshotDao: ScreenshotDao

    @Inject
    lateinit var screenshotDetector: ScreenshotDetector

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    @Inject
    lateinit var overlayPopupManager: OverlayPopupManager

    @Inject
    lateinit var dueDeletionProcessor: DueDeletionProcessor

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mediaObserver: ContentObserver? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startInForeground()
        registerMediaObserver()
        watchScheduledDeletions()
    }

    private fun watchScheduledDeletions() {
        serviceScope.launch {
            dueDeletionProcessor.processDueDeletions(postNotificationIfNeeded = true)
            screenshotDao.observeScheduledScreenshots().collectLatest { scheduled ->
                val nextDeleteAt = scheduled
                    .filter { it.status == ScreenshotStatus.SCHEDULED }
                    .mapNotNull { it.deleteAt }
                    .minOrNull() ?: return@collectLatest
                while (true) {
                    val remaining = nextDeleteAt - System.currentTimeMillis()
                    if (remaining <= 0L) {
                        dueDeletionProcessor.processDueDeletions(postNotificationIfNeeded = true)
                        break
                    }
                    delay(minOf(remaining, 60_000L))
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                serviceScope.launch {
                    preferencesRepository.setServiceEnabled(false)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_CAPTURE_CALLBACK -> {
                handleMediaChange(null)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        mediaObserver?.let { contentResolver.unregisterContentObserver(it) }
        mediaObserver = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startInForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, ScreenshotMonitorService::class.java).apply {
            action = ACTION_STOP_SERVICE
        }
        val stopPending = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, SnapwispApp.CHANNEL_MONITOR)
            .setSmallIcon(R.drawable.ic_notif_snapwisp)
            .setContentTitle(getString(R.string.notif_monitor_title))
            .setContentText(getString(R.string.notif_monitor_text))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, getString(R.string.notif_stop), stopPending)
            .build()
    }

    private fun registerMediaObserver() {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                handleMediaChange(uri)
            }
        }
        contentResolver.registerContentObserver(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            true,
            observer
        )
        mediaObserver = observer
    }

    private fun handleMediaChange(uri: Uri?) {
        serviceScope.launch {
            // Wait ~300ms for screenshot write to complete cleanly
            delay(320L)

            val candidate = if (uri != null) {
                mediaStoreScanner.queryScreenshotByUri(uri) ?: mediaStoreScanner.queryLatestScreenshot()
            } else {
                mediaStoreScanner.queryLatestScreenshot()
            } ?: return@launch

            if (candidate.isPending) return@launch

            val shouldTrigger = screenshotDetector.shouldProcess(
                mediaStoreId = candidate.mediaStoreId,
                displayName = candidate.displayName,
                relativePath = candidate.relativePath,
                createdAtMs = candidate.createdAtMs
            )
            if (!shouldTrigger) return@launch

            val entity = ScreenshotEntity(
                mediaStoreId = candidate.mediaStoreId,
                uri = candidate.uri.toString(),
                displayName = candidate.displayName,
                relativePath = candidate.relativePath,
                sizeBytes = candidate.sizeBytes,
                createdAt = candidate.createdAtMs,
                status = ScreenshotStatus.PENDING_PROMPT
            )
            screenshotDao.insertIfAbsent(entity)

            val prefs = preferencesRepository.getSnapshot()
            if (prefs.delayPopup4Sec) {
                delay(4_000L)
            }
            overlayPopupManager.showForScreenshot(entity)
        }
    }

    companion object {
        const val NOTIFICATION_ID = 7001
        const val ACTION_STOP_SERVICE = "com.aistudio.snapwisp.ACTION_STOP_SERVICE"
        const val ACTION_CAPTURE_CALLBACK = "com.aistudio.snapwisp.ACTION_CAPTURE_CALLBACK"

        fun startService(context: Context) {
            val intent = Intent(context, ScreenshotMonitorService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopService(context: Context) {
            context.stopService(Intent(context, ScreenshotMonitorService::class.java))
        }

        fun notifyScreenCaptureCallback(context: Context) {
            val intent = Intent(context, ScreenshotMonitorService::class.java).apply {
                action = ACTION_CAPTURE_CALLBACK
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }
    }
}
