package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.LocalSnapwispGlass
import com.example.ui.theme.liquidGlassSurface

enum class DurationUnit(val multiplierMinutes: Long) {
    MINUTES(1L),
    HOURS(60L),
    DAYS(1440L)
}

@Composable
fun DurationPickerDialog(
    initialMinutes: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val glass = LocalSnapwispGlass.current
    val haptic = LocalHapticFeedback.current

    val initialPair = remember(initialMinutes) {
        when {
            initialMinutes % 1440L == 0L -> DurationUnit.DAYS to (initialMinutes / 1440L).toInt().coerceAtLeast(1)
            initialMinutes % 60L == 0L -> DurationUnit.HOURS to (initialMinutes / 60L).toInt().coerceAtLeast(1)
            else -> DurationUnit.MINUTES to initialMinutes.toInt().coerceAtLeast(1)
        }
    }

    var unit by remember { mutableStateOf(initialPair.first) }
    var value by remember { mutableIntStateOf(initialPair.second) }

    val maxVal = when (unit) {
        DurationUnit.MINUTES -> 180
        DurationUnit.HOURS -> 72
        DurationUnit.DAYS -> 90
    }

    val presets = when (unit) {
        DurationUnit.MINUTES -> listOf(5, 10, 30, 45)
        DurationUnit.HOURS -> listOf(1, 3, 6, 12)
        DurationUnit.DAYS -> listOf(1, 3, 7, 14)
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = RoundedCornerShape(30.dp),
                    borderWidth = 1.2.dp,
                    elevatedModal = true
                )
                .padding(22.dp)
        ) {
            Text(
                text = stringResource(R.string.picker_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Unit selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DurationUnit.entries.forEach { item ->
                    val label = when (item) {
                        DurationUnit.MINUTES -> stringResource(R.string.picker_minutes)
                        DurationUnit.HOURS -> stringResource(R.string.picker_hours)
                        DurationUnit.DAYS -> stringResource(R.string.picker_days)
                    }
                    LiquidGlassChip(
                        label = label,
                        selected = unit == item,
                        onClick = {
                            unit = item
                            value = value.coerceIn(1, when (item) {
                                DurationUnit.MINUTES -> 180
                                DurationUnit.HOURS -> 72
                                DurationUnit.DAYS -> 90
                            })
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "picker_unit_${item.name.lowercase()}"
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Stepper value display
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (value > 1) value--
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("picker_decrement")
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease")
                }

                Spacer(modifier = Modifier.width(24.dp))

                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.width(24.dp))

                FilledTonalIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (value < maxVal) value++
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("picker_increment")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Quick preset pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { preset ->
                    LiquidGlassChip(
                        label = preset.toString(),
                        selected = value == preset,
                        onClick = { value = preset },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(stringResource(R.string.picker_cancel))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onConfirm(value.toLong() * unit.multiplierMinutes)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = glass.highlightChipStart,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("picker_apply")
                ) {
                    Text(stringResource(R.string.picker_save))
                }
            }
        }
    }
}
