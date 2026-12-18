package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.example.core.database.ExerciseAliasEntity
import com.example.core.database.ExerciseEntity
import com.example.core.database.FlatWorkoutSetRow
import com.example.core.utils.DateStreakUtils
import com.example.core.utils.WorkoutSetType
import com.example.ui.ExerciseWorkoutGroup
import com.example.ui.RestTimerState
import com.example.ui.components.AppCard
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.ExerciseDemoBottomSheet
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedDim
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.Lavender
import com.example.ui.theme.LavenderSoft
import com.example.ui.theme.MagentaPink
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RestBlue
import com.example.ui.theme.RestBlueDim
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VividPurple
import kotlinx.coroutines.flow.StateFlow

private val SetRowDoneBg = Color(0xFF0A2A20)
private val SetRowDoneBorder = SuccessGreen.copy(alpha = 0.45f)
private val DashedOutlineColor = VividPurple.copy(alpha = 0.65f)
private val DashedPathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
private val SetInputTextStyle = TextStyle(
    fontFamily = CairoFontFamily,
    fontWeight = FontWeight.ExtraBold,
    fontFeatureSettings = "tnum",
    fontSize = 15.sp,
    color = TextPrimary,
    textAlign = TextAlign.Center,
)

@Composable
fun TimerScreen(
    exerciseGroups: List<ExerciseWorkoutGroup>,
    activeExerciseId: Long?,
    isRestDay: Boolean,
    exercises: List<ExerciseEntity>,
    aliasesByExerciseRowId: Map<Long, List<ExerciseAliasEntity>> = emptyMap(),
    restTimerFlow: StateFlow<RestTimerState>,
    onSelectActiveExercise: (Long) -> Unit,
    onAdjustTimer: (Int) -> Unit,
    onToggleRestRunPause: () -> Unit,
    onResetRestTimer: () -> Unit,
    onToggleRestDay: () -> Unit,
    onAddExerciseToToday: (Long) -> Unit,
    onCreateAndAddExercise: (String, String, String) -> Unit,
    onLinkAliasAndAddToToday: ((ExerciseEntity, String) -> Unit)? = null,
    onAddAlias: ((ExerciseEntity, String) -> Unit)? = null,
    onAddSet: (workoutId: Long, exerciseId: Long) -> Unit,
    onUpdateSet: (FlatWorkoutSetRow, Double, Int) -> Unit,
    onCycleSetType: (FlatWorkoutSetRow) -> Unit,
    onToggleSetDone: (FlatWorkoutSetRow) -> Unit,
    onDeleteSet: (Long) -> Unit,
    onRemoveExercise: (workoutId: Long, exerciseId: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeIndex = remember(exerciseGroups, activeExerciseId) {
        val idx = exerciseGroups.indexOfFirst { it.exerciseId == activeExerciseId }
        if (idx >= 0) idx else 0
    }
    val activeGroup = exerciseGroups.getOrNull(activeIndex)
    val activeExercise = remember(exercises, activeGroup?.exerciseId) {
        exercises.firstOrNull { it.id == activeGroup?.exerciseId }
    }

    var showExercisePicker by remember { mutableStateOf(false) }
    var exercisePendingDelete by remember { mutableStateOf<ExerciseWorkoutGroup?>(null) }
    var demoExercise by remember { mutableStateOf<ExerciseEntity?>(null) }
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp)
            .testTag("timer_lazy_column"),
        contentPadding = PaddingValues(top = 10.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "timer_header", contentType = "timer_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRestDay) "راحة اليوم • التعديل مقفول" else "جلسة نشطة الآن",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isRestDay) RestBlue else MagentaPink,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = activeGroup?.exerciseName ?: "لا يوجد تمرين محدد",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (activeExercise != null) {
                        IconButton(
                            onClick = { demoExercise = activeExercise },
                            modifier = Modifier.testTag("active_exercise_demo_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayCircleFilled,
                                contentDescription = "فيديو التمرين الحالي",
                                tint = Lavender,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleRestDay()
                            }
                            .testTag("today_rest_day_toggle"),
                        shape = RoundedCornerShape(5.dp),
                        color = if (isRestDay) RestBlueDim else CardSurface,
                        border = BorderStroke(1.dp, if (isRestDay) RestBlue else CardBorder),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bedtime,
                            contentDescription = "راحة اليوم",
                            tint = if (isRestDay) RestBlue else TextSecondary,
                            modifier = Modifier.padding(9.dp).size(18.dp),
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, CardBorder),
                    ) {
                        Text(
                            text = if (exerciseGroups.isEmpty()) "تمرين 0 / 0" else "تمرين ${activeIndex + 1} / ${exerciseGroups.size}",
                            style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                            color = Lavender,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }

        item(key = "rest_day_banner", contentType = "rest_day_banner") {
            AnimatedVisibility(visible = isRestDay) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = RestBlueDim,
                    border = BorderStroke(1.dp, RestBlue.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rest_day_locked_banner"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = RestBlue,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "راحة اليوم 🌙",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "تم قفل التعديل على المجموعات للحفاظ على يوم الاستشفاء — اضغط على أيقونة الراحة مرة تانية لفتح التعديل.",
                                style = MaterialTheme.typography.labelSmall,
                                color = LavenderSoft,
                            )
                        }
                    }
                }
            }
        }

        // Circular Glowing Rest Timer Card (collects timer ticks internally)
        item(key = "rest_timer_card", contentType = "rest_timer_card") {
            RestTimerCard(
                timerStateFlow = restTimerFlow,
                onAdjustTimer = onAdjustTimer,
                onToggleRunPause = onToggleRestRunPause,
                onReset = onResetRestTimer,
            )
        }

        // Sets Logger Card (Active Exercise)
        item(key = "active_sets_card", contentType = "active_sets_card") {
            AppCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "تسجيل المجموعات (Sets)",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            if (isRestDay) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "التعديل مقفول",
                                    tint = RestBlue,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Text(
                            text = if (isRestDay) "التعديل مقفول أثناء يوم الراحة" else "اضغط على شارة المجموعة لتغيير نوعها",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isRestDay) RestBlue else TextSecondary,
                        )
                    }
                    val targetReps = activeGroup?.sets?.firstOrNull()?.reps ?: 10
                    Text(
                        text = if (isRestDay) "مقفول (راحة)" else "الهدف: ${activeGroup?.sets?.size ?: 0} × $targetReps",
                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                        color = if (isRestDay) RestBlue else LavenderSoft,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Set Types Legend Strip
                SetTypeLegendRow()

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("النوع", style = MaterialTheme.typography.labelSmall, color = LavenderSoft, modifier = Modifier.weight(1.4f), textAlign = TextAlign.Center)
                    Text("الوزن (كجم)", style = MaterialTheme.typography.labelSmall, color = LavenderSoft, modifier = Modifier.weight(2.2f), textAlign = TextAlign.Center)
                    Text("العدات", style = MaterialTheme.typography.labelSmall, color = LavenderSoft, modifier = Modifier.weight(2.2f), textAlign = TextAlign.Center)
                    Text("تم", style = MaterialTheme.typography.labelSmall, color = LavenderSoft, modifier = Modifier.weight(1.2f), textAlign = TextAlign.Center)
                    Text("حذف", style = MaterialTheme.typography.labelSmall, color = LavenderSoft, modifier = Modifier.weight(1.2f), textAlign = TextAlign.Center)
                }

                HorizontalDivider(color = CardBorder.copy(alpha = 0.6f), thickness = 1.dp)
                Spacer(modifier = Modifier.height(8.dp))

                if (activeGroup == null) {
                    Text(
                        text = if (isRestDay) "راحة اليوم 🌙 — اضغط أيقونة الراحة مجددًا لإعادة فتح التعديل" else "أضف تمرينًا من الأسفل للبدء",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isRestDay) RestBlue else TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        var normalCounter = 0
                        activeGroup.sets.forEach { row ->
                            val setType = WorkoutSetType.fromStorageKey(row.setType)
                            if (setType == WorkoutSetType.NORMAL) {
                                normalCounter += 1
                            }
                            val badgeText = setType.shortCode ?: "#$normalCounter"
                            key(row.id) {
                                ActiveSetRow(
                                    badgeText = badgeText,
                                    setType = setType,
                                    row = row,
                                    isLocked = isRestDay,
                                    onCycleSetType = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onCycleSetType(row)
                                    },
                                    onUpdate = { w, r -> onUpdateSet(row, w, r) },
                                    onToggleDone = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleSetDone(row)
                                    },
                                    onDelete = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onDeleteSet(row.id)
                                    },
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .alpha(if (isRestDay) 0.45f else 1f)
                            .drawWithCache {
                                val radius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                                val stroke = Stroke(width = 1.2.dp.toPx(), pathEffect = DashedPathEffect)
                                val borderCol = if (isRestDay) RestBlue.copy(alpha = 0.5f) else DashedOutlineColor
                                onDrawBehind {
                                    drawRoundRect(
                                        color = borderCol,
                                        cornerRadius = radius,
                                        style = stroke,
                                    )
                                }
                            }
                            .clickable(enabled = !isRestDay) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAddSet(activeGroup.workoutId, activeGroup.exerciseId)
                            }
                            .testTag("add_set_button_${activeGroup.exerciseId}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isRestDay) "🔒 التعديل مقفول — راحة اليوم" else "+ إضافة مجموعة إضافية",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isRestDay) RestBlue else TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Today's Exercises Switcher List Card
        item(key = "today_exercises_switcher", contentType = "today_exercises_switcher") {
            AppCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "تمارين اليوم",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = if (isRestDay) "وضع راحة اليوم مفعل — التعديل مقفول" else "اضغط للتبديل أو احذف أي تمرين من الجلسة",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isRestDay) RestBlue else TextSecondary,
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .alpha(if (isRestDay) 0.45f else 1f)
                            .clickable(enabled = !isRestDay) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showExercisePicker = true
                            }
                            .testTag("today_add_exercise_fab"),
                        shape = RoundedCornerShape(12.dp),
                        color = VividPurple.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, VividPurple.copy(alpha = 0.55f)),
                    ) {
                        Text(
                            text = "+ إضافة تمرين لليوم",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (exerciseGroups.isEmpty()) {
                    Text(
                        text = "لم تضف تمارين لليوم بعد",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        exerciseGroups.forEachIndexed { idx, group ->
                            key(group.exerciseId) {
                                val isCurrent = group.exerciseId == activeGroup?.exerciseId
                                val doneCount = group.sets.count { it.isDone }
                                val totalCount = group.sets.size
                                val allDone = totalCount > 0 && doneCount == totalCount
                                val maxWeight = group.sets.maxOfOrNull { it.weightKg } ?: 0.0

                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectActiveExercise(group.exerciseId)
                                        }
                                        .testTag("daily_exercise_item_${group.exerciseId}"),
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isCurrent) VividPurple.copy(alpha = 0.16f) else ObsidianBg,
                                    border = BorderStroke(1.dp, if (isCurrent) VividPurple else CardBorder),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .background(
                                                            if (isCurrent) VividPurple else CardSurface,
                                                            RoundedCornerShape(7.dp),
                                                        ),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = "${idx + 1}",
                                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                                        color = if (isCurrent) TextPrimary else Lavender,
                                                        fontWeight = FontWeight.ExtraBold,
                                                    )
                                                }
                                                Text(
                                                    text = group.exerciseName,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(
                                                modifier = Modifier.padding(start = 30.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "$doneCount/$totalCount مجموعات ${if (allDone) "✓" else ""}",
                                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                                    color = if (allDone) SuccessGreen else Lavender,
                                                )
                                                Text("•", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                                Text(
                                                    text = "أعلى وزن: ${DateStreakUtils.formatWeight(maxWeight)} كجم",
                                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                                    color = TextSecondary,
                                                )
                                            }
                                        }

                                        Surface(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .alpha(if (isRestDay) 0.4f else 1f)
                                                .clickable(enabled = !isRestDay) { exercisePendingDelete = group }
                                                .testTag("delete_exercise_${group.exerciseId}"),
                                            shape = RoundedCornerShape(10.dp),
                                            color = DangerRedDim,
                                            border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.3f)),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "حذف التمرين",
                                                    tint = DangerRed,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showExercisePicker) {
        ExercisePickerSheet(
            exercises = exercises,
            aliasesByExerciseRowId = aliasesByExerciseRowId,
            onSelectExercise = { ex ->
                showExercisePicker = false
                onAddExerciseToToday(ex.id)
            },
            onCreateExercise = { name, muscle, targetAreas ->
                showExercisePicker = false
                onCreateAndAddExercise(name, muscle, targetAreas)
            },
            onLinkAlias = onLinkAliasAndAddToToday?.let { link ->
                { ex, alias ->
                    showExercisePicker = false
                    link(ex, alias)
                }
            },
            onAddAlias = onAddAlias,
            onDismiss = { showExercisePicker = false },
        )
    }

    demoExercise?.let { target ->
        ExerciseDemoBottomSheet(
            exercise = target,
            aliases = aliasesByExerciseRowId[target.id].orEmpty(),
            onAddAlias = onAddAlias?.let { cb -> { alias -> cb(target, alias) } },
            onDismiss = { demoExercise = null },
        )
    }

    exercisePendingDelete?.let { group ->
        ConfirmActionDialog(
            title = "حذف التمرين",
            message = "هل تريد حذف \"${group.exerciseName}\" وجميع مجموعاته من تمرين اليوم؟",
            onConfirm = {
                onRemoveExercise(group.workoutId, group.exerciseId)
                exercisePendingDelete = null
            },
            onDismiss = { exercisePendingDelete = null },
        )
    }
}

