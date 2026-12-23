package org.youschool.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import android.widget.Toast
import org.youschool.app.core.auth.AuthPauseState
import org.youschool.app.core.update.AppRelease
import org.youschool.app.core.update.AppUpdateChecker
import org.youschool.app.ui.components.AuthPauseBanner
import org.youschool.app.ui.components.FrozenPillSnowfallOverlay
import org.youschool.app.ui.components.OfflineBanner
import org.youschool.app.ui.components.UpdateNotificationBanner
import org.youschool.app.ui.components.WhatsNewDialog
import org.youschool.app.ui.components.drawFrozenIceOverlay
import org.youschool.app.ui.components.frozenActiveIndicatorColor
import org.youschool.app.ui.components.frozenPillBackgroundBrush
import org.youschool.app.ui.components.frozenPillBorderBrush
import org.youschool.app.ui.components.frozenPillContainerColor
import org.youschool.app.ui.components.isDarkSurfaceForIce
import org.youschool.app.ui.screens.auth.EschoolCaptchaDialog
import org.youschool.app.ui.screens.messages.MessagesScreen
import org.youschool.app.ui.navigation.Screen
import org.youschool.app.ui.screens.auth.AuthScreen
import org.youschool.app.ui.screens.auth.AuthViewModel
import org.youschool.app.ui.screens.grades.GradesScreen
import org.youschool.app.ui.screens.grades.GradesViewModel
import org.youschool.app.ui.screens.homework.HomeworkScreen
import org.youschool.app.ui.screens.homework.HomeworkViewModel
import org.youschool.app.ui.screens.onboarding.OnboardingScreen
import org.youschool.app.ui.screens.profile.ProfileScreen
import org.youschool.app.ui.screens.schedule.ScheduleScreen
import org.youschool.app.ui.screens.schedule.ScheduleViewModel
import org.youschool.app.ui.theme.LocalBottomBarPadding
import org.youschool.app.ui.theme.NavigationBarStyle
import org.youschool.app.ui.theme.YouSchoolTheme
import org.youschool.app.ui.util.rememberHaptic

class MainActivity : ComponentActivity() {
    private var pendingNavigationRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleNotificationIntent(intent)

        val app = application as YouSchoolApp
        val repository = app.repository

