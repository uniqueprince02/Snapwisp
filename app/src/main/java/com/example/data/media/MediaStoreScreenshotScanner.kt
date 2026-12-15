package com.example.data.media

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.data.local.ScreenshotDao
import com.example.data.local.ScreenshotEntity
import com.example.data.local.ScreenshotStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

sealed interface DeletionResult {
    data class Deleted(val freedBytes: Long) : DeletionResult
    data object AlreadyGone : DeletionResult
    data class RequiresConfirmation(val intentSender: IntentSender) : DeletionResult
    data class Failed(val reason: String) : DeletionResult
}

data class ScannedScreenshot(
    val mediaStoreId: Long,
    val uri: Uri,
    val displayName: String,
    val relativePath: String,
    val sizeBytes: Long,
    val createdAtMs: Long,
    val isPending: Boolean
)

@Singleton
class MediaStoreScreenshotScanner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val screenshotDao: ScreenshotDao
) {
    private val contentResolver: ContentResolver get() = context.contentResolver

    suspend fun syncAllScreenshots(): Int = withContext(Dispatchers.IO) {
        val found = queryAllScreenshots()
        val foundIds = found.map { it.mediaStoreId }.toSet()

        found.forEach { item ->
            if (!item.isPending) {
                screenshotDao.insertIfAbsent(
                    ScreenshotEntity(
                        mediaStoreId = item.mediaStoreId,
                        uri = item.uri.toString(),
                        displayName = item.displayName,
                        relativePath = item.relativePath,
                        sizeBytes = item.sizeBytes,
                        createdAt = item.createdAtMs,
                        status = ScreenshotStatus.KEPT
                    )
                )
            }
        }

        // Remove stale entries that no longer exist in MediaStore
        val existing = screenshotDao.getAllActiveSync()
        existing.forEach { entity ->
            if (entity.mediaStoreId !in foundIds && entity.status != ScreenshotStatus.DELETED) {
                screenshotDao.markDeleted(entity.mediaStoreId)
            }
        }

        found.size
    }

    suspend fun queryScreenshotByUri(uri: Uri): ScannedScreenshot? = withContext(Dispatchers.IO) {
        runCatching {
            val idFromUri = runCatching { ContentUris.parseId(uri) }.getOrNull()
            val projection = buildProjection()
            val targetUri = if (idFromUri != null) {
                ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, idFromUri)
            } else {
                uri
            }
            contentResolver.query(targetUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    readRow(cursor)
                } else null
            }
        }.getOrNull()
    }

    suspend fun queryLatestScreenshot(): ScannedScreenshot? = withContext(Dispatchers.IO) {
        val projection = buildProjection()
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
        runCatching {
            contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                var checked = 0
                while (cursor.moveToNext() && checked < 15) {
                    checked++
                    val item = readRow(cursor)
                    if (item != null && !item.isPending && isScreenshotMetadata(item.displayName, item.relativePath, null)) {
                        return@use item
                    }
                }
                null
            }
        }.getOrNull()
    }

    suspend fun queryAllScreenshots(): List<ScannedScreenshot> = withContext(Dispatchers.IO) {
        val results = mutableListOf<ScannedScreenshot>()
        val projection = buildProjection()
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
        runCatching {
            contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val item = readRow(cursor) ?: continue
                    if (isScreenshotMetadata(item.displayName, item.relativePath, null)) {
                        results.add(item)
                    }
                }
            }
        }
        results
    }

    fun canDeleteSilently(): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> MediaStore.canManageMedia(context)
            Build.VERSION.SDK_INT == Build.VERSION_CODES.R -> false
            Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            else -> true
        }
    }

    /**
     * Performs direct ContentResolver.delete without triggering any confirmation UI.
     * Used by the background worker whenever canDeleteSilently() (e.g. MediaStore.canManageMedia) is true.
     */
    suspend fun deleteSilentlyWithContentResolver(
        uriString: String,
        knownSizeBytes: Long
    ): DeletionResult = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
            ?: return@withContext DeletionResult.Failed("Invalid URI")

        val existing = queryScreenshotByUri(uri)
            ?: return@withContext DeletionResult.AlreadyGone

        val actualBytes = if (existing.sizeBytes > 0L) existing.sizeBytes else knownSizeBytes

        try {
            val rows = contentResolver.delete(existing.uri, null, null)
            if (rows > 0) {
                DeletionResult.Deleted(actualBytes)
            } else {
                // Re-check if already removed concurrently
                if (queryScreenshotByUri(existing.uri) == null) {
                    DeletionResult.AlreadyGone
                } else {
                    DeletionResult.Failed("ContentResolver.delete returned 0 rows")
                }
            }
        } catch (securityException: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                securityException is RecoverableSecurityException
            ) {
                DeletionResult.RequiresConfirmation(
                    securityException.userAction.actionIntent.intentSender
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val pendingIntent = MediaStore.createDeleteRequest(contentResolver, listOf(existing.uri))
                DeletionResult.RequiresConfirmation(pendingIntent.intentSender)
            } else {
                DeletionResult.Failed(securityException.message ?: "Permission denied")
            }
        } catch (e: Exception) {
            DeletionResult.Failed(e.message ?: "Silent deletion failed")
        }
    }

    suspend fun deleteScreenshot(uriString: String, knownSizeBytes: Long): DeletionResult =
        withContext(Dispatchers.IO) {
            val uri = runCatching { Uri.parse(uriString) }.getOrNull()
                ?: return@withContext DeletionResult.Failed("Invalid URI")

            val existing = queryScreenshotByUri(uri)
                ?: return@withContext DeletionResult.AlreadyGone

            val actualBytes = if (existing.sizeBytes > 0L) existing.sizeBytes else knownSizeBytes

            try {
                if (canDeleteSilently()) {
                    val rows = contentResolver.delete(existing.uri, null, null)
                    return@withContext if (rows > 0) {
                        DeletionResult.Deleted(actualBytes)
                    } else {
                        DeletionResult.Failed("MediaStore delete returned 0 rows")
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val pendingIntent = MediaStore.createDeleteRequest(contentResolver, listOf(existing.uri))
                    return@withContext DeletionResult.RequiresConfirmation(pendingIntent.intentSender)
                }

                val rows = contentResolver.delete(existing.uri, null, null)
                if (rows > 0) {
                    DeletionResult.Deleted(actualBytes)
                } else {
                    DeletionResult.Failed("Delete returned 0 rows")
                }
            } catch (securityException: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    securityException is RecoverableSecurityException
                ) {
                    DeletionResult.RequiresConfirmation(
                        securityException.userAction.actionIntent.intentSender
                    )
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val pendingIntent = MediaStore.createDeleteRequest(contentResolver, listOf(existing.uri))
                    DeletionResult.RequiresConfirmation(pendingIntent.intentSender)
                } else {
                    DeletionResult.Failed(securityException.message ?: "Permission denied")
                }
            } catch (e: Exception) {
                DeletionResult.Failed(e.message ?: "Deletion failed")
            }
        }

    fun buildBatchDeleteRequest(uris: List<Uri>): IntentSender? {
        if (uris.isEmpty()) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                MediaStore.createDeleteRequest(contentResolver, uris).intentSender
            }.getOrNull()
        } else {
            null
        }
    }

    private fun buildProjection(): Array<String> {
        val cols = mutableListOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.DATE_ADDED
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cols.add(MediaStore.Images.Media.RELATIVE_PATH)
            cols.add(MediaStore.Images.Media.IS_PENDING)
        } else {
            @Suppress("DEPRECATION")
            cols.add(MediaStore.Images.Media.DATA)
        }
        return cols.toTypedArray()
    }

    private fun readRow(cursor: android.database.Cursor): ScannedScreenshot? {
        val idCol = cursor.getColumnIndex(MediaStore.Images.Media._ID)
        val nameCol = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
        val sizeCol = cursor.getColumnIndex(MediaStore.Images.Media.SIZE)
        val dateCol = cursor.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
        if (idCol < 0) return null

        val id = cursor.getLong(idCol)
        val displayName = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
        val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
        val dateAddedSec = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
        val createdAtMs = if (dateAddedSec > 0L) dateAddedSec * 1000L else System.currentTimeMillis()

        val relPath: String
        val isPending: Boolean
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val relCol = cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
            val pendCol = cursor.getColumnIndex(MediaStore.Images.Media.IS_PENDING)
            relPath = if (relCol >= 0) cursor.getString(relCol).orEmpty() else ""
            isPending = pendCol >= 0 && cursor.getInt(pendCol) == 1
        } else {
            @Suppress("DEPRECATION")
            val dataCol = cursor.getColumnIndex(MediaStore.Images.Media.DATA)
            relPath = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else ""
            isPending = false
        }

        val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
        return ScannedScreenshot(
            mediaStoreId = id,
            uri = uri,
            displayName = displayName,
            relativePath = relPath,
            sizeBytes = sizeBytes,
            createdAtMs = createdAtMs,
            isPending = isPending
        )
    }

    companion object {
        /**
         * Pure function used by both MediaStore scanner and unit tests to identify screenshots.
         */
        fun isScreenshotMetadata(
            displayName: String?,
            relativePath: String?,
            dataPath: String?
        ): Boolean {
            val combined = listOfNotNull(displayName, relativePath, dataPath)
                .joinToString(" ")
                .lowercase()
            return combined.contains("screenshot") || combined.contains("screenshots")
        }
    }
}
