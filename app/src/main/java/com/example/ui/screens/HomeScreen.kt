package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.core.utils.DateStreakUtils
import com.example.ui.AuthUiState
import com.example.ui.CloudSyncUiState
import com.example.ui.HomeUiState
import com.example.ui.components.AppCard
import com.example.ui.components.PurpleGradientButton
import com.example.ui.components.QuickMetricTile
import com.example.ui.components.fitPulseTextFieldColors
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardHover
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.Lavender
import com.example.ui.theme.LavenderSoft
import com.example.ui.theme.MagentaPink
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RestBlue
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VividPurple

private val AvatarBorderBrush = Brush.linearGradient(listOf(ElectricPurple, MagentaPink))
private val StreakHeroGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFF170E2E), Color(0xFF261147), Color(0xFF3B1566)),
)
private val TodayDoneBarBrush = Brush.verticalGradient(listOf(VividPurple, MagentaPink))
private val ActiveDayBarBrush = Brush.verticalGradient(listOf(VividPurple, ElectricPurple))
private val RestDayBarBrush = Brush.verticalGradient(listOf(RestBlue.copy(0.6f), RestBlue.copy(0.3f)))
private val EmptyDayBarBrush = Brush.verticalGradient(listOf(CardBorder, CardBorder.copy(0.6f)))

private val QuickReminderHours = listOf(
    10 to "10 صباحًا",
    14 to "2 ظهرًا (منتصف اليوم)",
    17 to "5 عصرًا",
    20 to "8 مساءً",
)

