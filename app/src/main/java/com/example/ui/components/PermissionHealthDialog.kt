package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.ui.theme.LocalSnapwispGlass
import com.example.ui.theme.liquidGlassSurface
import com.example.util.PermissionHealthState

@Composable
fun PermissionHealthDialog(
    health: PermissionHealthState,
    onRequestMedia: () -> Unit,
    onRequestManageMedia: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestBattery: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = RoundedCornerShape(30.dp),
                    borderWidth = 1.2.dp,
                    elevatedModal = true
                )
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.card_health_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            PermissionHealthRow(
                icon = Icons.Rounded.PhotoLibrary,
                title = stringResource(R.string.perm_media_title),
                description = stringResource(R.string.perm_media_desc),
                granted = health.mediaAccessGranted,
                onFix = onRequestMedia
            )

            val showRestrictedHint = !health.overlayGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            PermissionHealthRow(
                icon = Icons.Rounded.Layers,
                title = stringResource(R.string.perm_overlay_title),
                description = if (showRestrictedHint) {
                    stringResource(R.string.perm_overlay_restricted_desc)
                } else {
                    stringResource(R.string.perm_overlay_desc)
                },
                granted = health.overlayGranted,
                onFix = onRequestOverlay,
                secondaryActionLabel = if (showRestrictedHint) stringResource(R.string.perm_app_info) else null,
                onSecondaryAction = if (showRestrictedHint) onOpenAppInfo else null
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionHealthRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = stringResource(R.string.perm_notifications_title),
                    description = stringResource(R.string.perm_notifications_desc),
                    granted = health.notificationsGranted,
                    onFix = onRequestNotifications
                )
            }

            PermissionHealthRow(
                icon = Icons.Rounded.BatteryChargingFull,
                title = stringResource(R.string.perm_battery_title),
                description = stringResource(R.string.perm_battery_desc),
                granted = health.batteryExempted,
                onFix = onRequestBattery
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PermissionHealthRow(
                    icon = Icons.Rounded.Alarm,
                    title = stringResource(R.string.perm_exact_alarm_title),
                    description = stringResource(R.string.perm_exact_alarm_desc),
                    granted = health.exactAlarmGranted,
                    onFix = onRequestExactAlarm
                )
            }

            val showManageRestrictedHint = !health.manageMediaGranted &&
                health.canRequestManageMedia &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            PermissionHealthRow(
                icon = Icons.Rounded.DeleteSweep,
                title = if (health.manageMediaGranted) {
                    stringResource(R.string.silent_delete_status_on)
                } else {
                    stringResource(R.string.silent_delete_status_off)
                },
                description = when {
                    health.manageMediaGranted -> stringResource(R.string.silent_delete_on_desc)
                    showManageRestrictedHint -> stringResource(R.string.perm_manage_media_restricted_desc)
                    health.canRequestManageMedia -> stringResource(R.string.silent_delete_off_desc)
                    else -> stringResource(R.string.silent_delete_legacy_desc)
                },
                granted = health.manageMediaGranted,
                canFix = !health.manageMediaGranted && health.canRequestManageMedia,
                onFix = onRequestManageMedia,
                secondaryActionLabel = if (showManageRestrictedHint) stringResource(R.string.perm_app_info) else null,
                onSecondaryAction = if (showManageRestrictedHint) onOpenAppInfo else null,
                testTag = "health_row_silent_delete"
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(stringResource(R.string.perm_continue))
                }
            }
        }
    }
}

@Composable
private fun PermissionHealthRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    onFix: () -> Unit,
    canFix: Boolean = !granted,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    testTag: String? = null
) {
    val glass = LocalSnapwispGlass.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .liquidGlassSurface(shape = RoundedCornerShape(20.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) glass.statusGood else glass.statusWarn,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (granted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = stringResource(R.string.health_ok),
                    tint = glass.statusGood,
                    modifier = Modifier.size(22.dp)
                )
            } else if (canFix) {
                Button(
                    onClick = onFix,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = glass.highlightChipStart,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.health_fix))
                }
            } else {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = stringResource(R.string.silent_delete_status_off),
                    tint = glass.statusWarn,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        if (!granted && secondaryActionLabel != null && onSecondaryAction != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onSecondaryAction,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(secondaryActionLabel)
                }
            }
        }
    }
}
