package com.example.domain.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class DeletionAlarmReceiver : BroadcastReceiver() {

    @Inject
    lateinit var deletionScheduler: DeletionScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val mediaStoreId = intent.getLongExtra(DeletionScheduler.EXTRA_MEDIA_STORE_ID, -1L)
        if (mediaStoreId > 0L) {
            deletionScheduler.enqueueImmediateWorker(mediaStoreId)
        }
    }
}
