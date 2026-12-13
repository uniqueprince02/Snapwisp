package com.example

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.data.local.ScreenshotEntity
import com.example.data.local.ScreenshotStatus
import com.example.data.local.SnapwispDatabase
import com.example.domain.scheduler.DeletionScheduler
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: SnapwispDatabase
    private lateinit var alarmManager: AlarmManager
    private lateinit var workManager: WorkManager
    private lateinit var scheduler: DeletionScheduler

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, SnapwispDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        val config = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        workManager = WorkManager.getInstance(context)
        alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        scheduler = DeletionScheduler(
            context = context,
            alarmManager = alarmManager,
            workManager = workManager,
            screenshotDao = database.screenshotDao()
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `app name matches Snapwisp`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("Snapwisp", appName)
    }

    @Test
    fun `scheduleDeletion persists entity and schedules alarm and can cancel`() = runTest {
        val now = 1_765_600_000_000L
        val entity = ScreenshotEntity(
            mediaStoreId = 505L,
            uri = "content://media/external/images/media/505",
            displayName = "Screenshot_test.png",
            relativePath = "Pictures/Screenshots/",
            sizeBytes = 512_000L,
            createdAt = now
        )

        val deleteAt = scheduler.scheduleDeletion(entity, delayMinutes = 45L, nowMs = now)
        assertEquals(now + 45L * 60_000L, deleteAt)

        val stored = database.screenshotDao().getByMediaStoreId(505L)
        assertNotNull(stored)
        assertEquals(ScreenshotStatus.SCHEDULED, stored?.status)
        assertEquals(deleteAt, stored?.deleteAt)

        val shadowAlarm = shadowOf(alarmManager)
        assertTrue(shadowAlarm.scheduledAlarms.isNotEmpty())

        scheduler.cancelTimer(505L)
        val afterCancel = database.screenshotDao().getByMediaStoreId(505L)
        assertEquals(ScreenshotStatus.KEPT, afterCancel?.status)
        assertNull(afterCancel?.deleteAt)
    }
}