@Composable
private fun SetTypeLegendRow() {
    val legendItems = remember {
        listOf(
            WorkoutSetType.WARMUP to "W",
            WorkoutSetType.NORMAL to "1",
            WorkoutSetType.FAILURE to "F",
            WorkoutSetType.DROPSET to "D",
        )
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBg.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, CardBorder.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("set_type_legend"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            legendItems.forEach { (type, code) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .background(type.containerColor, RoundedCornerShape(6.dp))
                            .border(1.dp, type.borderColor, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = code,
                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                            color = type.contentColor,
                            fontWeight = FontWeight.Black,
                            fontSize = 10.sp,
                        )
                    }
                    Text(
                        text = type.arabicShort,
                        style = MaterialTheme.typography.labelSmall,
                        color = type.contentColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveSetRow(
    badgeText: String,
    setType: WorkoutSetType,
    row: FlatWorkoutSetRow,
    isLocked: Boolean,
    onCycleSetType: () -> Unit,
    onUpdate: (Double, Int) -> Unit,
    onToggleDone: () -> Unit,
    onDelete: () -> Unit,
) {
    var weightText by remember(row.id) { mutableStateOf(DateStreakUtils.formatWeight(row.weightKg)) }
    var repsText by remember(row.id) { mutableStateOf(row.reps.toString()) }
    var weightFocused by remember(row.id) { mutableStateOf(false) }
    var repsFocused by remember(row.id) { mutableStateOf(false) }

    LaunchedEffect(row.weightKg, weightFocused) {
        if (!weightFocused && weightText.toDoubleOrNull() != row.weightKg) {
            weightText = DateStreakUtils.formatWeight(row.weightKg)
        }
    }
    LaunchedEffect(row.reps, repsFocused) {
        if (!repsFocused && repsText.toIntOrNull() != row.reps) {
            repsText = row.reps.toString()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isLocked) 0.65f else 1f)
            .background(
                color = if (row.isDone) SetRowDoneBg else ObsidianBg,
                shape = RoundedCornerShape(16.dp),
            )
            .border(
                width = 1.dp,
                color = if (row.isDone) SetRowDoneBorder else CardBorder,
                shape = RoundedCornerShape(16.dp),
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1.4f)
                .height(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = !isLocked, onClick = onCycleSetType)
                .testTag("set_type_badge_${row.id}"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(setType.containerColor, RoundedCornerShape(10.dp))
                    .border(1.dp, setType.borderColor, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                    color = setType.contentColor,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                )
            }
        }

        CompactSetNumberField(
            value = weightText,
            enabled = !isLocked,
            onValueChange = { next ->
                val clean = next.filter { it.isDigit() || it == '.' }
                if (clean.count { it == '.' } <= 1) {
                    weightText = clean
                    clean.toDoubleOrNull()?.let { w ->
                        onUpdate(w, repsText.toIntOrNull() ?: row.reps)
                    }
                }
            },
            isDecimal = true,
            modifier = Modifier
                .weight(2.2f)
                .padding(horizontal = 3.dp)
                .onFocusChanged { weightFocused = it.isFocused }
                .testTag("set_weight_input_${row.id}"),
        )

        CompactSetNumberField(
            value = repsText,
            enabled = !isLocked,
            onValueChange = { next ->
                val clean = next.filter { it.isDigit() }
                repsText = clean
                clean.toIntOrNull()?.let { r ->
                    onUpdate(weightText.toDoubleOrNull() ?: row.weightKg, r)
                }
            },
            isDecimal = false,
            modifier = Modifier
                .weight(2.2f)
                .padding(horizontal = 3.dp)
                .onFocusChanged { repsFocused = it.isFocused }
                .testTag("set_reps_input_${row.id}"),
        )

        // Larger 40dp touch target for reliable tapping at the gym
        Box(
            modifier = Modifier
                .weight(1.2f)
                .height(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = !isLocked, onClick = onToggleDone)
                .testTag("set_done_toggle_${row.id}"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(
                        color = if (row.isDone) SuccessGreen else ElevatedSurface,
                        shape = RoundedCornerShape(10.dp),
                    )
                    .border(
                        width = 1.dp,
                        color = if (row.isDone) SuccessGreen else Lavender.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(10.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "تأكيد المجموعة",
                    tint = if (row.isDone) TextPrimary else LavenderSoft,
                    modifier = Modifier.size(17.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1.2f)
                .height(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = !isLocked, onClick = onDelete)
                .testTag("delete_set_${row.id}"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(DangerRedDim, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text("✕", color = DangerRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun CompactSetNumberField(
    value: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    isDecimal: Boolean,
    modifier: Modifier = Modifier,
) {
    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = value, selection = TextRange(value.length)))
    }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(value) {
        if (textFieldValue.text != value) {
            textFieldValue = if (isFocused) {
                TextFieldValue(text = value, selection = TextRange(0, value.length))
            } else {
                TextFieldValue(text = value, selection = TextRange(value.length))
            }
        }
    }

    LaunchedEffect(isFocused) {
        if (isFocused) {
            // Delay slightly so Compose's pointer tap cursor placement settles before selecting all digits
            delay(40L)
            val currentText = textFieldValue.text
            if (currentText.isNotEmpty()) {
                textFieldValue = textFieldValue.copy(selection = TextRange(0, currentText.length))
            }
        }
    }

    Box(
        modifier = modifier
            .height(36.dp)
            .background(ElevatedSurface, RoundedCornerShape(10.dp))
            .border(1.dp, Lavender.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicTextField(
            value = textFieldValue,
            onValueChange = { next ->
                val rawText = next.text
                if (rawText == textFieldValue.text) {
                    textFieldValue = next
                } else {
                    val clean = if (isDecimal) {
                        rawText.filter { it.isDigit() || it == '.' }
                    } else {
                        rawText.filter { it.isDigit() }
                    }
                    if (!isDecimal || clean.count { it == '.' } <= 1) {
                        textFieldValue = if (clean == rawText) {
                            next
                        } else {
                            TextFieldValue(text = clean, selection = TextRange(clean.length))
                        }
                        onValueChange(clean)
                    }
                }
            },
            enabled = enabled,
            readOnly = !enabled,
            singleLine = true,
            cursorBrush = SolidColor(VividPurple),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (isDecimal) KeyboardType.Decimal else KeyboardType.Number,
            ),
            textStyle = SetInputTextStyle,
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focusState ->
                    if (focusState.isFocused && !isFocused) {
                        val currentText = textFieldValue.text
                        if (currentText.isNotEmpty()) {
                            textFieldValue = textFieldValue.copy(
                                selection = TextRange(0, currentText.length)
                            )
                        }
                    }
                    isFocused = focusState.isFocused
                },
        )
    }
}
