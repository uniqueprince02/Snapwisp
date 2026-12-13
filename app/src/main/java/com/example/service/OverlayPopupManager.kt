package com.example.service

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.R
import com.example.data.local.AutoDismissBehavior
import com.example.data.local.PreferencesRepository
import com.example.data.local.ScreenshotEntity
import com.example.data.local.SnapwispPreferences
import com.example.domain.scheduler.DeletionScheduler
import com.example.domain.scheduler.DurationFormatter
import com.example.ui.components.PaperShredderAnimation
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.IndigoBright
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.LiquidGlassChip
import com.example.ui.theme.SnapwispTheme
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OverlayPopupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: PreferencesRepository,
    private val deletionScheduler: DeletionScheduler
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val windowManager: WindowManager by lazy {
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    private var currentOverlayView: ComposeView? = null
    private var currentLifecycleOwner: OverlayLifecycleOwner? = null
    private var dismissJob: Job? = null

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun showForScreenshot(entity: ScreenshotEntity) {
        if (!canDrawOverlays()) return

        scope.launch {
            val prefs = preferencesRepository.getSnapshot()
            val thumbnail = withContext(Dispatchers.IO) { decodeThumbnail(entity.uri) }
            dismissImmediate()

            val lifecycleOwner = OverlayLifecycleOwner().apply {
                onCreate()
                onStart()
                onResume()
            }
            currentLifecycleOwner = lifecycleOwner

            val composeView = ComposeView(context).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setViewTreeLifecycleOwner(lifecycleOwner)
                setViewTreeViewModelStoreOwner(lifecycleOwner)
                setViewTreeSavedStateRegistryOwner(lifecycleOwner)
                setContent {
                    SnapwispTheme(themeMode = ThemeMode.DARK) {
                        OverlayPopupCard(
                            entity = entity,
                            thumbnail = thumbnail,
                            prefs = prefs,
                            onSelectTimer = { minutes ->
                                scope.launch {
                                    deletionScheduler.scheduleDeletion(entity, minutes)
                                }
                            },
                            onShredAnimationComplete = {
                                dismissImmediate()
                            },
                            onKeep = {
                                scope.launch {
                                    deletionScheduler.markKeep(entity)
                                    dismissImmediate()
                                }
                            },
                            onShareAndKeep = {
                                scope.launch {
                                    deletionScheduler.markKeep(entity)
                                    launchShareSheet(entity.uri)
                                    dismissImmediate()
                                }
                            },
                            onShareAndDelete1Hour = {
                                scope.launch {
                                    deletionScheduler.scheduleDeletion(entity, 60L)
                                    launchShareSheet(entity.uri)
                                    dismissImmediate()
                                }
                            },
                            onAutoDismiss = {
                                scope.launch {
                                    when (prefs.autoDismissBehavior) {
                                        AutoDismissBehavior.KEEP -> deletionScheduler.markKeep(entity)
                                        AutoDismissBehavior.APPLY_DEFAULT ->
                                            deletionScheduler.scheduleDeletion(entity, prefs.defaultDurationMinutes)
                                    }
                                    dismissImmediate()
                                }
                            },
                            onDismissClick = {
                                scope.launch {
                                    deletionScheduler.markKeep(entity)
                                    dismissImmediate()
                                }
                            }
                        )
                    }
                }
            }

            val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                y = 32
            }

            runCatching {
                windowManager.addView(composeView, params)
                currentOverlayView = composeView
            }.onFailure {
                lifecycleOwner.onDestroy()
                currentLifecycleOwner = null
            }
        }
    }

    fun dismissImmediate() {
        dismissJob?.cancel()
        currentOverlayView?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
        }
        currentOverlayView = null
        currentLifecycleOwner?.onDestroy()
        currentLifecycleOwner = null
    }

    private fun launchShareSheet(uriString: String) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, context.getString(R.string.action_share)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    private fun decodeThumbnail(uriString: String): Bitmap? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val targetMax = 240
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > targetMax || (bounds.outHeight / sampleSize) > targetMax) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            }
        }.getOrNull()
    }

    private class OverlayLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
        private val lifecycleRegistry = LifecycleRegistry(this)
        private val store = ViewModelStore()
        private val savedStateController = SavedStateRegistryController.create(this)

        override val lifecycle: Lifecycle get() = lifecycleRegistry
        override val viewModelStore: ViewModelStore get() = store
        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateController.savedStateRegistry

        fun onCreate() {
            savedStateController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        }

        fun onStart() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }

        fun onResume() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun onDestroy() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            store.clear()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverlayPopupCard(
    entity: ScreenshotEntity,
    thumbnail: Bitmap?,
    prefs: SnapwispPreferences,
    onSelectTimer: (Long) -> Unit,
    onShredAnimationComplete: () -> Unit,
    onKeep: () -> Unit,
    onShareAndKeep: () -> Unit,
    onShareAndDelete1Hour: () -> Unit,
    onAutoDismiss: () -> Unit,
    onDismissClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var visible by remember { mutableStateOf(false) }
    var collapsed by remember { mutableStateOf(false) }
    var shredding by remember { mutableStateOf(false) }
    var timerProgress by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(Unit) {
        visible = true
    }

    // 8-second auto-dismiss countdown when user hasn't picked an action
    LaunchedEffect(shredding, collapsed) {
        if (shredding) return@LaunchedEffect
        val totalMs = 8_000L
        val stepMs = 50L
        var elapsed = 0L
        while (elapsed < totalMs) {
            delay(stepMs)
            elapsed += stepMs
            timerProgress = (1f - elapsed.toFloat() / totalMs).coerceIn(0f, 1f)
        }
        onAutoDismiss()
    }

    val cardShape = RoundedCornerShape(30.dp)
    val glassCardBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xEB151838),
            Color(0xEE0D1026),
            Color(0xEB1B1845)
        )
    )
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            LavenderGlow.copy(alpha = 0.65f),
            Color.White.copy(alpha = 0.14f),
            ElectricIndigo.copy(alpha = 0.72f)
        )
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .shadow(24.dp, cardShape, ambientColor = ElectricIndigo, spotColor = SoftLavender)
                    .clip(cardShape)
                    .background(glassCardBrush, cardShape)
                    .border(1.2.dp, rimBrush, cardShape)
                    .padding(18.dp)
            ) {
                // Subtle 8s auto-dismiss indicator line
                if (!shredding) {
                    LinearProgressIndicator(
                        progress = { timerProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape),
                        color = SoftLavender,
                        trackColor = Color.White.copy(alpha = 0.1f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Header + Thumbnail row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (thumbnail != null) {
                        Image(
                            bitmap = thumbnail.asImageBitmap(),
                            contentDescription = entity.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, SoftLavender.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_wisp_logo),
                                contentDescription = stringResource(R.string.app_name),
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.popup_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                        Text(
                            text = if (shredding) {
                                stringResource(R.string.popup_shredding)
                            } else {
                                stringResource(R.string.popup_subtitle)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = LavenderGlow.copy(alpha = 0.8f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (collapsed) {
                                collapsed = false
                            } else {
                                onDismissClick()
                            }
                        },
                        modifier = Modifier
                            .testTag("overlay_collapse_button")
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (collapsed) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.popup_collapse),
                            tint = LavenderGlow
                        )
                    }
                }

                if (shredding) {
                    Spacer(modifier = Modifier.height(14.dp))
                    PaperShredderAnimation(
                        active = true,
                        onAnimationFinished = onShredAnimationComplete
                    )
                } else if (!collapsed) {
                    Spacer(modifier = Modifier.height(14.dp))

                    val timerChoices = remember(prefs) {
                        listOf(
                            prefs.defaultDurationMinutes,
                            prefs.extraChip1Minutes,
                            prefs.extraChip2Minutes
                        ).distinct()
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        timerChoices.forEachIndexed { idx, minutes ->
                            LiquidGlassChip(
                                label = DurationFormatter.formatDurationMinutes(minutes),
                                selected = false,
                                leadingIcon = Icons.Rounded.Schedule,
                                testTag = "overlay_timer_chip_$idx",
                                onClick = {
                                    onSelectTimer(minutes)
                                    shredding = true
                                }
                            )
                        }

                        // Highlighted Keep button
                        LiquidGlassChip(
                            label = stringResource(R.string.popup_keep),
                            selected = true,
                            leadingIcon = Icons.Rounded.BookmarkAdded,
                            testTag = "overlay_keep_button",
                            onClick = onKeep
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Secondary Share actions row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OverlaySecondaryAction(
                            icon = Icons.Rounded.Share,
                            label = stringResource(R.string.popup_share_keep),
                            onClick = onShareAndKeep,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("overlay_share_keep")
                        )
                        OverlaySecondaryAction(
                            icon = Icons.Rounded.AutoDelete,
                            label = stringResource(R.string.popup_share_1h),
                            onClick = onShareAndDelete1Hour,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("overlay_share_delete_1h")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlaySecondaryAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.08f), shape)
            .border(1.dp, IndigoBright.copy(alpha = 0.35f), shape)
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SoftLavender,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