@Composable
fun HomeScreen(
    userName: String,
    todayIso: String,
    homeState: HomeUiState,
    authState: AuthUiState,
    syncState: CloudSyncUiState,
    reminderEnabled: Boolean,
    reminderHour: Int,
    reminderMinute: Int,
    onStartWorkoutClick: () -> Unit,
    onOpenProfileClick: () -> Unit,
    onUpdateReminderSettings: (Boolean, Int, Int) -> Unit,
    onTestReminderNow: () -> Unit,
    onTestTimerSoundNow: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenAuth: () -> Unit,
    onSignOut: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val initials = remember(userName) {
        val trimmed = userName.trim()
        if (trimmed.isEmpty()) "FP" else trimmed.take(2)
    }
    val todayFullDateText = remember(todayIso) { DateStreakUtils.arabicDateFull(todayIso) }
    val todayDayText = remember(todayIso) { DateStreakUtils.arabicDayFull(todayIso) }

    var showNotificationsDialog by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val todayMusclesPreview = remember(homeState.todayMuscles) { homeState.todayMuscles.take(3) }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "home_header", contentType = "home_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenProfileClick()
                        }
                        .testTag("edit_name_button"),
                ) {
                    Box {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(AvatarBorderBrush, RoundedCornerShape(16.dp))
                                .padding(2.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(CardSurface, RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Lavender,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .align(Alignment.BottomEnd)
                                .background(SuccessGreen, CircleShape)
                                .border(2.dp, ObsidianBg, CircleShape),
                        )
                    }
                    Column {
                        Text(
                            text = "صباح النشاط والقوة ⚡",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Text(
                            text = if (userName.isNotBlank()) "أهلاً يا كابتن $userName" else "أهلاً يا كابتن",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (authState.isAuthenticated) {
                                    onSyncNow()
                                } else {
                                    onOpenAuth()
                                }
                            }
                            .testTag("cloud_sync_button"),
                        shape = RoundedCornerShape(14.dp),
                        color = CardSurface,
                        border = BorderStroke(
                            1.dp,
                            if (authState.isAuthenticated) SuccessGreen.copy(alpha = 0.45f) else CardBorder,
                        ),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (syncState.isSyncing) {
                                CircularProgressIndicator(
                                    color = VividPurple,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = if (authState.isAuthenticated) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                    contentDescription = if (authState.isAuthenticated) "مزامنة السحابة" else "تسجيل الدخول للمزامنة",
                                    tint = if (authState.isAuthenticated) SuccessGreen else LavenderSoft,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    Box {
                        Surface(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showNotificationsDialog = true
                                }
                                .testTag("notifications_settings_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = CardSurface,
                            border = BorderStroke(1.dp, CardBorder),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Notifications,
                                    contentDescription = "إعدادات الإشعارات والحساب",
                                    tint = Lavender,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                        if (reminderEnabled) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .align(Alignment.TopEnd)
                                    .padding(top = 1.dp, end = 1.dp)
                                    .background(MagentaPink, CircleShape),
                            )
                        }
                    }
                }
            }
        }

        item(key = "home_streak_hero", contentType = "home_streak_hero") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .drawWithCache {
                        val heroGlow = Brush.radialGradient(
                            colors = listOf(VividPurple.copy(alpha = 0.35f), Color.Transparent),
                            center = Offset(size.width * 0.15f, size.height * 0.1f),
                            radius = (size.maxDimension * 0.5f).coerceAtLeast(1f),
                        )
                        onDrawBehind {
                            drawCircle(brush = heroGlow)
                        }
                    },
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, VividPurple.copy(alpha = 0.38f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StreakHeroGradient)
                        .padding(18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .background(Color.White.copy(alpha = 0.10f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = "🔥 سلسلة التزام متواصلة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Lavender,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = homeState.streak.toString(),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = if (homeState.streak == 1) "يوم بدون انقطاع" else "أيام بدون انقطاع",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFE9D5FF),
                                    modifier = Modifier.padding(bottom = 5.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (homeState.isTodayRestWithoutSets) {
                                    "اليوم يوم راحة • سلسلة التزامك محفوظة"
                                } else {
                                    "إجمالي أيام تمرينك: ${homeState.totalWorkoutDays} يوم حتى الآن"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFD8B4FE).copy(alpha = 0.8f),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Surface(
                            modifier = Modifier.size(64.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(text = "🏆", fontSize = 22.sp)
                                Text(
                                    text = "مستوى ${homeState.userLevel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Lavender,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "home_today_target", contentType = "home_today_target") {
            AppCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .background(VividPurple.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "جدول اليوم • $todayDayText",
                            style = MaterialTheme.typography.labelMedium,
                            color = VividPurple,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = if (homeState.todayExercisesCount > 0) {
                            "${homeState.todayExercisesCount * 10} دقيقة • ${homeState.todayExercisesCount} تمارين"
                        } else {
                            "ابدأ جلستك اليوم"
                        },
                        style = MaterialTheme.typography.bodyMedium.merge(TabularNumberStyle),
                        color = TextSecondary,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = homeState.todayTargetTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                        Text(
                            text = todayFullDateText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF23133D),
                        border = BorderStroke(1.dp, VividPurple.copy(alpha = 0.35f)),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = "💪", fontSize = 22.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    todayMusclesPreview.forEach { muscleLabel ->
                        Box(
                            modifier = Modifier
                                .background(ObsidianBg, RoundedCornerShape(12.dp))
                                .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = muscleLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFE9D5FF),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                PurpleGradientButton(
                    text = "ابدأ التمرين الآن",
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    onClick = onStartWorkoutClick,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "home_start_now_button",
                )
            }
        }

        item(key = "home_quick_metrics", contentType = "home_quick_metrics") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickMetricTile(
                    emoji = "🔥",
                    value = homeState.estimatedCalories.toString(),
                    label = "سعرة تقديرية",
                    modifier = Modifier.weight(1f),
                )
                QuickMetricTile(
                    emoji = "🏋️",
                    value = homeState.totalVolumeText,
                    label = "كجم مرفوعة",
                    modifier = Modifier.weight(1f),
                )
                QuickMetricTile(
                    emoji = "⏱️",
                    value = homeState.weeklyHoursText,
                    label = "ساعة/أسبوع",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item(key = "home_weekly_activity", contentType = "home_weekly_activity") {
            AppCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "نشاط الأسبوع",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "${homeState.activeWeekDays} / 6 أيام",
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                        color = Lavender,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    homeState.dailyBars.forEach { bar ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(68.dp)
                                    .background(ObsidianBg, RoundedCornerShape(12.dp))
                                    .then(
                                        if (bar.isToday) {
                                            Modifier.border(1.dp, VividPurple.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(4.dp),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(bar.fillRatio)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            brush = when {
                                                bar.isToday && bar.volumeKg > 0.0 -> TodayDoneBarBrush
                                                bar.volumeKg > 0.0 -> ActiveDayBarBrush
                                                bar.isRest -> RestDayBarBrush
                                                else -> EmptyDayBarBrush
                                            }
                                        ),
                                )
                            }
                            Text(
                                text = bar.dayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (bar.isToday) VividPurple else TextSecondary,
                                fontWeight = if (bar.isToday) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsDialog) {
        NotificationsAndBackupDialog(
            authState = authState,
            syncState = syncState,
            reminderEnabled = reminderEnabled,
            reminderHour = reminderHour,
            reminderMinute = reminderMinute,
            onSaveReminder = onUpdateReminderSettings,
            onTestReminderNow = onTestReminderNow,
            onTestTimerSoundNow = onTestTimerSoundNow,
            onSyncNow = onSyncNow,
            onOpenAuth = {
                showNotificationsDialog = false
                onOpenAuth()
            },
            onSignOut = {
                showNotificationsDialog = false
                onSignOut()
            },
            onExportBackup = {
                showNotificationsDialog = false
                onExportBackup()
            },
            onImportBackup = {
                showNotificationsDialog = false
                onImportBackup()
            },
            onDismiss = { showNotificationsDialog = false },
        )
    }
}

@Composable
fun WelcomeNameDialog(
    onSave: (String) -> Unit,
    onSkip: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onSkip,
        containerColor = CardSurface,
        title = {
            Text(
                text = "أهلاً بك في FitPulse",
                style = MaterialTheme.typography.titleLarge,
                color = Lavender,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "تطبيقك الأوفلاين لتتبع تمارين الجيم ومؤقت الراحة على شاشة القفل. تحب نناديك بإيه يا كابتن؟",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("اكتب اسمك (مثلاً: أحمد)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("welcome_name_input"),
                    colors = fitPulseTextFieldColors(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name) },
                modifier = Modifier.testTag("welcome_save_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VividPurple,
                    contentColor = TextPrimary,
                ),
            ) {
                Text("يلا نبدأ", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onSkip) {
                Text("تخطي", color = TextSecondary)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationsAndBackupDialog(
    authState: AuthUiState,
    syncState: CloudSyncUiState,
    reminderEnabled: Boolean,
    reminderHour: Int,
    reminderMinute: Int,
    onSaveReminder: (Boolean, Int, Int) -> Unit,
    onTestReminderNow: () -> Unit,
    onTestTimerSoundNow: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenAuth: () -> Unit,
    onSignOut: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onDismiss: () -> Unit,
) {
    var enabled by remember(reminderEnabled) { mutableStateOf(reminderEnabled) }
    var selectedHour by remember(reminderHour) { mutableIntStateOf(reminderHour) }
    var selectedMinute by remember(reminderMinute) { mutableIntStateOf(reminderMinute) }
    var showCustomTimePicker by remember { mutableStateOf(false) }

    val formattedTime = remember(selectedHour, selectedMinute) {
        val period = if (selectedHour < 12) "ص" else "م"
        val hour12 = when (val h = selectedHour % 12) {
            0 -> 12
            else -> h
        }
        val minStr = if (selectedMinute < 10) "0$selectedMinute" else "$selectedMinute"
        "$hour12:$minStr $period"
    }
    val isCustomTimeSelected = QuickReminderHours.none { it.first == selectedHour && selectedMinute == 0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = { Text("الحساب والمزامنة والإشعارات", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, CardBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (authState.isAuthenticated) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = if (authState.isAuthenticated) SuccessGreen else Lavender,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (authState.isAuthenticated) "متصل بحسابك السحابي" else "الوضع المحلي (أوفلاين)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                )
                                Text(
                                    text = if (authState.isAuthenticated) {
                                        authState.email.ifBlank { "جلسة نشطة" }
                                    } else {
                                        "سجّل دخولك لمزامنة تمارينك عبر السحابة"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                        }

                        if (authState.isAuthenticated) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Button(
                                    onClick = onSyncNow,
                                    enabled = !syncState.isSyncing,
                                    modifier = Modifier.weight(1f).testTag("dialog_sync_now_button"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VividPurple,
                                        contentColor = TextPrimary,
                                    ),
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                ) {
                                    Icon(Icons.Outlined.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (syncState.isSyncing) "جاري المزامنة..." else "مزامنة الآن", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = onSignOut,
                                    modifier = Modifier.weight(1f).testTag("dialog_sign_out_button"),
                                    border = BorderStroke(1.dp, CardBorder),
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, tint = LavenderSoft, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تسجيل الخروج", style = MaterialTheme.typography.labelMedium, color = LavenderSoft)
                                }
                            }
                        } else {
                            Button(
                                onClick = onOpenAuth,
                                modifier = Modifier.fillMaxWidth().testTag("dialog_sign_in_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VividPurple,
                                    contentColor = TextPrimary,
                                ),
                                contentPadding = PaddingValues(vertical = 9.dp),
                            ) {
                                Text("تسجيل الدخول / إنشاء حساب", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("تذكير التمرين اليومي", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("يذكّرك بالتمرين لو مسجلتش جلسة النهاردة", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = {
                            enabled = it
                            onSaveReminder(it, selectedHour, selectedMinute)
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = TextPrimary, checkedTrackColor = VividPurple),
                    )
                }

                if (enabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("موعد التذكير اليومي:", style = MaterialTheme.typography.labelMedium, color = Lavender)
                            Box(
                                modifier = Modifier
                                    .background(VividPurple.copy(alpha = 0.22f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = formattedTime,
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        QuickReminderHours.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                pair.forEach { (hour, label) ->
                                    val selected = selectedHour == hour && selectedMinute == 0
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                selectedHour = hour
                                                selectedMinute = 0
                                                onSaveReminder(true, hour, 0)
                                            },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) VividPurple.copy(alpha = 0.28f) else ObsidianBg,
                                        border = BorderStroke(1.dp, if (selected) VividPurple else CardBorder),
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) TextPrimary else LavenderSoft,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showCustomTimePicker = true }
                                .testTag("custom_reminder_time_button"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isCustomTimeSelected) VividPurple.copy(alpha = 0.28f) else ElevatedSurface,
                            border = BorderStroke(
                                1.dp,
                                if (isCustomTimeSelected) VividPurple else Lavender.copy(alpha = 0.4f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AccessTime,
                                    contentDescription = null,
                                    tint = LavenderSoft,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isCustomTimeSelected) {
                                        "وقت مخصص: $formattedTime (اضغط للتعديل)"
                                    } else {
                                        "تحديد وقت مخصص (ساعة ودقيقة)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onTestReminderNow,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, VividPurple.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    ) {
                        Text("تجربة التذكير", style = MaterialTheme.typography.labelSmall, color = Lavender)
                    }
                    OutlinedButton(
                        onClick = onTestTimerSoundNow,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, MagentaPink.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                            contentDescription = null,
                            tint = MagentaPink,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("صوت المؤقت", style = MaterialTheme.typography.labelSmall, color = MagentaPink)
                    }
                }

                Spacer(Modifier.height(2.dp))
                Text("النسخ الاحتياطي المحلي (JSON)", style = MaterialTheme.typography.labelMedium, color = Lavender)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onExportBackup,
                        modifier = Modifier.weight(1f).testTag("export_backup_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = CardHover, contentColor = TextPrimary),
                        contentPadding = PaddingValues(vertical = 10.dp),
                    ) {
                        Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تصدير", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = onImportBackup,
                        modifier = Modifier.weight(1f).testTag("import_backup_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = CardHover, contentColor = TextPrimary),
                        contentPadding = PaddingValues(vertical = 10.dp),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, tint = RestBlue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("استيراد", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("تم", color = Lavender, fontWeight = FontWeight.Bold)
            }
        },
    )

    if (showCustomTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = selectedHour,
            initialMinute = selectedMinute,
            is24Hour = false,
        )
        AlertDialog(
            onDismissRequest = { showCustomTimePicker = false },
            containerColor = CardSurface,
            title = { Text("اختر موعد التذكير", color = TextPrimary) },
            text = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TimePicker(
                            state = timePickerState,
                            colors = TimePickerDefaults.colors(
                                clockDialColor = ObsidianBg,
                                clockDialSelectedContentColor = TextPrimary,
                                clockDialUnselectedContentColor = LavenderSoft,
                                selectorColor = VividPurple,
                                periodSelectorBorderColor = Lavender.copy(alpha = 0.4f),
                                periodSelectorSelectedContainerColor = VividPurple,
                                periodSelectorUnselectedContainerColor = ObsidianBg,
                                periodSelectorSelectedContentColor = TextPrimary,
                                periodSelectorUnselectedContentColor = LavenderSoft,
                                timeSelectorSelectedContainerColor = VividPurple.copy(alpha = 0.35f),
                                timeSelectorUnselectedContainerColor = ObsidianBg,
                                timeSelectorSelectedContentColor = TextPrimary,
                                timeSelectorUnselectedContentColor = LavenderSoft,
                            ),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedHour = timePickerState.hour
                        selectedMinute = timePickerState.minute
                        onSaveReminder(true, timePickerState.hour, timePickerState.minute)
                        showCustomTimePicker = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VividPurple,
                        contentColor = TextPrimary,
                    ),
                ) {
                    Text("حفظ الموعد", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomTimePicker = false }) {
                    Text("إلغاء", color = TextSecondary)
                }
            },
        )
    }
}
