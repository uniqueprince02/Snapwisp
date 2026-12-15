package com.example.ui.screens.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SnapwispPreferences
import com.example.data.local.StatsEntity
import com.example.domain.scheduler.DurationFormatter
import com.example.ui.components.DurationPickerDialog
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.LocalSnapwispGlass
import com.example.ui.theme.liquidGlassSurface
import com.example.util.PermissionHealthState

private enum class EditingDurationTarget {
    DEFAULT,
    CHIP_1,
    CHIP_2
}

@Composable
fun HomeScreen(
    prefs: SnapwispPreferences,
    scheduledCount: Int,
    stats: StatsEntity,
    health: PermissionHealthState,
    onToggleService: (Boolean) -> Unit,
    onUpdateDefaultDuration: (Long) -> Unit,
    onUpdateChip1: (Long) -> Unit,
    onUpdateChip2: (Long) -> Unit,
    onOpenScheduled: () -> Unit,
    onOpenPermissions: () -> Unit,
    onRequestManageMedia: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onOpenSettings: () -> Unit,
    bottomContentPadding: androidx.compose.ui.unit.Dp
) {
    val glass = LocalSnapwispGlass.current
    val haptic = LocalHapticFeedback.current
    var editingTarget by remember { mutableStateOf<EditingDurationTarget?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = bottomContentPadding + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_wisp_logo),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.home_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenSettings()
                        },
                        modifier = Modifier
                            .liquidGlassSurface(shape = CircleShape)
                            .minimumInteractiveComponentSize()
                            .testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.nav_settings),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Banner: Enable silent cleanup (when MANAGE_MEDIA is missing on Android 12+)
            if (health.canRequestManageMedia && !health.manageMediaGranted) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("banner_enable_silent_cleanup")
                            .liquidGlassSurface(
                                shape = RoundedCornerShape(26.dp),
                                highlightAccent = true
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRequestManageMedia()
                            }
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(glass.statusWarn.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = null,
                                    tint = glass.statusWarn
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.banner_silent_cleanup_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(
                                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                            R.string.perm_manage_media_restricted_desc
                                        } else {
                                            R.string.banner_silent_cleanup_desc
                                        }
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onRequestManageMedia()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = glass.highlightChipStart,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("banner_enable_silent_cleanup_button")
                            ) {
                                Text(stringResource(R.string.banner_silent_cleanup_cta))
                            }
                        }
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                androidx.compose.material3.TextButton(
                                    onClick = onOpenAppInfo,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(stringResource(R.string.perm_app_info))
                                }
                            }
                        }
                    }
                }
            }

            // Snapwisp Service toggle card
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(28.dp),
                            highlightAccent = prefs.serviceEnabled
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (!health.mediaAccessGranted || !health.overlayGranted) {
                                onOpenPermissions()
                            } else {
                                onToggleService(!prefs.serviceEnabled)
                            }
                        }
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                if (prefs.serviceEnabled) glass.highlightChipStart.copy(alpha = 0.25f)
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = if (prefs.serviceEnabled) glass.statusGood else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.service_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val statusText = when {
                            prefs.serviceEnabled -> stringResource(R.string.service_running)
                            !health.mediaAccessGranted || !health.overlayGranted ->
                                stringResource(R.string.service_permission_needed)
                            else -> stringResource(R.string.service_stopped)
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.serviceEnabled,
                        onCheckedChange = { wantEnable ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (wantEnable && (!health.mediaAccessGranted || !health.overlayGranted)) {
                                onOpenPermissions()
                            } else {
                                onToggleService(wantEnable)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = glass.highlightChipStart
                        ),
                        modifier = Modifier.testTag("home_service_switch")
                    )
                }
            }

            // Card: Screenshot Deletion Time
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_deletion_time")
                        .liquidGlassSurface(shape = RoundedCornerShape(26.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            editingTarget = EditingDurationTarget.DEFAULT
                        }
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.card_deletion_time_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.card_deletion_time_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    LiquidGlassChip(
                        label = DurationFormatter.formatDurationMinutes(prefs.defaultDurationMinutes),
                        selected = true,
                        onClick = { editingTarget = EditingDurationTarget.DEFAULT },
                        testTag = "chip_default_duration"
                    )
                }
            }

            // Card: Extra Time Chips
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(shape = RoundedCornerShape(26.dp))
                        .padding(18.dp)
                ) {
                    Text(
                        text = stringResource(R.string.card_extra_chips_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.card_extra_chips_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LiquidGlassChip(
                            label = DurationFormatter.formatDurationMinutes(prefs.extraChip1Minutes),
                            selected = false,
                            leadingIcon = Icons.Rounded.Schedule,
                            onClick = { editingTarget = EditingDurationTarget.CHIP_1 },
                            modifier = Modifier.weight(1f),
                            testTag = "chip_extra_1"
                        )
                        LiquidGlassChip(
                            label = DurationFormatter.formatDurationMinutes(prefs.extraChip2Minutes),
                            selected = false,
                            leadingIcon = Icons.Rounded.Schedule,
                            onClick = { editingTarget = EditingDurationTarget.CHIP_2 },
                            modifier = Modifier.weight(1f),
                            testTag = "chip_extra_2"
                        )
                    }
                }
            }

            // Card: Scheduled Screenshots
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_scheduled_screenshots")
                        .liquidGlassSurface(shape = RoundedCornerShape(26.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenScheduled()
                        }
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoDelete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.card_scheduled_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val countDesc = if (scheduledCount == 0) {
                            stringResource(R.string.card_scheduled_empty)
                        } else {
                            pluralStringResource(
                                R.plurals.scheduled_count_fallback,
                                scheduledCount,
                                scheduledCount
                            )
                        }
                        Text(
                            text = countDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = scheduledCount.toString(),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Stats card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_stats")
                        .liquidGlassSurface(shape = RoundedCornerShape(26.dp))
                        .padding(18.dp)
                ) {
                    Text(
                        text = stringResource(R.string.card_stats_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val freedMb = DurationFormatter.formatMegabytes(stats.totalFreedBytes)
                    Text(
                        text = stringResource(
                            R.string.card_stats_summary,
                            stats.totalDeletedCount,
                            freedMb
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Permission health checker card
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_permission_health")
                        .liquidGlassSurface(shape = RoundedCornerShape(26.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenPermissions()
                        }
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HealthAndSafety,
                        contentDescription = null,
                        tint = if (health.allCoreGranted) glass.statusGood else glass.statusWarn,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.card_health_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (health.allCoreGranted && health.manageMediaGranted) {
                                stringResource(R.string.health_all_ready)
                            } else if (health.allCoreGranted) {
                                stringResource(R.string.silent_delete_status_off)
                            } else {
                                stringResource(R.string.health_issues_count, health.coreIssueCount)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (health.manageMediaGranted) {
                                stringResource(R.string.silent_delete_status_on)
                            } else {
                                stringResource(R.string.silent_delete_status_off)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (health.manageMediaGranted) glass.statusGood else glass.statusWarn
                        )
                    }
                    Icon(
                        imageVector = if (health.allCoreGranted && health.manageMediaGranted) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.WarningAmber
                        },
                        contentDescription = null,
                        tint = if (health.allCoreGranted && health.manageMediaGranted) {
                            glass.statusGood
                        } else {
                            glass.statusWarn
                        }
                    )
                }
            }
        }
    }

    editingTarget?.let { target ->
        val initialMinutes = when (target) {
            EditingDurationTarget.DEFAULT -> prefs.defaultDurationMinutes
            EditingDurationTarget.CHIP_1 -> prefs.extraChip1Minutes
            EditingDurationTarget.CHIP_2 -> prefs.extraChip2Minutes
        }
        DurationPickerDialog(
            initialMinutes = initialMinutes,
            onDismiss = { editingTarget = null },
            onConfirm = { newMinutes ->
                when (target) {
                    EditingDurationTarget.DEFAULT -> onUpdateDefaultDuration(newMinutes)
                    EditingDurationTarget.CHIP_1 -> onUpdateChip1(newMinutes)
                    EditingDurationTarget.CHIP_2 -> onUpdateChip2(newMinutes)
                }
                editingTarget = null
            }
        )
    }
}
