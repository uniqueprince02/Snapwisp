package com.example.ui.screens.settings

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppLanguage
import com.example.data.local.AutoDismissBehavior
import com.example.data.local.SnapwispPreferences
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.LocalSnapwispGlass
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.liquidGlassSurface

@Composable
fun SettingsScreen(
    prefs: SnapwispPreferences,
    onBack: () -> Unit,
    onOpenPermissions: () -> Unit,
    onWatchWalkthrough: () -> Unit,
    onOpenPro: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleDelay4Sec: (Boolean) -> Unit,
    onSelectAutoDismiss: (AutoDismissBehavior) -> Unit
) {
    val context = LocalContext.current
    val glass = LocalSnapwispGlass.current
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall
                )
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Pro stub card
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_pro_card")
                            .liquidGlassSurface(shape = RoundedCornerShape(24.dp), highlightAccent = true)
                            .clickable(onClick = onOpenPro)
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_pro),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(R.string.settings_pro_badge),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                    }
                }

                // Permission Health + Walkthrough
                item {
                    SettingsActionRow(
                        icon = Icons.Rounded.HealthAndSafety,
                        title = stringResource(R.string.settings_permissions),
                        onClick = onOpenPermissions,
                        testTag = "settings_permissions_row"
                    )
                }

                item {
                    SettingsActionRow(
                        icon = Icons.Rounded.PlayCircleOutline,
                        title = stringResource(R.string.settings_walkthrough),
                        onClick = onWatchWalkthrough,
                        testTag = "settings_walkthrough_row"
                    )
                }

                // Delay popup 4 seconds toggle
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(shape = RoundedCornerShape(22.dp))
                            .clickable { onToggleDelay4Sec(!prefs.delayPopup4Sec) }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_delay_popup),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = stringResource(R.string.settings_delay_popup_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.delayPopup4Sec,
                            onCheckedChange = onToggleDelay4Sec,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = glass.highlightChipStart
                            ),
                            modifier = Modifier.testTag("settings_delay_switch")
                        )
                    }
                }

                // Auto-dismiss behavior
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(shape = RoundedCornerShape(22.dp))
                            .padding(16.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_auto_dismiss),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LiquidGlassChip(
                                label = stringResource(R.string.auto_dismiss_keep),
                                selected = prefs.autoDismissBehavior == AutoDismissBehavior.KEEP,
                                onClick = { onSelectAutoDismiss(AutoDismissBehavior.KEEP) },
                                modifier = Modifier.weight(1f)
                            )
                            LiquidGlassChip(
                                label = stringResource(R.string.auto_dismiss_default),
                                selected = prefs.autoDismissBehavior == AutoDismissBehavior.APPLY_DEFAULT,
                                onClick = { onSelectAutoDismiss(AutoDismissBehavior.APPLY_DEFAULT) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Language selector
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(shape = RoundedCornerShape(22.dp))
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.settings_language),
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                LiquidGlassChip(
                                    label = lang.nativeLabel,
                                    selected = prefs.language == lang,
                                    onClick = { onSelectLanguage(lang) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "lang_chip_${lang.tag}"
                                )
                            }
                        }
                    }
                }

                // Appearance / Theme selector
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(shape = RoundedCornerShape(22.dp))
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.settings_theme),
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LiquidGlassChip(
                                label = stringResource(R.string.theme_dark),
                                selected = prefs.themeMode == ThemeMode.DARK,
                                onClick = { onSelectTheme(ThemeMode.DARK) },
                                modifier = Modifier.weight(1f),
                                testTag = "theme_chip_dark"
                            )
                            LiquidGlassChip(
                                label = stringResource(R.string.theme_light),
                                selected = prefs.themeMode == ThemeMode.LIGHT,
                                onClick = { onSelectTheme(ThemeMode.LIGHT) },
                                modifier = Modifier.weight(1f),
                                testTag = "theme_chip_light"
                            )
                        }
                    }
                }

                // Privacy disclaimer
                item {
                    SettingsActionRow(
                        icon = Icons.Rounded.Lock,
                        title = stringResource(R.string.settings_privacy),
                        onClick = { showPrivacyDialog = true },
                        testTag = "settings_privacy_row"
                    )
                }

                // About
                item {
                    SettingsActionRow(
                        icon = Icons.Rounded.Info,
                        title = stringResource(R.string.settings_about),
                        onClick = { showAboutDialog = true },
                        testTag = "settings_about_row"
                    )
                }

                // Contact developer email
                item {
                    SettingsActionRow(
                        icon = Icons.Rounded.Email,
                        title = stringResource(R.string.settings_contact),
                        onClick = {
                            val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:support@snapwisp.app")
                                putExtra(Intent.EXTRA_SUBJECT, "Snapwisp Feedback (v1.0.0)")
                            }
                            runCatching { context.startActivity(mailIntent) }
                        },
                        testTag = "settings_contact_row"
                    )
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text(stringResource(R.string.settings_privacy)) },
            text = { Text(stringResource(R.string.privacy_body)) },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text(stringResource(R.string.perm_continue))
                }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text(stringResource(R.string.settings_about)) },
            text = { Text(stringResource(R.string.about_body)) },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text(stringResource(R.string.perm_continue))
                }
            }
        )
    }
}

@Composable
fun ProStubScreen(onBack: () -> Unit) {
    val glass = LocalSnapwispGlass.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .liquidGlassSurface(shape = RoundedCornerShape(32.dp), highlightAccent = true)
                .padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.pro_title),
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.pro_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(
                    containerColor = glass.highlightChipStart,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(stringResource(R.string.pro_cta))
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .liquidGlassSurface(shape = RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
