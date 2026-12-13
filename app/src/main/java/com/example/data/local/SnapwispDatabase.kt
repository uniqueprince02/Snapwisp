package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class SnapwispConverters {
    @TypeConverter
    fun fromStatus(status: ScreenshotStatus): String = status.name

    @TypeConverter
    fun toStatus(value: String): ScreenshotStatus =
        runCatching { ScreenshotStatus.valueOf(value) }.getOrDefault(ScreenshotStatus.KEPT)
}

@Database(
    entities = [ScreenshotEntity::class, StatsEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(SnapwispConverters::class)
abstract class SnapwispDatabase : RoomDatabase() {
    abstract fun screenshotDao(): ScreenshotDao
}
