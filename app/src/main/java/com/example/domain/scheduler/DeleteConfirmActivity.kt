package com.example.domain.scheduler

import android.app.Activity
import android.app.NotificationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.example.data.local.ScreenshotDao
import com.example.data.local.ScreenshotEntity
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

    private var batchItems: List<ScreenshotEntity> = emptyList()
    private var batchBytes: List<Long> = emptyList()
    private var legacyQueueIndex: Int = 0

    private val batchConfirmLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        lifecycleScope.launch {
            if (result.resultCode == Activity.RESULT_OK && batchItems.isNotEmpty()) {
                var totalFreed = 0L
                batchItems.forEachIndexed { idx, entity ->
                    screenshotDao.markDeleted(entity.mediaStoreId)
                    totalFreed += batchBytes.getOrElse(idx) { entity.sizeBytes }
                }
                screenshotDao.recordDeletionStats(
                    deletedCount = batchItems.size,
                    freedBytes = totalFreed
                )
            } else {
                // User declined deletion; restore to KEPT so entries aren't stuck pending
                batchItems.forEach { entity ->
                    screenshotDao.updateSchedule(entity.mediaStoreId, ScreenshotStatus.KEPT, null)
                }
            }
            cancelCleanupNotification()
            finish()
        }
    }

    private val legacySingleLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        lifecycleScope.launch {
            val current = batchItems.getOrNull(legacyQueueIndex)
            if (current != null) {
                if (result.resultCode == Activity.RESULT_OK) {
                    val freed = batchBytes.getOrElse(legacyQueueIndex) { current.sizeBytes }
                    screenshotDao.markDeleted(current.mediaStoreId)
                    screenshotDao.recordDeletionStats(deletedCount = 1, freedBytes = freed)
                } else {
                    screenshotDao.updateSchedule(current.mediaStoreId, ScreenshotStatus.KEPT, null)
                }
            }
            legacyQueueIndex++
            processNextLegacyItem()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        lifecycleScope.launch {
            val pending = loadPendingBatch()
            if (pending.isEmpty()) {
                cancelCleanupNotification()
                finish()
                return@launch
            }

            // Re-verify items in MediaStore & compute actual byte sizes
            val verifiedEntities = mutableListOf<ScreenshotEntity>()
            val verifiedUris = mutableListOf<Uri>()
            val verifiedBytes = mutableListOf<Long>()

            for (entity in pending) {
                val parsedUri = runCatching { Uri.parse(entity.uri) }.getOrNull()
                val scanned = if (parsedUri != null) mediaStoreScanner.queryScreenshotByUri(parsedUri) else null
                if (scanned == null) {
                    screenshotDao.markDeleted(entity.mediaStoreId)
                } else {
                    verifiedEntities.add(entity)
                    verifiedUris.add(scanned.uri)
                    verifiedBytes.add(if (scanned.sizeBytes > 0L) scanned.sizeBytes else entity.sizeBytes)
                }
            }

            if (verifiedEntities.isEmpty()) {
                cancelCleanupNotification()
                finish()
                return@launch
            }

            // If silent media permission was granted before user tapped notification, delete silently
            if (mediaStoreScanner.canDeleteSilently()) {
                var deletedCount = 0
                var freedTotal = 0L
                verifiedEntities.forEachIndexed { idx, entity ->
                    when (val res = mediaStoreScanner.deleteSilentlyWithContentResolver(entity.uri, verifiedBytes[idx])) {
                        is DeletionResult.Deleted -> {
                            screenshotDao.markDeleted(entity.mediaStoreId)
                            deletedCount++
                            freedTotal += res.freedBytes
                        }
                        is DeletionResult.AlreadyGone -> {
                            screenshotDao.markDeleted(entity.mediaStoreId)
                        }
                        else -> Unit
                    }
                }
                if (deletedCount > 0) {
                    screenshotDao.recordDeletionStats(deletedCount = deletedCount, freedBytes = freedTotal)
                }
                cancelCleanupNotification()
                finish()
                return@launch
            }

            batchItems = verifiedEntities
            batchBytes = verifiedBytes

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // Single batched MediaStore.createDeleteRequest covering ALL expired screenshots
                val sender = mediaStoreScanner.buildBatchDeleteRequest(verifiedUris)
                if (sender != null) {
                    batchConfirmLauncher.launch(IntentSenderRequest.Builder(sender).build())
                } else {
                    cancelCleanupNotification()
                    finish()
                }
            } else {
                legacyQueueIndex = 0
                processNextLegacyItem()
            }
        }
    }

    private suspend fun processNextLegacyItem() {
        while (legacyQueueIndex < batchItems.size) {
            val entity = batchItems[legacyQueueIndex]
            val expectedBytes = batchBytes.getOrElse(legacyQueueIndex) { entity.sizeBytes }
            when (val outcome = mediaStoreScanner.deleteScreenshot(entity.uri, expectedBytes)) {
                is DeletionResult.RequiresConfirmation -> {
                    legacySingleLauncher.launch(IntentSenderRequest.Builder(outcome.intentSender).build())
                    return
                }
                is DeletionResult.Deleted -> {
                    screenshotDao.markDeleted(entity.mediaStoreId)
                    screenshotDao.recordDeletionStats(deletedCount = 1, freedBytes = outcome.freedBytes)
                    legacyQueueIndex++
                }
                is DeletionResult.AlreadyGone -> {
                    screenshotDao.markDeleted(entity.mediaStoreId)
                    legacyQueueIndex++
                }
                is DeletionResult.Failed -> {
                    screenshotDao.updateSchedule(entity.mediaStoreId, ScreenshotStatus.KEPT, null)
                    legacyQueueIndex++
                }
            }
        }
        cancelCleanupNotification()
        finish()
    }

    private suspend fun loadPendingBatch(): List<ScreenshotEntity> {
        val map = LinkedHashMap<Long, ScreenshotEntity>()
        screenshotDao.getDueForDeletionSync(System.currentTimeMillis()).forEach {
            map[it.mediaStoreId] = it
        }
        val legacySingleId = intent.getLongExtra(EXTRA_MEDIA_STORE_ID, -1L)
        if (legacySingleId > 0L && !map.containsKey(legacySingleId)) {
            screenshotDao.getByMediaStoreId(legacySingleId)?.let { map[it.mediaStoreId] = it }
        }
        return map.values.toList()
    }

    private fun cancelCleanupNotification() {
        getSystemService(NotificationManager::class.java)
            ?.cancel(DeleteScreenshotWorker.CLEANUP_NOTIFICATION_ID)
    }

    companion object {
        const val EXTRA_MEDIA_STORE_ID = "extra_media_store_id"
    }
}
