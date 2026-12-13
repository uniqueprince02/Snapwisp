package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "screenshots")
data class ScreenshotEntity(
    @PrimaryKey val mediaStoreId: Long,
    val uri: String,
    val displayName: String,
    val relativePath: String,
    val sizeBytes: Long,
    val createdAt: Long,
    val deleteAt: Long? = null,
    val status: ScreenshotStatus = ScreenshotStatus.PENDING_PROMPT,
    val ocrText: String = "",
    val ocrIndexed: Boolean = false
)
