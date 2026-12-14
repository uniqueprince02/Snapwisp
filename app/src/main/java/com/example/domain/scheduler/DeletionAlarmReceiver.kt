package com.example.domain.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class DeletionAlarmReceiver : BroadcastReceiver() {

    @Inject
    lateinit var dueDeletionProcessor: DueDeletionProcessor

    @Inject
    lateinit var deletionScheduler: DeletionScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val mediaStoreId = intent.getLongExtra(DeletionScheduler.EXTRA_MEDIA_STORE_ID, -1L)
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val outcome = dueDeletionProcessor.processDueDeletions(
                    triggeredId = mediaStoreId,
                    postNotificationIfNeeded = true
                )
                if (outcome.needsRetry && mediaStoreId > 0L) {
                    deletionScheduler.enqueueImmediateWorker(mediaStoreId)
                }
            } catch (_: Throwable) {
                if (mediaStoreId > 0L) {
                    runCatching { deletionScheduler.enqueueImmediateWorker(mediaStoreId) }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
