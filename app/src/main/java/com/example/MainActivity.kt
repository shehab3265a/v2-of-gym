package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notifications.RestTimerForegroundService
import com.example.ui.AppTab
import com.example.ui.MainViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PackageEditorScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SplashLoadingScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.TimerScreen
import com.example.ui.screens.WelcomeNameDialog
import com.example.ui.screens.WorkoutsScreen
import com.example.ui.theme.AmbientPurple
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.GymTrackerTheme
import com.example.ui.theme.Lavender
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLinkIntent(intent)
        setContent {
            GymTrackerTheme {
                GymTrackerApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        if (intent?.getStringExtra(RestTimerForegroundService.EXTRA_OPEN_TAB) == "timer") {
            viewModel.selectTab(AppTab.TIMER)
        }
    }
}

private data class NavItem(
    val tab: AppTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val BottomNavItems = listOf(
    NavItem(AppTab.HOME, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavItem(AppTab.WORKOUTS, Icons.Filled.FitnessCenter, Icons.Outlined.FitnessCenter, "nav_workouts"),
    NavItem(AppTab.TIMER, Icons.Filled.Timer, Icons.Outlined.Timer, "nav_timer"),
    NavItem(AppTab.STATS, Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_stats"),
    NavItem(AppTab.PROFILE, Icons.Filled.Person, Icons.Outlined.Person, "nav_profile"),
)

private val BottomBarBackgroundBrush = Brush.linearGradient(
    colors = listOf(Color(0xD6231842), Color(0xCC120C22)),
)

private val BottomBarPillBrush = Brush.verticalGradient(
    colors = listOf(Lavender.copy(alpha = 0.34f), ElectricPurple.copy(alpha = 0.24f)),
)

@Composable
fun GymTrackerApp(viewModel: MainViewModel) {
    val authState by viewModel.authUiState.collectAsStateWithLifecycle()
    val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val todayIso by viewModel.todayIso.collectAsStateWithLifecycle()
    val userName by viewModel.userName.collectAsStateWithLifecycle()
    val displayedUserName by viewModel.displayedUserName.collectAsStateWithLifecycle()
    val profileState by viewModel.profileUiState.collectAsStateWithLifecycle()
    val hasSeenWelcome by viewModel.hasSeenWelcome.collectAsStateWithLifecycle()
    val isPackageEditorOpen by viewModel.isPackageEditorOpen.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val isAppReady by viewModel.isAppReady.collectAsStateWithLifecycle()

    var minSplashElapsed by remember { mutableStateOf(false) }
    val showSplash = !minSplashElapsed || !isAppReady || !authState.isResolved

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        delay(2900L)
        minSplashElapsed = true
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        viewModel.clearSnackbar()
        snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val json = viewModel.exportBackupJson()
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    snackbarHostState.showSnackbar("تم تصدير النسخة الاحتياطية بنجاح")
                }.onFailure {
                    snackbarHostState.showSnackbar("تعذر حفظ الملف")
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val text = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    }
                }.getOrNull()
                if (!text.isNullOrBlank()) {
                    viewModel.importBackupJson(text)
                } else {
                    snackbarHostState.showSnackbar("تعذر قراءة الملف")
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = ObsidianBg,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 92.dp),
            )
        },
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .drawWithCache {
                    val topGlow = Brush.radialGradient(
                        colors = listOf(AmbientPurple.copy(alpha = 0.72f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.08f),
                        radius = (size.maxDimension * 0.6f).coerceAtLeast(1f),
                    )
                    val bottomGlow = Brush.radialGradient(
                        colors = listOf(ObsidianDeep.copy(alpha = 0.85f), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.9f),
                        radius = (size.maxDimension * 0.5f).coerceAtLeast(1f),
                    )
                    onDrawBehind {
                        drawCircle(brush = topGlow)
                        drawCircle(brush = bottomGlow)
                    }
                }
                .statusBarsPadding(),
        ) {
            if (!authState.isAuthenticated && !authState.isOfflineMode) {
                AuthScreen(
                    authState = authState,
                    onSignIn = viewModel::signIn,
                    onSignUp = viewModel::signUp,
                    onGoogleSignIn = viewModel::signInWithGoogle,
                    onContinueOffline = viewModel::continueOffline,
                    onClearMessages = viewModel::clearAuthMessages,
                )
            } else {
            Crossfade(
                targetState = currentTab,
                animationSpec = tween(durationMillis = 120),
                label = "tab_crossfade",
                modifier = Modifier.fillMaxSize(),
            ) { tab ->
                when (tab) {
                    AppTab.HOME -> {
                        val homeState by viewModel.homeUiState.collectAsStateWithLifecycle()
                        val reminderEnabled by viewModel.reminderEnabled.collectAsStateWithLifecycle()
                        val reminderHour by viewModel.reminderHour.collectAsStateWithLifecycle()
                        val reminderMinute by viewModel.reminderMinute.collectAsStateWithLifecycle()
                        HomeScreen(
                            userName = displayedUserName,
                            todayIso = todayIso,
                            homeState = homeState,
                            authState = authState,
                            syncState = cloudSyncState,
                            reminderEnabled = reminderEnabled,
                            reminderHour = reminderHour,
                            reminderMinute = reminderMinute,
                            onStartWorkoutClick = { viewModel.selectTab(AppTab.TIMER) },
                            onOpenProfileClick = { viewModel.selectTab(AppTab.PROFILE) },
                            onUpdateReminderSettings = viewModel::updateReminderSettings,
                            onTestReminderNow = viewModel::sendTestReminderNow,
                            onTestTimerSoundNow = viewModel::testTimerSoundNow,
                            onSyncNow = viewModel::syncNow,
                            onOpenAuth = viewModel::openAuthScreenFromOffline,
                            onSignOut = viewModel::signOut,
                            onExportBackup = {
                                exportBackupLauncher.launch("fitpulse_backup_$todayIso.json")
                            },
                            onImportBackup = {
                                importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                            },
                        )
                    }

                    AppTab.WORKOUTS -> {
                        val exercises by viewModel.exercises.collectAsStateWithLifecycle()
                        val packages by viewModel.packages.collectAsStateWithLifecycle()
                        WorkoutsScreen(
                            exercises = exercises,
                            packages = packages,
                            onAddExerciseToToday = { exId ->
                                viewModel.addExerciseToToday(exId, switchToTimerTab = true)
                            },
                            onCreateExercise = viewModel::createExerciseInLibrary,
                            onUpdateExercise = viewModel::updateExerciseInLibrary,
                            onDeleteExercise = viewModel::deleteExerciseFromLibrary,
                            onAddPackageToToday = viewModel::addPackageToToday,
                            onCreatePackage = viewModel::openNewPackageEditor,
                            onEditPackage = viewModel::openEditPackageEditor,
                            onDeletePackage = viewModel::deleteCustomPackage,
                        )
                    }

                    AppTab.TIMER -> {
                        val exerciseGroups by viewModel.todayExerciseGroups.collectAsStateWithLifecycle()
                        val activeExerciseId by viewModel.activeExerciseId.collectAsStateWithLifecycle()
                        val restDates by viewModel.restDates.collectAsStateWithLifecycle()
                        val exercises by viewModel.exercises.collectAsStateWithLifecycle()
                        TimerScreen(
                            exerciseGroups = exerciseGroups,
                            activeExerciseId = activeExerciseId,
                            isRestDay = todayIso in restDates,
                            exercises = exercises,
                            restTimerFlow = viewModel.restTimer,
                            onSelectActiveExercise = viewModel::selectActiveExercise,
                            onAdjustTimer = viewModel::adjustTimer,
                            onToggleRestRunPause = viewModel::toggleRestTimerRunPause,
                            onResetRestTimer = viewModel::resetRestTimer,
                            onToggleRestDay = viewModel::toggleTodayRestDay,
                            onAddExerciseToToday = { exId ->
                                viewModel.addExerciseToToday(exId, switchToTimerTab = false)
                            },
                            onCreateAndAddExercise = { name, muscle ->
                                viewModel.createCustomExercise(name, muscle) { newId ->
                                    viewModel.addExerciseToToday(newId, switchToTimerTab = false)
                                }
                            },
                            onAddSet = viewModel::addSetToExercise,
                            onUpdateSet = viewModel::updateSet,
                            onCycleSetType = viewModel::cycleSetType,
                            onToggleSetDone = viewModel::toggleSetDone,
                            onDeleteSet = viewModel::deleteSet,
                            onRemoveExercise = viewModel::removeExerciseFromToday,
                        )
                    }

                    AppTab.STATS -> {
                        val statsState by viewModel.statsUiState.collectAsStateWithLifecycle()
                        val bodyStatsState by viewModel.bodyStatsUiState.collectAsStateWithLifecycle()
                        StatsScreen(
                            statsState = statsState,
                            bodyStats = bodyStatsState,
                            onSaveBodyMeasurement = viewModel::saveFullBodyMeasurement,
                            onDeleteBodyMeasurement = viewModel::deleteBodyMeasurement,
                        )
                    }

                    AppTab.PROFILE -> {
                        val homeState by viewModel.homeUiState.collectAsStateWithLifecycle()
                        ProfileScreen(
                            authState = authState,
                            profileState = profileState,
                            homeState = homeState,
                            syncState = cloudSyncState,
                            offlineCaptainName = userName,
                            onUpdateProfile = viewModel::updateProfile,
                            onUpdateOfflineName = viewModel::saveUserName,
                            onClearProfileMessages = viewModel::clearProfileMessages,
                            onSyncNow = viewModel::syncNow,
                            onOpenAuth = viewModel::openAuthScreenFromOffline,
                            onSignOut = viewModel::signOut,
                            onExportBackup = {
                                exportBackupLauncher.launch("fitpulse_backup_$todayIso.json")
                            },
                            onImportBackup = {
                                importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                            },
                        )
                    }
                }
            }

            if (!isPackageEditorOpen && (authState.isAuthenticated || authState.isOfflineMode)) {
                LiquidGlassBottomBar(
                    currentTab = currentTab,
                    onSelectTab = viewModel::selectTab,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            if (isPackageEditorOpen && (authState.isAuthenticated || authState.isOfflineMode)) {
                val editingPackage by viewModel.editingPackage.collectAsStateWithLifecycle()
                val exercises by viewModel.exercises.collectAsStateWithLifecycle()
                PackageEditorScreen(
                    editingPackage = editingPackage,
                    exercises = exercises,
                    onCreateCustomExercise = viewModel::createCustomExercise,
                    onSave = viewModel::savePackage,
                    onClose = viewModel::closePackageEditor,
                    modifier = Modifier.navigationBarsPadding(),
                )
            }
            }
        }
    }

    if (!authState.isAuthenticated && authState.isOfflineMode && !hasSeenWelcome && !showSplash) {
        WelcomeNameDialog(
            onSave = viewModel::saveUserName,
            onSkip = viewModel::dismissWelcome,
        )
    }

    AnimatedVisibility(
        visible = showSplash,
        exit = fadeOut(animationSpec = tween(durationMillis = 420)) +
            scaleOut(targetScale = 1.04f, animationSpec = tween(durationMillis = 420)),
    ) {
        SplashLoadingScreen()
    }
}

