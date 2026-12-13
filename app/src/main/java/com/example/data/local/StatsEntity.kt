package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "deletion_stats")
data class StatsEntity(
    @PrimaryKey val id: Int = 1,
    val totalDeletedCount: Int = 0,
    val totalFreedBytes: Long = 0L
)
