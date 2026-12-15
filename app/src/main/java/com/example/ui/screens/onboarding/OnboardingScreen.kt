package com.example.ui.screens.onboarding

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LiquidGlassBackground
import com.example.ui.theme.LocalSnapwispGlass
import com.example.ui.theme.liquidGlassSurface
import com.example.util.PermissionHealthState
import kotlinx.coroutines.launch

private data class IntroSlide(
    val imageRes: Int,
    val titleRes: Int,
    val bodyRes: Int
)

private data class GuidedPermissionStep(
    val key: String,
    val icon: ImageVector,
    val titleRes: Int,
    val descRes: Int,
    val isGranted: Boolean,
    val onGrant: () -> Unit
)

@Composable
fun OnboardingScreen(
    health: PermissionHealthState,
    walkthroughOnly: Boolean,
    onRequestMedia: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestBattery: () -> Unit,
    onRequestExactAlarm: () -> Unit,
    onRequestManageMedia: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onComplete: () -> Unit
) {
    val glass = LocalSnapwispGlass.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val slides = remember {
        listOf(
            IntroSlide(R.drawable.img_onboarding_detect, R.string.onboarding_1_title, R.string.onboarding_1_body),
            IntroSlide(R.drawable.img_onboarding_timer, R.string.onboarding_2_title, R.string.onboarding_2_body),
            IntroSlide(R.drawable.img_onboarding_privacy, R.string.onboarding_3_title, R.string.onboarding_3_body)
        )
    }

    val permissionSteps = buildList {
        add(GuidedPermissionStep("media", Icons.Rounded.PhotoLibrary, R.string.perm_media_title, R.string.perm_media_desc, health.mediaAccessGranted, onRequestMedia))
        add(GuidedPermissionStep("overlay", Icons.Rounded.Layers, R.string.perm_overlay_title, R.string.perm_overlay_desc, health.overlayGranted, onRequestOverlay))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(GuidedPermissionStep("notif", Icons.Rounded.NotificationsActive, R.string.perm_notifications_title, R.string.perm_notifications_desc, health.notificationsGranted, onRequestNotifications))
        }
        add(GuidedPermissionStep("battery", Icons.Rounded.BatteryChargingFull, R.string.perm_battery_title, R.string.perm_battery_desc, health.batteryExempted, onRequestBattery))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(GuidedPermissionStep("alarm", Icons.Rounded.Alarm, R.string.perm_exact_alarm_title, R.string.perm_exact_alarm_desc, health.exactAlarmGranted, onRequestExactAlarm))
            add(GuidedPermissionStep("manage_media", Icons.Rounded.DeleteSweep, R.string.perm_manage_media_title, R.string.perm_manage_media_desc, health.manageMediaGranted, onRequestManageMedia))
        }
    }

    var inPermissionFlow by remember { mutableStateOf(false) }
    var permIndex by remember { mutableIntStateOf(0) }
    val pagerState = rememberPagerState(pageCount = { slides.size })

    LiquidGlassBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_wisp_logo),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onComplete()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("onboarding_skip_button")
                    ) {
                        Text(stringResource(R.string.onboarding_skip))
                    }
                }

                if (!inPermissionFlow) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) { page ->
                        val slide = slides[page]
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(280.dp)
                                    .liquidGlassSurface(shape = RoundedCornerShape(32.dp))
                                    .padding(10.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = slide.imageRes),
                                    contentDescription = stringResource(slide.titleRes),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(24.dp))
                                )
                            }

                            Spacer(modifier = Modifier.height(28.dp))

                            Text(
                                text = stringResource(slide.titleRes),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(slide.bodyRes),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Page dots
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 16.dp)
                    ) {
                        repeat(slides.size) { index ->
                            val active = pagerState.currentPage == index
                            Box(
                                modifier = Modifier
                                    .height(8.dp)
                                    .width(if (active) 26.dp else 8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) glass.highlightChipStart
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                    )
                            )
                        }
                    }

                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (pagerState.currentPage < slides.lastIndex) {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            } else if (walkthroughOnly) {
                                onComplete()
                            } else {
                                inPermissionFlow = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = glass.highlightChipStart,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("onboarding_next_button")
                    ) {
                        val label = when {
                            pagerState.currentPage < slides.lastIndex -> stringResource(R.string.onboarding_next)
                            walkthroughOnly -> stringResource(R.string.perm_finish)
                            else -> stringResource(R.string.onboarding_get_started)
                        }
                        Text(label, style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    val step = permissionSteps[permIndex.coerceIn(0, permissionSteps.lastIndex)]

                    AnimatedContent(
                        targetState = step,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        label = "guided_perm_step"
                    ) { current ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "${permIndex + 1} / ${permissionSteps.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            Box(
                                modifier = Modifier
                                    .size(110.dp)
                                    .liquidGlassSurface(
                                        shape = CircleShape,
                                        highlightAccent = true
                                    )
                                    .border(
                                        1.dp,
                                        Brush.linearGradient(listOf(glass.cardBorderStart, glass.cardBorderEnd)),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = current.icon,
                                    contentDescription = stringResource(current.titleRes),
                                    tint = if (current.isGranted) glass.statusGood else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(28.dp))

                            Text(
                                text = stringResource(current.titleRes),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(current.descRes),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            if ((current.key == "overlay" || current.key == "manage_media") &&
                                !current.isGranted &&
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                            ) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = stringResource(
                                        if (current.key == "overlay") R.string.perm_overlay_restricted_desc
                                        else R.string.perm_manage_media_restricted_desc
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                TextButton(
                                    onClick = onOpenAppInfo,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(stringResource(R.string.perm_app_info))
                                }
                            }

                            if (current.isGranted) {
                                Spacer(modifier = Modifier.height(18.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = glass.statusGood
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.health_ok),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = glass.statusGood
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TextButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (permIndex < permissionSteps.lastIndex) {
                                    permIndex++
                                } else {
                                    onComplete()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("perm_step_skip")
                        ) {
                            Text(stringResource(R.string.perm_skip))
                        }

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (!step.isGranted) {
                                    step.onGrant()
                                } else if (permIndex < permissionSteps.lastIndex) {
                                    permIndex++
                                } else {
                                    onComplete()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = glass.highlightChipStart,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(52.dp)
                                .testTag("perm_step_primary")
                        ) {
                            val label = when {
                                !step.isGranted && step.key == "manage_media" ->
                                    stringResource(R.string.banner_silent_cleanup_title)
                                !step.isGranted -> stringResource(R.string.perm_grant)
                                permIndex < permissionSteps.lastIndex -> stringResource(R.string.perm_continue)
                                else -> stringResource(R.string.perm_finish)
                            }
                            Text(label, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
}
