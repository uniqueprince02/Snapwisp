package com.example

import com.example.data.media.MediaStoreScreenshotScanner
import com.example.service.ScreenshotDetector
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotDetectorTest {

    @Test
    fun `identifies screenshot by display name or relative path`() {
        assertTrue(
            MediaStoreScreenshotScanner.isScreenshotMetadata(
                displayName = "Screenshot_20261213_100000.png",
                relativePath = "Pictures/",
                dataPath = null
            )
        )
        assertTrue(
            MediaStoreScreenshotScanner.isScreenshotMetadata(
                displayName = "IMG_001.jpg",
                relativePath = "DCIM/Screenshots/",
                dataPath = null
            )
        )
        assertFalse(
            MediaStoreScreenshotScanner.isScreenshotMetadata(
                displayName = "PXL_20261213_100000.jpg",
                relativePath = "DCIM/Camera/",
                dataPath = null
            )
        )
    }

    @Test
    fun `ignores duplicate mediaStoreId within dedup window`() {
        val detector = ScreenshotDetector()
        val now = 1_000_000L

        assertTrue(
            detector.shouldProcess(
                mediaStoreId = 42L,
                displayName = "Screenshot_1.png",
                relativePath = "Pictures/Screenshots/",
                createdAtMs = now - 500L,
                nowMs = now
            )
        )

        // Same ID 1 second later must be ignored
        assertFalse(
            detector.shouldProcess(
                mediaStoreId = 42L,
                displayName = "Screenshot_1.png",
                relativePath = "Pictures/Screenshots/",
                createdAtMs = now - 500L,
                nowMs = now + 1_000L
            )
        )

        // Same ID after dedup window expires can be processed again
        assertTrue(
            detector.shouldProcess(
                mediaStoreId = 42L,
                displayName = "Screenshot_1.png",
                relativePath = "Pictures/Screenshots/",
                createdAtMs = now + 5_000L,
                nowMs = now + 5_500L
            )
        )
    }

    @Test
    fun `ignores stale non-recent screenshots`() {
        val detector = ScreenshotDetector()
        val now = 2_000_000L

        assertFalse(
            detector.shouldProcess(
                mediaStoreId = 99L,
                displayName = "Screenshot_old.png",
                relativePath = "Pictures/Screenshots/",
                createdAtMs = now - 60_000L,
                nowMs = now
            )
        )
    }
}