        setContent {
            val themeSettings by app.themeManager.themeSettings.collectAsState()
            val syncStatus by app.syncManager.syncStatus.collectAsState()
            val authPauseState by app.authManager.authPauseState.collectAsState()
            val haptic = rememberHaptic()

            YouSchoolTheme(settings = themeSettings) {
                // If logged in and onboarding not completed, show onboarding wizard
                if (repository.isUserLoggedIn() && !themeSettings.hasCompletedOnboarding) {
                    OnboardingScreen(
                        themeManager = app.themeManager,
                        onFinish = {
                            AppUpdateChecker.markVersionSeen(
                                this@MainActivity,
                                AppUpdateChecker.getAppVersion(this@MainActivity)
                            )
                        }
                    )
                } else {
                    val navController = rememberNavController()
                    val startDestination = if (repository.isUserLoggedIn()) Screen.Schedule.route else Screen.Auth.route

                    LaunchedEffect(pendingNavigationRoute) {
                        val route = pendingNavigationRoute
                        if (route != null && repository.isUserLoggedIn()) {
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                            pendingNavigationRoute = null
                        }
                    }

                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = navBackStackEntry?.destination?.route

                    val onTabClick: (String) -> Unit = { route ->
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }

                    val bottomScreens = themeSettings.bottomBarRoutes.mapNotNull { route ->
                        Screen.allMainScreens.find { it.route == route }
                    }
                    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                    val isFloatingPill = themeSettings.navBarStyle == NavigationBarStyle.FLOATING_PILL && currentRoute != Screen.Auth.route && !imeVisible
                    val bottomBarPadding = if (isFloatingPill) (76.dp + themeSettings.navBarBottomOffsetDp.dp) else 0.dp

                    var availableUpdate by remember { mutableStateOf<AppRelease?>(null) }
                    var isUpdateDismissed by remember { mutableStateOf(false) }
                    var whatsNewRelease by remember { mutableStateOf<AppRelease?>(null) }
                    var showPauseCaptchaDialog by remember { mutableStateOf(false) }
                    var isResumingAuth by remember { mutableStateOf(false) }
                    val mainScope = rememberCoroutineScope()
                    val context = LocalContext.current

                    LaunchedEffect(Unit) {
                        if (repository.isUserLoggedIn() && themeSettings.hasCompletedOnboarding) {
                            val currentVersion = AppUpdateChecker.getAppVersion(context)
                            val lastSeenVersion = AppUpdateChecker.getLastSeenVersion(context)
                            if (lastSeenVersion != currentVersion) {
                                val release = AppUpdateChecker.fetchReleaseForVersion(currentVersion)
                                if (release != null) {
                                    whatsNewRelease = release
                                }
                            }
                        }
                    }

                    LaunchedEffect(themeSettings.checkForUpdates) {
                        if (themeSettings.checkForUpdates && !isUpdateDismissed) {
                            val release = AppUpdateChecker.checkForUpdate(context)
                            if (release != null) {
                                availableUpdate = release
                            }
                        } else if (!themeSettings.checkForUpdates) {
                            availableUpdate = null
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        Scaffold(
                            modifier = Modifier.fillMaxSize(),
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            bottomBar = {
                                if (currentRoute != Screen.Auth.route && themeSettings.navBarStyle == NavigationBarStyle.STANDARD && !imeVisible) {
                                    NavigationBar {
                                        bottomScreens.forEach { screen ->
                                            NavigationBarItem(
                                                selected = currentRoute == screen.route,
                                                onClick = {
                                                    haptic.click()
                                                    onTabClick(screen.route)
                                                },
                                                icon = {
                                                    screen.icon?.let {
                                                        Icon(imageVector = it, contentDescription = screen.title)
                                                    }
                                                },
                                                label = { Text(screen.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            CompositionLocalProvider(LocalBottomBarPadding provides bottomBarPadding) {
                                val isOfflineVisible = (syncStatus.isOfflineMode || syncStatus.isSyncing) && currentRoute != Screen.Auth.route
                                val isAuthPauseVisible = authPauseState != null && currentRoute != Screen.Auth.route
                                val isTopBannerVisible = isOfflineVisible || isAuthPauseVisible
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(
                                            bottom = if (themeSettings.navBarStyle == NavigationBarStyle.STANDARD) innerPadding.calculateBottomPadding() else 0.dp
                                        )
                                ) {
                                    if (isAuthPauseVisible) {
                                        AuthPauseBanner(
                                            pauseState = authPauseState,
                                            isResuming = isResumingAuth,
                                            onSolveCaptcha = { showPauseCaptchaDialog = true },
                                            onRetry = {
                                                if (!isResumingAuth) {
                                                    mainScope.launch {
                                                        isResumingAuth = true
                                                        val res = repository.resumeSession()
                                                        isResumingAuth = false
                                                        if (res.isSuccess) {
                                                            app.syncManager.triggerSync()
                                                            Toast.makeText(context, "Подключение восстановлено", Toast.LENGTH_SHORT).show()
                                                        } else if (app.authManager.getAuthPauseState() == AuthPauseState.CaptchaRequired) {
                                                            showPauseCaptchaDialog = true
                                                        } else {
                                                            Toast.makeText(
                                                                context,
                                                                res.exceptionOrNull()?.message ?: "Ограничение ещё действует",
                                                                Toast.LENGTH_SHORT
                                                            ).show()
                                                        }
                                                    }
                                                }
                                            },
                                            onRelogin = {
                                                repository.logout()
                                                navController.navigate(Screen.Auth.route) {
                                                    popUpTo(0) { inclusive = true }
                                                }
                                            },
                                            modifier = Modifier.statusBarsPadding()
                                        )
                                    }
                                    if (isOfflineVisible) {
                                        OfflineBanner(
                                            syncStatus = syncStatus,
                                            onRetrySync = { app.syncManager.triggerSync() },
                                            modifier = if (isAuthPauseVisible) Modifier else Modifier.statusBarsPadding()
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .then(
                                                if (isTopBannerVisible) {
                                                    Modifier.consumeWindowInsets(WindowInsets.statusBars)
                                                } else if (currentRoute == Screen.Auth.route) {
                                                    Modifier.statusBarsPadding()
                                                } else {
                                                    Modifier
                                                }
                                            )
                                    ) {
                                        NavHost(
                                            navController = navController,
                                            startDestination = startDestination,
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                        composable(Screen.Auth.route) {
                                            val authViewModel = remember { AuthViewModel(repository) }
                                            AuthScreen(
                                                viewModel = authViewModel,
                                                onLoginSuccess = {
                                                    navController.navigate(Screen.Schedule.route) {
                                                        popUpTo(Screen.Auth.route) { inclusive = true }
                                                    }
                                                }
                                            )
                                        }

                                        composable(Screen.Schedule.route) {
                                            val scheduleViewModel = remember { ScheduleViewModel(repository) }
                                            ScheduleScreen(viewModel = scheduleViewModel)
                                        }

                                        composable(Screen.Grades.route) {
                                            val gradesViewModel = remember { GradesViewModel(repository) }
                                            GradesScreen(viewModel = gradesViewModel)
                                        }

                                        composable(Screen.Homework.route) {
                                            val homeworkViewModel = remember { HomeworkViewModel(repository) }
                                            HomeworkScreen(viewModel = homeworkViewModel)
                                        }

                                        composable(Screen.Messages.route) {
                                            MessagesScreen(repository = repository)
                                        }

                                        composable(Screen.Profile.route) {
                                            ProfileScreen(
                                                repository = repository,
                                                themeManager = app.themeManager,
                                                onNavigate = onTabClick,
                                                onLogout = {
                                                    navController.navigate(Screen.Auth.route) {
                                                        popUpTo(0) { inclusive = true }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                        if (isFloatingPill) {
                            FloatingPillNavigationBar(
                                currentRoute = currentRoute,
                                screens = bottomScreens,
                                bottomOffsetDp = themeSettings.navBarBottomOffsetDp,
                                dragHapticEnabled = themeSettings.isNavBarDragHapticEnabled,
                                isFrozenEffectEnabled = themeSettings.isFrozenNavBarEnabled,
                                onNavigate = onTabClick,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }

                        val bannerBottomPadding = when {
                            currentRoute == Screen.Auth.route -> 16.dp
                            isFloatingPill -> bottomBarPadding + 12.dp
                            themeSettings.navBarStyle == NavigationBarStyle.STANDARD -> 80.dp + 12.dp
                            else -> 16.dp
                        }

                        UpdateNotificationBanner(
                            release = if (!isUpdateDismissed) availableUpdate else null,
                            onDismiss = {
                                isUpdateDismissed = true
                            },
                            onDownloadClick = { rel ->
                                val targetUrl = rel.apkDownloadUrl ?: rel.releaseUrl
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    try {
                                        val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(rel.releaseUrl))
                                        context.startActivity(fallback)
                                    } catch (_: Exception) {}
                                }
                            },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(start = 16.dp, end = 16.dp, bottom = bannerBottomPadding)
                        )

                        if (showPauseCaptchaDialog) {
                            EschoolCaptchaDialog(
                                onTokenReceived = { token ->
                                    showPauseCaptchaDialog = false
                                    mainScope.launch {
                                        isResumingAuth = true
                                        val res = repository.resumeSession(captchaToken = token)
                                        isResumingAuth = false
                                        if (res.isSuccess) {
                                            app.syncManager.triggerSync()
                                            Toast.makeText(context, "Подключение восстановлено", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(
                                                context,
                                                res.exceptionOrNull()?.message ?: "Не удалось подтвердить капчу",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                },
                                onDismiss = { showPauseCaptchaDialog = false }
                            )
                        }

                        whatsNewRelease?.let { release ->
                            WhatsNewDialog(
                                release = release,
                                onDismiss = {
                                    AppUpdateChecker.markVersionSeen(context, release.versionName)
                                    whatsNewRelease = null
                                },
                                onOpenGitHub = { url ->
                                    AppUpdateChecker.markVersionSeen(context, release.versionName)
                                    whatsNewRelease = null
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    } catch (_: Exception) {}
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        pendingNavigationRoute = when (intent?.getStringExtra("navigate_to")) {
            "grades" -> Screen.Grades.route
            "homework" -> Screen.Homework.route
            else -> null
        }
    }
}

@Composable
fun FloatingPillNavigationBar(
    currentRoute: String?,
    screens: List<Screen> = Screen.bottomNavScreens,
    bottomOffsetDp: Int = 16,
    dragHapticEnabled: Boolean = true,
    isFrozenEffectEnabled: Boolean = true,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHaptic()
    val tabCount = screens.size
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    var pillWidthPx by remember { mutableFloatStateOf(0f) }
    var hoveredTabIndex by remember { mutableStateOf<Int?>(null) }
    var isDragging by remember { mutableStateOf(false) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val pillOffsetAnimatable = remember { Animatable(0f) }
    var isFirstLayout by remember { mutableStateOf(true) }

    val currentIndex = remember(currentRoute, screens) {
        val idx = screens.indexOfFirst { it.route == currentRoute }
        if (idx != -1) idx else 0
    }

    val totalInnerPaddingPx = with(density) { 12.dp.toPx() }
    val paddingPx = with(density) { 6.dp.toPx() }
    val innerWidthPx = (pillWidthPx - totalInnerPaddingPx).coerceAtLeast(0f)
    val capsuleWidthPx = if (tabCount > 0) innerWidthPx / tabCount else 0f

    LaunchedEffect(currentIndex, capsuleWidthPx) {
        if (capsuleWidthPx > 0f) {
            val targetLeft = currentIndex * capsuleWidthPx
            if (isFirstLayout) {
                pillOffsetAnimatable.snapTo(targetLeft)
                isFirstLayout = false
            } else if (!isDragging && abs(pillOffsetAnimatable.value - targetLeft) > 1f) {
                pillOffsetAnimatable.animateTo(
                    targetValue = targetLeft,
                    animationSpec = spring(
                        stiffness = Spring.StiffnessMediumLow,
                        dampingRatio = 0.82f
                    )
                )
            }
        }
    }

    val effectiveIndex = (hoveredTabIndex ?: currentIndex).coerceIn(0, (tabCount - 1).coerceAtLeast(0))
    val effectiveRoute = if (hoveredTabIndex != null) screens.getOrNull(effectiveIndex)?.route else currentRoute

    fun getTabIndexAt(x: Float, totalWidth: Float): Int {
        return org.youschool.app.ui.navigation.BottomBarConfig.tabIndex(x, totalWidth, paddingPx, tabCount)
    }

    val colorScheme = MaterialTheme.colorScheme
    val isDarkSurface = colorScheme.isDarkSurfaceForIce()
    val containerColor = if (isFrozenEffectEnabled) {
        frozenPillContainerColor(colorScheme)
    } else {
        colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
    }
    val pillBorderBrush = if (isFrozenEffectEnabled) {
        frozenPillBorderBrush(colorScheme)
    } else {
        Brush.verticalGradient(
            colors = listOf(
                colorScheme.onSurface.copy(alpha = 0.18f),
                colorScheme.onSurface.copy(alpha = 0.05f)
            )
        )
    }
    val pillBackgroundBrush = if (isFrozenEffectEnabled) {
        frozenPillBackgroundBrush(colorScheme)
    } else {
        Brush.verticalGradient(
            colors = listOf(
                colorScheme.surfaceContainerHighest.copy(alpha = 0.88f),
                colorScheme.surfaceContainerHigh.copy(alpha = 0.78f)
            )
        )
    }
    val activeIndicatorColor = if (isFrozenEffectEnabled) {
        frozenActiveIndicatorColor(colorScheme)
    } else {
        colorScheme.primaryContainer
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = bottomOffsetDp.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            tonalElevation = if (isFrozenEffectEnabled) 2.dp else 4.dp,
            shadowElevation = 10.dp,
            color = containerColor,
            border = BorderStroke(
                width = if (isFrozenEffectEnabled) 1.25.dp else 1.dp,
                brush = pillBorderBrush
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .onSizeChanged { pillWidthPx = it.width.toFloat() }
                .pointerInput(currentRoute, pillWidthPx, screens, dragHapticEnabled) {
                    if (pillWidthPx <= 0f || tabCount <= 0 || capsuleWidthPx <= 0f) return@pointerInput
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        haptic.click()
                        val startX = down.position.x
                        val initialPillLeft = if (isDragging) dragOffsetPx else pillOffsetAnimatable.value
                        val pillCenter = paddingPx + initialPillLeft + capsuleWidthPx / 2f
                        val isDownOnActivePill = abs(startX - pillCenter) <= capsuleWidthPx * 0.6f

                        var draggingActive = false
                        var lastHoveredIndex = org.youschool.app.ui.navigation.BottomBarConfig.nearestTabIndex(
                            initialPillLeft, capsuleWidthPx, tabCount
                        )

                        val pointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val pointer = event.changes.find { it.id == pointerId } ?: event.changes.firstOrNull()
                            if (pointer == null || !pointer.pressed) {
                                break
                            }

                            val dx = pointer.position.x - startX
                            if (!draggingActive) {
                                val threshold = if (isDownOnActivePill) 4f else touchSlop
                                if (abs(dx) > threshold) {
                                    draggingActive = true
                                    isDragging = true
                                    val startTargetLeft = org.youschool.app.ui.navigation.BottomBarConfig.calculatePillTargetLeft(
                                        isDownOnActivePill = isDownOnActivePill,
                                        initialPillLeft = initialPillLeft,
                                        pointerX = pointer.position.x,
                                        startX = startX,
                                        paddingPx = paddingPx,
                                        capsuleWidthPx = capsuleWidthPx,
                                        innerWidthPx = innerWidthPx
                                    )
                                    lastHoveredIndex = org.youschool.app.ui.navigation.BottomBarConfig.nearestTabIndex(
                                        startTargetLeft, capsuleWidthPx, tabCount
                                    )
                                    hoveredTabIndex = lastHoveredIndex
                                }
                            }

                            if (draggingActive) {
                                pointer.consume()
                                val targetLeft = org.youschool.app.ui.navigation.BottomBarConfig.calculatePillTargetLeft(
                                    isDownOnActivePill = isDownOnActivePill,
                                    initialPillLeft = initialPillLeft,
                                    pointerX = pointer.position.x,
                                    startX = startX,
                                    paddingPx = paddingPx,
                                    capsuleWidthPx = capsuleWidthPx,
                                    innerWidthPx = innerWidthPx
                                )
                                dragOffsetPx = targetLeft

                                val currentHoveredIndex = org.youschool.app.ui.navigation.BottomBarConfig.nearestTabIndex(
                                    targetLeft, capsuleWidthPx, tabCount
                                )
                                if (currentHoveredIndex != lastHoveredIndex) {
                                    lastHoveredIndex = currentHoveredIndex
                                    hoveredTabIndex = currentHoveredIndex
                                    if (dragHapticEnabled) {
                                        haptic.tick()
                                    }
                                }
                            }
                        }

                        // Pointer released (UP)
                        if (draggingActive) {
                            val finalLeft = dragOffsetPx
                            val nearestIndex = org.youschool.app.ui.navigation.BottomBarConfig.nearestTabIndex(
                                finalLeft, capsuleWidthPx, tabCount
                            )
                            val snapTargetLeft = nearestIndex * capsuleWidthPx

                            coroutineScope.launch {
                                pillOffsetAnimatable.snapTo(finalLeft)
                                isDragging = false
                                pillOffsetAnimatable.animateTo(
                                    targetValue = snapTargetLeft,
                                    animationSpec = spring(
                                        stiffness = Spring.StiffnessMediumLow,
                                        dampingRatio = 0.82f
                                    )
                                )
                            }

                            val targetRoute = screens.getOrNull(nearestIndex)?.route
                            if (targetRoute != null && targetRoute != currentRoute) {
                                onNavigate(targetRoute)
                            }
                        } else {
                            // Simple tap
                            val tappedIndex = getTabIndexAt(startX, pillWidthPx)
                            val targetRoute = screens.getOrNull(tappedIndex)?.route
                            val snapTargetLeft = tappedIndex * capsuleWidthPx

                            coroutineScope.launch {
                                pillOffsetAnimatable.animateTo(
                                    targetValue = snapTargetLeft,
                                    animationSpec = spring(
                                        stiffness = Spring.StiffnessMediumLow,
                                        dampingRatio = 0.82f
                                    )
                                )
                            }

                            if (targetRoute != null && targetRoute != currentRoute) {
                                onNavigate(targetRoute)
                            }
                        }
                        hoveredTabIndex = null
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(brush = pillBackgroundBrush)
            ) {
                // Single fluid sliding background indicator!
                if (innerWidthPx > 0f && screens.any { it.route == currentRoute }) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .offset {
                                val currentLeft = if (isDragging) dragOffsetPx else pillOffsetAnimatable.value
                                IntOffset(currentLeft.roundToInt(), 0)
                            }
                            .width(with(density) { capsuleWidthPx.toDp() })
                            .height(48.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(activeIndicatorColor)
                    )
                }

                // Semi-transparent frost, edge cracks, and top snow sheen beneath crisp tab icons
                if (isFrozenEffectEnabled) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .drawFrozenIceOverlay(isDark = isDarkSurface)
                    )
                }

                // Foreground items
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    screens.forEachIndexed { index, screen ->
                        val isSelected = effectiveRoute == screen.route
                        val activeContentColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "pill_content_$index"
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .semantics {
                                    role = Role.Tab
                                    selected = currentRoute == screen.route
                                    onClick {
                                        onNavigate(screen.route)
                                        true
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                screen.icon?.let { icon ->
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = screen.title,
                                        tint = activeContentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                AnimatedVisibility(
                                    visible = isSelected && tabCount <= 3,
                                    enter = fadeIn(animationSpec = tween(150)) + expandHorizontally(animationSpec = tween(200)),
                                    exit = fadeOut(animationSpec = tween(100)) + shrinkHorizontally(animationSpec = tween(150))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(start = 4.dp)
                                    ) {
                                        Text(
                                            text = screen.title,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = activeContentColor,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isFrozenEffectEnabled) {
            FrozenPillSnowfallOverlay(
                isDark = isDarkSurface,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { clip = false }
            )
        }
    }
}
