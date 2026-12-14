package com.example.domain.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.PreferencesRepository
import com.example.service.ScreenshotMonitorService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BootAndUpdateReceiver : BroadcastReceiver() {

    @Inject
    lateinit var dueDeletionProcessor: DueDeletionProcessor

    @Inject
    lateinit var deletionScheduler: DeletionScheduler

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                dueDeletionProcessor.processDueDeletions(postNotificationIfNeeded = true)
                deletionScheduler.rescheduleAllPending()
                val prefs = preferencesRepository.getSnapshot()
                if (prefs.serviceEnabled) {
                    ScreenshotMonitorService.startService(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
