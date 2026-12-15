package com.example.ui.screens.screenshots

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ScreenshotEntity
import com.example.data.local.ScreenshotStatus
import com.example.domain.scheduler.DateGroupHeader
import com.example.domain.scheduler.DateGroupKey
import com.example.domain.scheduler.DurationFormatter
import com.example.ui.components.DurationPickerDialog
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.LocalSnapwispGlass
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.liquidGlassSurface
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ScreenshotsScreen(
    screenshots: List<ScreenshotEntity>,
    mediaGranted: Boolean,
    manageMediaGranted: Boolean,
    canRequestManageMedia: Boolean,
    defaultDurationMinutes: Long,
    onRequestMedia: () -> Unit,
    onRequestManageMedia: () -> Unit,
    onCleanUpDue: () -> Unit,
    onRefresh: () -> Unit,
    onSetTimer: (List<ScreenshotEntity>, Long) -> Unit,
    onCancelTimer: (List<ScreenshotEntity>) -> Unit,
    onDeleteNow: (List<ScreenshotEntity>) -> Unit,
    onEnsureOcr: (ScreenshotEntity) -> Unit,
    bottomContentPadding: Dp
) {
    val context = LocalContext.current
    val glass = LocalSnapwispGlass.current
    val haptic = LocalHapticFeedback.current

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val collapsedGroups = remember { mutableStateMapOf<Long, Boolean>() }
    val selectedIds = remember { mutableStateMapOf<Long, Boolean>() }
    val inSelectionMode = selectedIds.values.any { it }

    var viewerStartIndex by remember { mutableStateOf<Int?>(null) }
    var showTimerPickerFor by remember { mutableStateOf<List<ScreenshotEntity>?>(null) }

    if (inSelectionMode) {
        BackHandler { selectedIds.clear() }
    }

    val grouped = remember(screenshots) {
        val map = LinkedHashMap<DateGroupHeader, MutableList<ScreenshotEntity>>()
        screenshots.forEach { item ->
            val header = DurationFormatter.groupHeaderForTimestamp(item.createdAt)
            map.getOrPut(header) { mutableListOf() }.add(item)
        }
        map
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
        ) {
            // Header or Multi-select contextual bar
            if (inSelectionMode) {
                val selectedItems = screenshots.filter { selectedIds[it.mediaStoreId] == true }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .liquidGlassSurface(shape = RoundedCornerShape(24.dp), highlightAccent = true)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { selectedIds.clear() },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                    }
                    Text(
                        text = stringResource(R.string.selected_count, selectedItems.size),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { showTimerPickerFor = selectedItems },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = stringResource(R.string.action_set_timer))
                    }
                    IconButton(
                        onClick = {
                            onCancelTimer(selectedItems)
                            selectedIds.clear()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Rounded.BookmarkAdded, contentDescription = stringResource(R.string.action_cancel_timer))
                    }
                    IconButton(
                        onClick = {
                            shareScreenshots(context, selectedItems)
                            selectedIds.clear()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.action_share))
                    }
                    IconButton(
                        onClick = {
                            onDeleteNow(selectedItems)
                            selectedIds.clear()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            Icons.Rounded.DeleteForever,
                            contentDescription = stringResource(R.string.action_delete_now),
                            tint = glass.statusDanger
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.screenshots_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRefresh()
                        },
                        modifier = Modifier
                            .liquidGlassSurface(shape = CircleShape)
                            .minimumInteractiveComponentSize()
                            .testTag("screenshots_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.screenshots_sync)
                        )
                    }
                }
            }

            val dueItemsCount = remember(screenshots, nowMs) {
                screenshots.count { item ->
                    item.status == ScreenshotStatus.PENDING_SYSTEM_DELETE ||
                        (item.status == ScreenshotStatus.SCHEDULED &&
                            item.deleteAt != null &&
                            item.deleteAt <= nowMs)
                }
            }

            if (dueItemsCount > 0 && !manageMediaGranted && !inSelectionMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .liquidGlassSurface(shape = RoundedCornerShape(22.dp), highlightAccent = true)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        tint = glass.statusWarn,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.due_cleanup_banner_title, dueItemsCount),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.due_cleanup_banner_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (!manageMediaGranted && canRequestManageMedia) {
                        Text(
                            text = stringResource(R.string.banner_silent_cleanup_cta),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onRequestManageMedia() }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("due_enable_silent_button")
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Button(
                        onClick = onCleanUpDue,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.highlightChipStart,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("due_cleanup_now_button")
                    ) {
                        Text(stringResource(R.string.due_cleanup_banner_action))
                    }
                }
            }

            if (screenshots.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .liquidGlassSurface(shape = RoundedCornerShape(30.dp))
                            .padding(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.screenshots_empty_title),
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.screenshots_empty_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (!mediaGranted) {
                            Spacer(modifier = Modifier.height(18.dp))
                            Button(
                                onClick = onRequestMedia,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = glass.highlightChipStart,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(stringResource(R.string.perm_grant))
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = bottomContentPadding + 24.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    grouped.forEach { (header, groupItems) ->
                        val isCollapsed = collapsedGroups[header.dayStartMs] == true
                        item(
                            key = "header_${header.dayStartMs}",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            val title = when (header.key) {
                                DateGroupKey.TODAY -> stringResource(R.string.group_today)
                                DateGroupKey.YESTERDAY -> stringResource(R.string.group_yesterday)
                                DateGroupKey.OLDER -> header.formattedDate
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .combinedClickable(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            collapsedGroups[header.dayStartMs] = !isCollapsed
                                        }
                                    )
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$title (${groupItems.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (isCollapsed) Icons.Rounded.KeyboardArrowDown
                                    else Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!isCollapsed) {
                            items(groupItems, key = { it.mediaStoreId }) { item ->
                                val selected = selectedIds[item.mediaStoreId] == true
                                ScreenshotGridCell(
                                    item = item,
                                    selected = selected,
                                    nowMs = nowMs,
                                    onClick = {
                                        if (inSelectionMode) {
                                            selectedIds[item.mediaStoreId] = !selected
                                        } else {
                                            val idx = screenshots.indexOfFirst { it.mediaStoreId == item.mediaStoreId }
                                            if (idx >= 0) {
                                                viewerStartIndex = idx
                                            }
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedIds[item.mediaStoreId] = !selected
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    viewerStartIndex?.let { startIndex ->
        FullScreenScreenshotViewer(
            items = screenshots,
            initialIndex = startIndex,
            nowMs = nowMs,
            onDismiss = { viewerStartIndex = null },
            onEnsureOcr = onEnsureOcr,
            onSetTimer = { entity -> showTimerPickerFor = listOf(entity) },
            onCancelTimer = { entity -> onCancelTimer(listOf(entity)) },
            onShare = { entity -> shareScreenshots(context, listOf(entity)) },
            onDeleteNow = { entity ->
                onDeleteNow(listOf(entity))
                if (screenshots.size <= 1) viewerStartIndex = null
            }
        )
    }

    showTimerPickerFor?.let { targets ->
        DurationPickerDialog(
            initialMinutes = defaultDurationMinutes,
            onDismiss = { showTimerPickerFor = null },
            onConfirm = { minutes ->
                onSetTimer(targets, minutes)
                selectedIds.clear()
                showTimerPickerFor = null
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ScreenshotGridCell(
    item: ScreenshotEntity,
    selected: Boolean,
    nowMs: Long,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val glass = LocalSnapwispGlass.current
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = Modifier
            .aspectRatio(0.68f)
            .clip(shape)
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) glass.highlightChipStart else glass.cardBorderMid,
                shape = shape
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        AsyncImage(
            model = item.uri,
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Bottom gradient scrim for crisp badge legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC090B1A)))
                )
        )

        val showTimerBadge = (item.status == ScreenshotStatus.SCHEDULED && item.deleteAt != null) ||
            item.status == ScreenshotStatus.PENDING_SYSTEM_DELETE
        if (showTimerBadge) {
            val badge = when {
                item.status == ScreenshotStatus.PENDING_SYSTEM_DELETE -> stringResource(R.string.due_cleanup_badge)
                item.deleteAt != null -> DurationFormatter.formatCountdown(item.deleteAt, nowMs)
                else -> stringResource(R.string.due_cleanup_badge)
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ElectricIndigo.copy(alpha = 0.9f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }

        if (selected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Selected",
                tint = SoftLavender,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .background(Color(0xAA090B1A), CircleShape)
            )
        }
    }
}

@Composable
private fun FullScreenScreenshotViewer(
    items: List<ScreenshotEntity>,
    initialIndex: Int,
    nowMs: Long,
    onDismiss: () -> Unit,
    onEnsureOcr: (ScreenshotEntity) -> Unit,
    onSetTimer: (ScreenshotEntity) -> Unit,
    onCancelTimer: (ScreenshotEntity) -> Unit,
    onShare: (ScreenshotEntity) -> Unit,
    onDeleteNow: (ScreenshotEntity) -> Unit
) {
    if (items.isEmpty()) {
        onDismiss()
        return
    }
    val safeStart = initialIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeStart, pageCount = { items.size })
    val current = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]

    LaunchedEffect(current.mediaStoreId) {
        onEnsureOcr(current)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF5060814))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val pageItem = items[page]
                AsyncImage(
                    model = pageItem.uri,
                    contentDescription = pageItem.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 160.dp, top = 56.dp)
                )
            }

            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Close",
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = current.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val statusLine = when {
                        current.status == ScreenshotStatus.PENDING_SYSTEM_DELETE ->
                            stringResource(R.string.due_cleanup_badge)
                        current.status == ScreenshotStatus.SCHEDULED && current.deleteAt != null ->
                            DurationFormatter.formatCountdown(current.deleteAt, nowMs)
                        else -> stringResource(R.string.status_kept)
                    }
                    Text(
                        text = statusLine,
                        style = MaterialTheme.typography.labelMedium,
                        color = SoftLavender
                    )
                }
            }

            // Bottom glass control & OCR sheet
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(14.dp)
                    .liquidGlassSurface(shape = RoundedCornerShape(26.dp), elevatedModal = true)
                    .padding(14.dp)
            ) {
                if (current.ocrText.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.viewer_ocr_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftLavender
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = current.ocrText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassChip(
                        label = stringResource(R.string.action_set_timer),
                        selected = true,
                        leadingIcon = Icons.Rounded.Schedule,
                        onClick = { onSetTimer(current) },
                        modifier = Modifier.weight(1f)
                    )
                    if (current.status == ScreenshotStatus.SCHEDULED ||
                        current.status == ScreenshotStatus.PENDING_SYSTEM_DELETE
                    ) {
                        LiquidGlassChip(
                            label = stringResource(R.string.action_cancel_timer),
                            selected = false,
                            leadingIcon = Icons.Rounded.BookmarkAdded,
                            onClick = { onCancelTimer(current) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        LiquidGlassChip(
                            label = stringResource(R.string.action_share),
                            selected = false,
                            leadingIcon = Icons.Rounded.Share,
                            onClick = { onShare(current) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    IconButton(
                        onClick = { onDeleteNow(current) },
                        modifier = Modifier
                            .liquidGlassSurface(shape = CircleShape)
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteForever,
                            contentDescription = stringResource(R.string.action_delete_now),
                            tint = Color(0xFFFB7185)
                        )
                    }
                }
            }
        }
    }
}

private fun shareScreenshots(context: Context, items: List<ScreenshotEntity>) {
    val uris = ArrayList(items.mapNotNull { runCatching { Uri.parse(it.uri) }.getOrNull() })
    if (uris.isEmpty()) return
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, uris.first())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.action_share)))
    }
}
