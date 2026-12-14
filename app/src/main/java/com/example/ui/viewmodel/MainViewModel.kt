package com.example.ui.viewmodel

import android.content.Context
import android.content.IntentSender
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppLanguage
import com.example.data.local.AutoDismissBehavior
import com.example.data.local.PreferencesRepository
import com.example.data.local.ScreenshotDao
import com.example.data.local.ScreenshotEntity
import com.example.data.local.ScreenshotStatus
import com.example.data.local.SnapwispPreferences
import com.example.data.local.StatsEntity
import com.example.data.media.DeletionResult
import com.example.data.media.MediaStoreScreenshotScanner
import com.example.data.media.OcrTextExtractor
import com.example.domain.scheduler.DeletionScheduler
import com.example.domain.scheduler.DueDeletionProcessor
import com.example.domain.scheduler.DurationFormatter
import com.example.service.ScreenshotMonitorService
import com.example.ui.theme.ThemeMode
import com.example.util.LocaleHelper
import com.example.util.PermissionHealthChecker
import com.example.util.PermissionHealthState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class DateFilter {
    ALL,
    TODAY,
    LAST_7_DAYS,
    CUSTOM_DAY
}

data class OcrIndexState(
    val isIndexing: Boolean = false,
    val processed: Int = 0,
    val total: Int = 0
)

data class PendingSystemDelete(
    val items: List<ScreenshotEntity>
)