@Composable
private fun LiquidGlassBottomBar(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = BottomNavItems.indexOfFirst { it.tab == currentTab }.coerceAtLeast(0)
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .shadow(
                elevation = 20.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = Color.Black,
                spotColor = ElectricPurple,
            ),
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
    ) {
        Box(
            modifier = Modifier
                .background(BottomBarBackgroundBrush)
                .padding(6.dp),
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(56.dp)) {
                val tabWidth = maxWidth / BottomNavItems.size
                val tabWidthPx = with(density) { tabWidth.toPx() }
                val targetTranslationX = (if (isRtl) -1f else 1f) * tabWidthPx * selectedIndex
                val animatedTranslationX by animateFloatAsState(
                    targetValue = targetTranslationX,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "liquid_glass_pill_tx",
                )

                // GPU-accelerated sliding Liquid Glass Active Pill (zero relayout)
                Box(
                    modifier = Modifier
                        .graphicsLayer { translationX = animatedTranslationX }
                        .width(tabWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(22.dp))
                        .background(BottomBarPillBrush)
                        .border(
                            width = 1.dp,
                            color = Color(0x59E9D5FF),
                            shape = RoundedCornerShape(22.dp),
                        ),
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BottomNavItems.forEach { item ->
                        val selected = item.tab == currentTab
                        val interactionSource = remember { MutableInteractionSource() }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                ) {
                                    if (!selected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectTab(item.tab)
                                    }
                                }
                                .testTag(item.testTag),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.tab.label,
                                tint = if (selected) TextPrimary else Color(0xB3E9D5FF),
                                modifier = Modifier.size(21.dp),
                            )
                            Text(
                                text = item.tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) TextPrimary else Color(0xB3E9D5FF),
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}
