package com.example.domain.scheduler

import android.app.Activity
import android.app.NotificationManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.example.data.local.ScreenshotDao
import com.example.data.local.ScreenshotStatus
import com.example.data.media.DeletionResult
import com.example.data.media.MediaStoreScreenshotScanner
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class DeleteConfirmActivity : ComponentActivity() {

    @Inject
    lateinit var mediaStoreScanner: MediaStoreScreenshotScanner

    @Inject
    lateinit var screenshotDao: ScreenshotDao

    private var mediaStoreId: Long = -1L
    private var sizeBytes: Long = 0L

    private val confirmLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        lifecycleScope.launch {
            if (result.resultCode == Activity.RESULT_OK && mediaStoreId > 0L) {
                screenshotDao.markDeleted(mediaStoreId)
                screenshotDao.recordDeletionStats(sizeBytes)
            } else if (mediaStoreId > 0L) {
                // User declined deletion; restore to KEPT so it isn't stuck
                screenshotDao.updateSchedule(mediaStoreId, ScreenshotStatus.KEPT, null)
            }
            getSystemService(NotificationManager::class.java)?.cancel(mediaStoreId.hashCode())
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mediaStoreId = intent.getLongExtra(EXTRA_MEDIA_STORE_ID, -1L)
        val uriString = intent.getStringExtra(EXTRA_URI).orEmpty()
        sizeBytes = intent.getLongExtra(EXTRA_SIZE_BYTES, 0L)

        if (mediaStoreId <= 0L || uriString.isBlank()) {
            finish()
            return
        }

        lifecycleScope.launch {
            when (val outcome = mediaStoreScanner.deleteScreenshot(uriString, sizeBytes)) {
                is DeletionResult.RequiresConfirmation -> {
                    confirmLauncher.launch(
                        IntentSenderRequest.Builder(outcome.intentSender).build()
                    )
                }
                is DeletionResult.Deleted -> {
                    screenshotDao.markDeleted(mediaStoreId)
                    screenshotDao.recordDeletionStats(outcome.freedBytes)
                    finish()
                }
                is DeletionResult.AlreadyGone -> {
                    screenshotDao.markDeleted(mediaStoreId)
                    finish()
                }
                is DeletionResult.Failed -> {
                    finish()
                }
            }
        }
    }

    companion object {
        const val EXTRA_MEDIA_STORE_ID = "extra_media_store_id"
        const val EXTRA_URI = "extra_uri"
        const val EXTRA_SIZE_BYTES = "extra_size_bytes"
    }
}
