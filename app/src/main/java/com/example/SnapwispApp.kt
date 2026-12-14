package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.example.domain.scheduler.DeletionScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class SnapwispApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var deletionScheduler: DeletionScheduler

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        deletionScheduler.ensurePeriodicSweepScheduled()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return

        val monitorChannel = NotificationChannel(
            CHANNEL_MONITOR,
            getString(R.string.notif_channel_monitor),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notif_channel_monitor_desc)
            setShowBadge(false)
        }

        val cleanupChannel = NotificationChannel(
            CHANNEL_CLEANUP,
            getString(R.string.notif_channel_cleanup),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.notif_channel_cleanup_desc)
        }

        manager.createNotificationChannel(monitorChannel)
        manager.createNotificationChannel(cleanupChannel)
    }

    companion object {
        const val CHANNEL_MONITOR = "snapwisp_monitor"
        const val CHANNEL_CLEANUP = "snapwisp_cleanup"
    }
}
