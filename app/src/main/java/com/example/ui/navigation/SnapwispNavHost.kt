package com.example.ui.navigation

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.PermissionHealthDialog
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.onboarding.OnboardingScreen
import com.example.ui.screens.scheduled.ScheduledScreenshotsScreen
import com.example.ui.screens.screenshots.ScreenshotsScreen
import com.example.ui.screens.search.SearchScreen
import com.example.ui.screens.settings.ProStubScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.theme.LiquidGlassBackground
import com.example.ui.theme.LiquidGlassPillNavBar
import com.example.ui.theme.PillNavDestination
import com.example.ui.theme.SnapwispTheme
import com.example.ui.viewmodel.MainViewModel
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object ScreenshotsRoute
@Serializable data object SearchRoute
@Serializable data object SettingsRoute
@Serializable data object ScheduledRoute
@Serializable data object ProRoute
@Serializable data class OnboardingRoute(val walkthroughOnly: Boolean = false)

@Composable
fun SnapwispRoot(
    viewModel: MainViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val screenshots by viewModel.screenshots.collectAsStateWithLifecycle()
    val scheduled by viewModel.scheduledScreenshots.collectAsStateWithLifecycle()
    val scheduledCount by viewModel.scheduledCount.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val health by viewModel.permissionHealth.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val dateFilter by viewModel.dateFilter.collectAsStateWithLifecycle()
    val customDateStartMs by viewModel.customDateStartMs.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val ocrIndexState by viewModel.ocrIndexState.collectAsStateWithLifecycle()

    var showPermissionDialog by remember { mutableStateOf(false) }

    // Refresh permissions & MediaStore whenever app resumes from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndMedia()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissionsAndMedia()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissionsAndMedia()
    }

    val settingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshPermissionsAndMedia()
    }

    val deleteConfirmLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onSystemDeleteConfirmResult(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(Unit) {
        viewModel.deleteConfirmEvents.collect { sender ->
            deleteConfirmLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }

    val onRequestMedia = {
        mediaPermissionLauncher.launch(viewModel.permissionChecker.mediaPermissionName())
    }
    val onRequestNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val onOpenAppInfo = {
        runCatching { settingsLauncher.launch(viewModel.permissionChecker.appDetailsIntent()) }
        Unit
    }
    val onRequestOverlay = {
        val launchedScoped = runCatching {
            settingsLauncher.launch(viewModel.permissionChecker.overlaySettingsIntent())
        }.isSuccess
        if (!launchedScoped) {
            val launchedList = runCatching {
                settingsLauncher.launch(viewModel.permissionChecker.overlayListSettingsIntent())
            }.isSuccess
            if (!launchedList) {
                onOpenAppInfo()
            }
        }
        Unit
    }
    val onRequestBattery = {
        runCatching { settingsLauncher.launch(viewModel.permissionChecker.batteryOptimizationIntent()) }
        Unit
    }
    val onRequestExactAlarm = {
        runCatching { settingsLauncher.launch(viewModel.permissionChecker.exactAlarmSettingsIntent()) }
        Unit
    }
    val onRequestManageMedia = {
        val launchedScoped = runCatching {
            settingsLauncher.launch(viewModel.permissionChecker.manageMediaSettingsIntent())
        }.isSuccess
        if (!launchedScoped) {
            val launchedList = runCatching {
                settingsLauncher.launch(viewModel.permissionChecker.manageMediaListSettingsIntent())
            }.isSuccess
            if (!launchedList) {
                onOpenAppInfo()
            }
        }
        Unit
    }

    SnapwispTheme(themeMode = prefs.themeMode) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = backStackEntry?.destination

        val showOnboardingInitially = !prefs.onboardingCompleted
        val startRoute: Any = if (showOnboardingInitially) OnboardingRoute(walkthroughOnly = false) else HomeRoute

        val topTabs = listOf(
            PillNavDestination(
                route = HomeRoute::class.qualifiedName.orEmpty(),
                label = stringResource(R.string.nav_home),
                iconSelected = Icons.Rounded.Home,
                iconUnselected = Icons.Outlined.Home,
                testTag = "nav_tab_home"
            ),
            PillNavDestination(
                route = ScreenshotsRoute::class.qualifiedName.orEmpty(),
                label = stringResource(R.string.nav_screenshots),
                iconSelected = Icons.Rounded.PhotoLibrary,
                iconUnselected = Icons.Outlined.PhotoLibrary,
                testTag = "nav_tab_screenshots"
            ),
            PillNavDestination(
                route = SearchRoute::class.qualifiedName.orEmpty(),
                label = stringResource(R.string.nav_search),
                iconSelected = Icons.Rounded.Search,
                iconUnselected = Icons.Outlined.Search,
                testTag = "nav_tab_search"
            )
        )

        val currentTopTabRoute = when {
            currentDestination?.hasRoute<HomeRoute>() == true -> topTabs[0].route
            currentDestination?.hasRoute<ScreenshotsRoute>() == true -> topTabs[1].route
            currentDestination?.hasRoute<SearchRoute>() == true -> topTabs[2].route
            else -> null
        }

        val bottomBarReserve = 92.dp

        LiquidGlassBackground {
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = startRoute,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable<OnboardingRoute> { entry ->
                        val isWalkthrough = entry.arguments?.getBoolean("walkthroughOnly") ?: false
                        OnboardingScreen(
                            health = health,
                            walkthroughOnly = isWalkthrough,
                            onRequestMedia = onRequestMedia,
                            onRequestOverlay = onRequestOverlay,
                            onRequestNotifications = onRequestNotifications,
                            onRequestBattery = onRequestBattery,
                            onRequestExactAlarm = onRequestExactAlarm,
                            onRequestManageMedia = onRequestManageMedia,
                            onOpenAppInfo = onOpenAppInfo,
                            onComplete = {
                                if (!isWalkthrough) {
                                    viewModel.completeOnboarding()
                                    navController.navigate(HomeRoute) {
                                        popUpTo<OnboardingRoute> { inclusive = true }
                                    }
                                } else {
                                    navController.popBackStack()
                                }
                            }
                        )
                    }

                    composable<HomeRoute> {
                        HomeScreen(
                            prefs = prefs,
                            scheduledCount = scheduledCount,
                            stats = stats,
                            health = health,
                            onToggleService = viewModel::toggleService,
                            onUpdateDefaultDuration = viewModel::updateDefaultDuration,
                            onUpdateChip1 = viewModel::updateExtraChip1,
                            onUpdateChip2 = viewModel::updateExtraChip2,
                            onOpenScheduled = { navController.navigate(ScheduledRoute) },
                            onOpenPermissions = { showPermissionDialog = true },
                            onRequestManageMedia = onRequestManageMedia,
                            onOpenAppInfo = onOpenAppInfo,
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                            bottomContentPadding = bottomBarReserve
                        )
                    }

                    composable<ScreenshotsRoute> {
                        ScreenshotsScreen(
                            screenshots = screenshots,
                            mediaGranted = health.mediaAccessGranted,
                            manageMediaGranted = health.manageMediaGranted,
                            canRequestManageMedia = health.canRequestManageMedia,
                            defaultDurationMinutes = prefs.defaultDurationMinutes,
                            onRequestMedia = onRequestMedia,
                            onRequestManageMedia = onRequestManageMedia,
                            onCleanUpDue = viewModel::cleanUpDueNow,
                            onRefresh = viewModel::refreshPermissionsAndMedia,
                            onSetTimer = viewModel::scheduleScreenshots,
                            onCancelTimer = viewModel::cancelTimers,
                            onDeleteNow = viewModel::deleteScreenshotsNow,
                            onEnsureOcr = viewModel::indexSingleScreenshotOcr,
                            bottomContentPadding = bottomBarReserve
                        )
                    }

                    composable<SearchRoute> {
                        SearchScreen(
                            query = searchQuery,
                            dateFilter = dateFilter,
                            customDateStartMs = customDateStartMs,
                            results = searchResults,
                            allScreenshotsCount = screenshots.size,
                            ocrIndexedCount = screenshots.count { it.ocrIndexed },
                            ocrIndexState = ocrIndexState,
                            onQueryChange = viewModel::setSearchQuery,
                            onDateFilterChange = viewModel::setDateFilter,
                            onRunOcrIndex = viewModel::runOfflineOcrIndexing,
                            onDeleteNow = { viewModel.deleteScreenshotsNow(listOf(it)) },
                            bottomContentPadding = bottomBarReserve
                        )
                    }

                    composable<ScheduledRoute> {
                        ScheduledScreenshotsScreen(
                            scheduled = scheduled,
                            onBack = { navController.popBackStack() },
                            onCancelTimer = { viewModel.cancelTimers(listOf(it)) },
                            onDeleteNow = { viewModel.deleteScreenshotsNow(listOf(it)) }
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            prefs = prefs,
                            onBack = { navController.popBackStack() },
                            onOpenPermissions = { showPermissionDialog = true },
                            onOpenPro = { navController.navigate(ProRoute) },
                            onSelectLanguage = { lang ->
                                viewModel.setLanguage(lang, context)
                                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                    (context as? Activity)?.recreate()
                                }
                            },
                            onSelectTheme = viewModel::setThemeMode,
                            onToggleDelay4Sec = viewModel::setDelayPopup4Sec,
                            onSelectAutoDismiss = viewModel::setAutoDismissBehavior
                        )
                    }

                    composable<ProRoute> {
                        ProStubScreen(onBack = { navController.popBackStack() })
                    }
                }

                if (currentTopTabRoute != null) {
                    LiquidGlassPillNavBar(
                        destinations = topTabs,
                        currentRoute = currentTopTabRoute,
                        onSelect = { dest ->
                            val target: Any = when (dest.testTag) {
                                "nav_tab_home" -> HomeRoute
                                "nav_tab_screenshots" -> ScreenshotsRoute
                                else -> SearchRoute
                            }
                            navController.navigate(target) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }

        if (showPermissionDialog) {
            PermissionHealthDialog(
                health = health,
                onRequestMedia = onRequestMedia,
                onRequestManageMedia = onRequestManageMedia,
                onRequestOverlay = onRequestOverlay,
                onRequestNotifications = onRequestNotifications,
                onRequestBattery = onRequestBattery,
                onRequestExactAlarm = onRequestExactAlarm,
                onOpenAppInfo = onOpenAppInfo,
                onDismiss = { showPermissionDialog = false }
            )
        }
    }
}
