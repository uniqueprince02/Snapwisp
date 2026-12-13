package com.example.service

import com.example.data.media.MediaStoreScreenshotScanner
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stateful deduplicator and metadata validator for newly observed screenshots.
 */
@Singleton
class ScreenshotDetector @Inject constructor() {

    private val recentlySeen = LinkedHashMap<Long, Long>()

    @Synchronized
    fun shouldProcess(
        mediaStoreId: Long,
        displayName: String?,
        relativePath: String?,
        createdAtMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        dedupWindowMs: Long = DEFAULT_DEDUP_WINDOW_MS,
        maxAgeMs: Long = DEFAULT_MAX_AGE_MS
    ): Boolean {
        if (mediaStoreId <= 0L) return false
        if (!MediaStoreScreenshotScanner.isScreenshotMetadata(displayName, relativePath, null)) {
            return false
        }
        // Ignore old items touched by unrelated gallery operations unless timestamp is missing
        if (createdAtMs > 0L && (nowMs - createdAtMs) > maxAgeMs) {
            return false
        }

        // Prune expired entries
        val iterator = recentlySeen.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (nowMs - entry.value > dedupWindowMs) {
                iterator.remove()
            }
        }

        val lastSeenAt = recentlySeen[mediaStoreId]
        if (lastSeenAt != null && (nowMs - lastSeenAt) <= dedupWindowMs) {
            return false
        }

        recentlySeen[mediaStoreId] = nowMs
        return true
    }

    @Synchronized
    fun clear() {
        recentlySeen.clear()
    }

    companion object {
        const val DEFAULT_DEDUP_WINDOW_MS = 4_000L
        const val DEFAULT_MAX_AGE_MS = 30_000L
    }
}