@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val preferencesRepository: PreferencesRepository,
    private val screenshotDao: ScreenshotDao,
    private val mediaStoreScanner: MediaStoreScreenshotScanner,
    private val ocrTextExtractor: OcrTextExtractor,
    private val deletionScheduler: DeletionScheduler,
    private val dueDeletionProcessor: DueDeletionProcessor,
    val permissionChecker: PermissionHealthChecker
) : ViewModel() {

    val preferences: StateFlow<SnapwispPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SnapwispPreferences())

    val screenshots: StateFlow<List<ScreenshotEntity>> = screenshotDao.observeActiveScreenshots()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scheduledScreenshots: StateFlow<List<ScreenshotEntity>> = screenshotDao.observeScheduledScreenshots()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scheduledCount: StateFlow<Int> = screenshotDao.observeScheduledCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val stats: StateFlow<StatsEntity> = screenshotDao.observeStats()
        .combine(MutableStateFlow(Unit)) { entity, _ -> entity ?: StatsEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatsEntity())

    private val _permissionHealth = MutableStateFlow(permissionChecker.check())
    val permissionHealth: StateFlow<PermissionHealthState> = _permissionHealth.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _dateFilter = MutableStateFlow(DateFilter.ALL)
    val dateFilter: StateFlow<DateFilter> = _dateFilter.asStateFlow()

    private val _customDateStartMs = MutableStateFlow<Long?>(null)
    val customDateStartMs: StateFlow<Long?> = _customDateStartMs.asStateFlow()

    private val _ocrIndexState = MutableStateFlow(OcrIndexState())
    val ocrIndexState: StateFlow<OcrIndexState> = _ocrIndexState.asStateFlow()

    private val _deleteConfirmEvents = MutableSharedFlow<IntentSender>()
    val deleteConfirmEvents = _deleteConfirmEvents.asSharedFlow()

    private var pendingConfirmItems: List<ScreenshotEntity> = emptyList()

    val searchResults: StateFlow<List<ScreenshotEntity>> = combine(
        screenshots,
        _searchQuery,
        _dateFilter,
        _customDateStartMs
    ) { all, query, filter, customDayStart ->
        val now = System.currentTimeMillis()
        val todayStart = DurationFormatter.startOfDayMs(now)
        val sevenDaysAgo = todayStart - 6L * 86_400_000L
        val q = query.trim().lowercase()

        all.filter { item ->
            val matchesDate = when (filter) {
                DateFilter.ALL -> true
                DateFilter.TODAY -> item.createdAt >= todayStart
                DateFilter.LAST_7_DAYS -> item.createdAt >= sevenDaysAgo
                DateFilter.CUSTOM_DAY -> {
                    val target = customDayStart
                    target == null || DurationFormatter.startOfDayMs(item.createdAt) == target
                }
            }
            val matchesQuery = q.isEmpty() ||
                item.displayName.lowercase().contains(q) ||
                item.ocrText.lowercase().contains(q)
            matchesDate && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshPermissionsAndMedia()
        watchScheduledTimersInForeground()
    }

    private fun watchScheduledTimersInForeground() {
        viewModelScope.launch {
            screenshotDao.observeScheduledScreenshots().collectLatest { items ->
                val nextDeleteAt = items
                    .filter { it.status == ScreenshotStatus.SCHEDULED }
                    .mapNotNull { it.deleteAt }
                    .minOrNull() ?: return@collectLatest
                while (true) {
                    val remaining = nextDeleteAt - System.currentTimeMillis()
                    if (remaining <= 0L) {
                        withContext(Dispatchers.IO) {
                            dueDeletionProcessor.processDueDeletions(postNotificationIfNeeded = true)
                        }
                        break
                    }
                    delay(minOf(remaining, 30_000L))
                }
            }
        }
    }

    fun refreshPermissionsAndMedia() {
        val currentHealth = permissionChecker.check()
        _permissionHealth.value = currentHealth
        viewModelScope.launch {
            if (currentHealth.mediaAccessGranted) {
                mediaStoreScanner.syncAllScreenshots()
            }
            withContext(Dispatchers.IO) {
                dueDeletionProcessor.processDueDeletions(postNotificationIfNeeded = true)
                deletionScheduler.rescheduleAllPending()
            }
            // Android 14+ AppOpsManager updates can lag slightly when returning from Settings
            delay(450L)
            val refreshed = permissionChecker.check()
            if (refreshed != _permissionHealth.value) {
                _permissionHealth.value = refreshed
                if (refreshed.manageMediaGranted && !currentHealth.manageMediaGranted) {
                    withContext(Dispatchers.IO) {
                        dueDeletionProcessor.processDueDeletions(postNotificationIfNeeded = true)
                    }
                }
            }
        }
    }

    fun cleanUpDueNow() {
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                dueDeletionProcessor.processDueDeletions(postNotificationIfNeeded = false)
            }
            if (outcome.pendingConfirmationItems.isNotEmpty()) {
                val items = outcome.pendingConfirmationItems
                val uris = items.mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() }
                val sender = mediaStoreScanner.buildBatchDeleteRequest(uris)
                    ?: (mediaStoreScanner.deleteScreenshot(items.first().uri, items.first().sizeBytes)
                        as? DeletionResult.RequiresConfirmation)?.intentSender
                if (sender != null) {
                    pendingConfirmItems = items
                    _deleteConfirmEvents.emit(sender)
                }
            }
        }
    }

    fun toggleService(enable: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setServiceEnabled(enable)
            if (enable) {
                ScreenshotMonitorService.startService(appContext)
            } else {
                ScreenshotMonitorService.stopService(appContext)
            }
        }
    }

    fun updateDefaultDuration(minutes: Long) {
        viewModelScope.launch { preferencesRepository.setDefaultDurationMinutes(minutes) }
    }

    fun updateExtraChip1(minutes: Long) {
        viewModelScope.launch { preferencesRepository.setExtraChip1Minutes(minutes) }
    }

    fun updateExtraChip2(minutes: Long) {
        viewModelScope.launch { preferencesRepository.setExtraChip2Minutes(minutes) }
    }

    fun setDelayPopup4Sec(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDelayPopup4Sec(enabled) }
    }

    fun setAutoDismissBehavior(behavior: AutoDismissBehavior) {
        viewModelScope.launch { preferencesRepository.setAutoDismissBehavior(behavior) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage, activityContext: Context? = null) {
        viewModelScope.launch {
            preferencesRepository.setLanguage(language)
            LocaleHelper.applyAppLanguage(activityContext ?: appContext, language)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
            val health = permissionChecker.check()
            if (health.mediaAccessGranted) {
                mediaStoreScanner.syncAllScreenshots()
                if (health.overlayGranted) {
                    preferencesRepository.setServiceEnabled(true)
                    ScreenshotMonitorService.startService(appContext)
                }
            }
        }
    }

    fun scheduleScreenshots(items: List<ScreenshotEntity>, minutes: Long) {
        viewModelScope.launch {
            items.forEach { entity ->
                deletionScheduler.scheduleDeletion(entity, minutes)
            }
        }
    }

    fun cancelTimers(items: List<ScreenshotEntity>) {
        viewModelScope.launch {
            items.forEach { entity ->
                deletionScheduler.cancelTimer(entity.mediaStoreId)
            }
        }
    }

    fun deleteScreenshotsNow(items: List<ScreenshotEntity>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            if (items.size > 1 && !mediaStoreScanner.canDeleteSilently()) {
                val uris = items.mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() }
                val sender = mediaStoreScanner.buildBatchDeleteRequest(uris)
                if (sender != null) {
                    pendingConfirmItems = items
                    _deleteConfirmEvents.emit(sender)
                    return@launch
                }
            }

            val needConfirm = mutableListOf<ScreenshotEntity>()
            items.forEach { entity ->
                deletionScheduler.cancelTimer(entity.mediaStoreId)
                when (val result = mediaStoreScanner.deleteScreenshot(entity.uri, entity.sizeBytes)) {
                    is DeletionResult.Deleted -> {
                        screenshotDao.markDeleted(entity.mediaStoreId)
                        screenshotDao.recordDeletionStats(result.freedBytes)
                    }
                    is DeletionResult.AlreadyGone -> {
                        screenshotDao.markDeleted(entity.mediaStoreId)
                    }
                    is DeletionResult.RequiresConfirmation -> {
                        needConfirm.add(entity)
                    }
                    is DeletionResult.Failed -> Unit
                }
            }

            if (needConfirm.isNotEmpty()) {
                pendingConfirmItems = needConfirm
                val uris = needConfirm.mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() }
                val sender = mediaStoreScanner.buildBatchDeleteRequest(uris)
                    ?: (mediaStoreScanner.deleteScreenshot(needConfirm.first().uri, needConfirm.first().sizeBytes)
                        as? DeletionResult.RequiresConfirmation)?.intentSender
                if (sender != null) {
                    _deleteConfirmEvents.emit(sender)
                }
            }
        }
    }

    fun onSystemDeleteConfirmResult(approved: Boolean) {
        val items = pendingConfirmItems
        pendingConfirmItems = emptyList()
        if (!approved || items.isEmpty()) return

        viewModelScope.launch {
            var totalFreed = 0L
            items.forEach { entity ->
                deletionScheduler.cancelTimer(entity.mediaStoreId)
                screenshotDao.markDeleted(entity.mediaStoreId)
                totalFreed += entity.sizeBytes
            }
            screenshotDao.recordDeletionStats(deletedCount = items.size, freedBytes = totalFreed)
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setDateFilter(filter: DateFilter, customDayStartMs: Long? = null) {
        _dateFilter.value = filter
        if (filter == DateFilter.CUSTOM_DAY) {
            _customDateStartMs.value = customDayStartMs?.let { DurationFormatter.startOfDayMs(it) }
        }
    }

    fun runOfflineOcrIndexing() {
        if (_ocrIndexState.value.isIndexing) return
        viewModelScope.launch {
            if (_permissionHealth.value.mediaAccessGranted) {
                mediaStoreScanner.syncAllScreenshots()
            }
            val pending = screenshotDao.getUnindexedScreenshots()
            if (pending.isEmpty()) {
                _ocrIndexState.value = OcrIndexState(isIndexing = false, processed = 0, total = 0)
                return@launch
            }
            _ocrIndexState.value = OcrIndexState(isIndexing = true, processed = 0, total = pending.size)
            pending.forEachIndexed { index, item ->
                val text = ocrTextExtractor.extractText(item.uri)
                screenshotDao.updateOcrText(item.mediaStoreId, text)
                _ocrIndexState.value = OcrIndexState(
                    isIndexing = true,
                    processed = index + 1,
                    total = pending.size
                )
            }
            _ocrIndexState.value = OcrIndexState(
                isIndexing = false,
                processed = pending.size,
                total = pending.size
            )
        }
    }

    fun indexSingleScreenshotOcr(entity: ScreenshotEntity) {
        if (entity.ocrIndexed) return
        viewModelScope.launch {
            val text = ocrTextExtractor.extractText(entity.uri)
            screenshotDao.updateOcrText(entity.mediaStoreId, text)
        }
    }
}
