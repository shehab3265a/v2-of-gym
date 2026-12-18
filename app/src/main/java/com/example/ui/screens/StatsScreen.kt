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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.utils.BodyStatsCalculator
import com.example.core.utils.BodyStatsUiState
import com.example.core.utils.BodyTrendType
import com.example.core.utils.DateStreakUtils
import com.example.core.utils.WorkoutSetType
import com.example.ui.StatsUiState
import com.example.ui.components.AppCard
import com.example.ui.components.ScreenHeader
import com.example.ui.components.fitPulseTextFieldColors
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedDim
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.Lavender
import com.example.ui.theme.LavenderSoft
import com.example.ui.theme.MagentaPink
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.RestBlue
import com.example.ui.theme.RestBlueDim
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenDim
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VividPurple

private val CurrentWeekBarBrush = Brush.verticalGradient(listOf(MagentaPink, VividPurple, ElectricPurple))
private val PastWeekBarBrush = Brush.verticalGradient(listOf(VividPurple, Color(0xFF4C1D95)))
private val EmptyWeekBarBrush = Brush.verticalGradient(listOf(CardBorder, CardBorder.copy(0.5f)))
private val BarTopShape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)

@Composable
fun StatsScreen(
    statsState: StatsUiState,
    bodyStats: BodyStatsUiState,
    onSaveBodyMeasurement: (
        weightKg: Double,
        fatPercent: Double,
        muscleMassKg: Double?,
        heightCm: Double?,
        chestCm: Double?,
        waistCm: Double?,
        armCm: Double?,
        thighCm: Double?,
        notes: String?,
    ) -> Unit,
    onDeleteBodyMeasurement: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val workoutSessions = statsState.workoutSessions
    var selectedSessionDate by remember(workoutSessions) {
        mutableStateOf(workoutSessions.firstOrNull()?.date)
    }
    val selectedSession = remember(workoutSessions, selectedSessionDate) {
        workoutSessions.firstOrNull { it.date == selectedSessionDate }
            ?: workoutSessions.firstOrNull()
    }

    var showEditBodyDialog by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val historyPreview = remember(bodyStats.history) { bodyStats.history.take(5) }
    val topPrRows = remember(statsState.topPRs) { statsState.topPRs.chunked(2) }

    val trendAccentColor = when (bodyStats.trendType) {
        BodyTrendType.LEAN_GAIN, BodyTrendType.CUTTING -> SuccessGreen
        BodyTrendType.WEIGHT_GAIN -> MagentaPink
        BodyTrendType.WEIGHT_LOSS -> RestBlue
        BodyTrendType.STABLE, BodyTrendType.NEEDS_MORE_DATA -> Lavender
    }
    val trendBgColor = when (bodyStats.trendType) {
        BodyTrendType.LEAN_GAIN, BodyTrendType.CUTTING -> SuccessGreenDim
        BodyTrendType.WEIGHT_GAIN -> DangerRedDim
        BodyTrendType.WEIGHT_LOSS -> RestBlueDim
        BodyTrendType.STABLE, BodyTrendType.NEEDS_MORE_DATA -> VividPurple.copy(alpha = 0.16f)
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp)
            .testTag("stats_lazy_column"),
        contentPadding = PaddingValues(top = 10.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "stats_header", contentType = "stats_header") {
            ScreenHeader(
                title = "الإحصائيات والتطور",
                subtitle = "متابعة الأوزان والقياسات البدنية الكاملة للمتدرب",
            )
        }

        // Full Trainee Body Statistics & Increase/Decrease Progress Card
        item(key = "stats_body_metrics", contentType = "stats_body_metrics") {
            AppCard(
                highlighted = true,
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "إحصائية المتدرب الكاملة",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = if (bodyStats.entriesCount > 0) {
                                "${bodyStats.entriesCount} قياسات مسجلة"
                            } else {
                                "ابدأ بتسجيل أول قياس لمتابعة الزيادة والنقصان"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showEditBodyDialog = true
                            }
                            .testTag("add_body_measurement_button"),
                        shape = RoundedCornerShape(12.dp),
                        color = VividPurple.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, VividPurple.copy(alpha = 0.6f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(15.dp))
                            Text("تسجيل قياس", style = MaterialTheme.typography.labelSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Automatic Increase / Decrease Trend Verdict
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = trendBgColor,
                    border = BorderStroke(1.dp, trendAccentColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("body_trend_verdict"),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(
                            text = bodyStats.trendTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = trendAccentColor,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = bodyStats.trendDescription,
                            style = MaterialTheme.typography.labelSmall,
                            color = LavenderSoft,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Row 1: Weight & Body Fat %
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BodyStatMetricTile(
                        title = "الوزن الحالي",
                        value = DateStreakUtils.formatWeight(bodyStats.currentWeightKg),
                        unit = "كجم",
                        delta = bodyStats.weightDeltaPrev,
                        deltaUnit = "كجم",
                        positiveIsGood = null,
                        onClick = { showEditBodyDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("body_weight_card"),
                    )
                    BodyStatMetricTile(
                        title = "نسبة الدهون",
                        value = DateStreakUtils.formatWeight(bodyStats.currentFatPercent),
                        unit = "%",
                        delta = bodyStats.fatDeltaPrev,
                        deltaUnit = "%",
                        positiveIsGood = false,
                        onClick = { showEditBodyDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("body_fat_card"),
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Row 2: Muscle / Lean Mass & Fat Mass (or BMI)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BodyStatMetricTile(
                        title = if (bodyStats.isMeasuredMuscle) "الكتلة العضلية" else "الكتلة الصافية",
                        value = DateStreakUtils.formatWeight(bodyStats.currentMuscleMassKg),
                        unit = "كجم",
                        delta = bodyStats.muscleDeltaPrev,
                        deltaUnit = "كجم",
                        positiveIsGood = true,
                        onClick = { showEditBodyDialog = true },
                        modifier = Modifier.weight(1f),
                    )

                    if (bodyStats.bmi != null) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { showEditBodyDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianBg,
                            border = BorderStroke(1.dp, CardBorder),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("مؤشر الكتلة (BMI)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = DateStreakUtils.formatWeight(bodyStats.bmi),
                                        style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle),
                                        color = TextPrimary,
                                        fontWeight = FontWeight.ExtraBold,
                                    )
                                    Text(
                                        text = bodyStats.bmiLabel.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Lavender,
                                        modifier = Modifier.padding(bottom = 2.dp),
                                    )
                                }
                                Text(
                                    text = "الطول: ${DateStreakUtils.formatWeight(bodyStats.currentHeightCm ?: 0.0)} سم",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                    } else {
                        BodyStatMetricTile(
                            title = "كتلة الدهون",
                            value = DateStreakUtils.formatWeight(bodyStats.currentFatMassKg),
                            unit = "كجم",
                            delta = null,
                            deltaUnit = "كجم",
                            positiveIsGood = false,
                            onClick = { showEditBodyDialog = true },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Circumferences strip if any recorded
                val hasCircumferences = bodyStats.chestCm != null ||
                    bodyStats.waistCm != null ||
                    bodyStats.armCm != null ||
                    bodyStats.thighCm != null
                if (hasCircumferences) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircumferenceChip("الصدر", bodyStats.chestCm, bodyStats.chestDeltaPrev, Modifier.weight(1f))
                        CircumferenceChip("الخصر", bodyStats.waistCm, bodyStats.waistDeltaPrev, Modifier.weight(1f))
                        CircumferenceChip("الذراع", bodyStats.armCm, bodyStats.armDeltaPrev, Modifier.weight(1f))
                        CircumferenceChip("الفخذ", bodyStats.thighCm, bodyStats.thighDeltaPrev, Modifier.weight(1f))
                    }
                }

                // Overall total change from first measurement (when >= 2 readings exist)
                if (bodyStats.weightDeltaTotal != null && bodyStats.fatDeltaTotal != null) {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = CardBorder.copy(alpha = 0.6f), thickness = 1.dp)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "التغير الإجمالي من أول قياس:",
                            style = MaterialTheme.typography.labelSmall,
                            color = LavenderSoft,
                        )
                        Text(
                            text = "وزن ${BodyStatsCalculator.formatSignedDelta(bodyStats.weightDeltaTotal, "كجم")} • دهون ${BodyStatsCalculator.formatSignedDelta(bodyStats.fatDeltaTotal, "%")}",
                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                // Body Measurement History Log (if >= 1 entry)
                if (bodyStats.history.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = CardBorder.copy(alpha = 0.6f), thickness = 1.dp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "سجل قياسات المتدرب (${bodyStats.history.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = LavenderSoft,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        historyPreview.forEach { entry ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, CardBorder),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.arabicDate,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Lavender,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = buildString {
                                                append("${DateStreakUtils.formatWeight(entry.weightKg)} كجم • دهون ${DateStreakUtils.formatWeight(entry.bodyFatPercent)}% • عضل ${DateStreakUtils.formatWeight(entry.muscleMassKg)} كجم")
                                                entry.waistCm?.let { append(" • خصر ${DateStreakUtils.formatWeight(it)}") }
                                            },
                                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                            color = TextPrimary,
                                        )
                                        if (entry.weightDeltaPrev != null || entry.fatDeltaPrev != null) {
                                            val deltaText = listOfNotNull(
                                                entry.weightDeltaPrev?.let { "وزن ${BodyStatsCalculator.formatSignedDelta(it, "كجم")}" },
                                                entry.fatDeltaPrev?.let { "دهون ${BodyStatsCalculator.formatSignedDelta(it, "%")}" },
                                            ).joinToString(" | ")
                                            Text(
                                                text = deltaText,
                                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                                color = TextSecondary,
                                            )
                                        }
                                        if (!entry.notes.isNullOrBlank()) {
                                            Text(
                                                text = "ملاحظة: ${entry.notes}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = LavenderSoft,
                                            )
                                        }
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onDeleteBodyMeasurement(entry.id) }
                                            .testTag("delete_body_entry_${entry.id}"),
                                        shape = RoundedCornerShape(8.dp),
                                        color = DangerRedDim,
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "حذف القياس",
                                                tint = DangerRed,
                                                modifier = Modifier.size(15.dp),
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

        // 6-Week Volume Bar Chart
        item(key = "stats_volume_chart", contentType = "stats_volume_chart") {
            AppCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("تطور حجم الأوزان (Volume)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("آخر 6 أسابيع بالطن", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Box(
                        modifier = Modifier
                            .background(VividPurple.copy(0.2f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "${statsState.thisWeekTonsFormatted}t هذا الأسبوع",
                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                            color = VividPurple,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    statsState.sixWeeksBars.forEach { bar ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Text(
                                text = bar.volumeText,
                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                color = if (bar.isCurrent) MagentaPink else TextMuted,
                                fontWeight = if (bar.isCurrent) FontWeight.Bold else FontWeight.Medium,
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                val barFraction = if (bar.volumeKg > 0.0) bar.ratio.coerceAtLeast(0.18f) else 0.12f
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(barFraction)
                                        .clip(BarTopShape)
                                        .background(
                                            brush = when {
                                                bar.isCurrent -> CurrentWeekBarBrush
                                                bar.volumeKg > 0.0 -> PastWeekBarBrush
                                                else -> EmptyWeekBarBrush
                                            }
                                        ),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = bar.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (bar.isCurrent) TextPrimary else TextMuted,
                                fontWeight = if (bar.isCurrent) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }

        // Personal Records (PRs)
        item(key = "stats_prs", contentType = "stats_prs") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("الأرقام القياسية (PRs)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                if (statsState.topPRs.isEmpty()) {
                    AppCard(contentPadding = PaddingValues(14.dp)) {
                        Text(
                            text = "أكمل أول مجموعة بأوزانك لتسجيل أرقامك القياسية تلقائيًا هنا 🏅",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                } else {
                    topPrRows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEachIndexed { idx, pr ->
                                AppCard(
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(14.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = pr.exerciseName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Spacer(Modifier.height(3.dp))
                                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = pr.formattedWeight,
                                                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                                    color = TextPrimary,
                                                    fontWeight = FontWeight.Black,
                                                )
                                                Text("كجم", style = MaterialTheme.typography.labelSmall, color = Lavender)
                                            }
                                        }
                                        Text(text = if (idx == 0) "🏅" else "🔥", fontSize = 18.sp)
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Workout History Archive Header + Day Selector
        item(key = "stats_archive_header", contentType = "stats_archive_header") {
            AppCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("أرشيف الأيام السابقة", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("يعرض فقط الأيام التي تمرنت فيها", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Box(
                        modifier = Modifier
                            .background(VividPurple.copy(0.2f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text("سجل الأوزان", style = MaterialTheme.typography.labelSmall, color = Lavender)
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (workoutSessions.isEmpty()) {
                    Text(
                        text = "لا توجد جلسات مكتملة مسجلة بعد. ابدأ تمرين اليوم وسيظهر سجلك هنا.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            items = workoutSessions,
                            key = { it.date },
                            contentType = { "history_day_chip" },
                        ) { session ->
                            val active = session.date == selectedSession?.date
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedSessionDate = session.date
                                    }
                                    .testTag("history_day_${session.date}"),
                                shape = RoundedCornerShape(16.dp),
                                color = if (active) VividPurple else ObsidianBg,
                                border = BorderStroke(1.dp, if (active) VividPurple else CardBorder),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                    Text(
                                        text = session.shortSlashAndDay,
                                        style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = session.primaryMuscleArabic,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) Color.White else Lavender,
                                    )
                                }
                            }
                        }
                    }

                    selectedSession?.let { session ->
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = VividPurple.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, VividPurple.copy(alpha = 0.35f)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(session.fullArabicDate, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                    Text("${session.exerciseCount} تمارين • ${session.setCount} مجموعات", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("إجمالي الحجم", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text(
                                        text = "${session.totalVolumeFormatted} كجم",
                                        style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                                        color = Lavender,
                                        fontWeight = FontWeight.Black,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Individual session exercise tables lazily composed
        selectedSession?.let { session ->
            itemsIndexed(
                items = session.exercises,
                key = { _, ex -> "${session.date}_${ex.exerciseName}" },
                contentType = { _, _ -> "session_exercise_card" },
            ) { exIdx, exBreakdown ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, CardBorder),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(VividPurple.copy(0.2f), RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("${exIdx + 1}", style = MaterialTheme.typography.labelSmall, color = VividPurple)
                                }
                                Column {
                                    Text(exBreakdown.exerciseName, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                    Text("${exBreakdown.muscleArabic} • ${exBreakdown.sets.size} مجموعات", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ObsidianBg,
                                border = BorderStroke(1.dp, VividPurple.copy(0.35f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text("أعلى وزن", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                    Text(
                                        text = "${exBreakdown.maxWeightFormatted} كجم",
                                        style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                        color = Lavender,
                                        fontWeight = FontWeight.Black,
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianBg,
                            border = BorderStroke(1.dp, CardBorder.copy(alpha = 0.7f)),
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(CardSurface)
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Text("المجموعة", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                                    Text("الوزن", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                                    Text("العدات", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                                }
                                var normalCounter = 0
                                exBreakdown.sets.forEach { s ->
                                    val setType = WorkoutSetType.fromStorageKey(s.setType)
                                    if (setType == WorkoutSetType.NORMAL) {
                                        normalCounter += 1
                                    }
                                    val setBadgeText = if (setType.shortCode != null) {
                                        "${setType.shortCode} • ${setType.arabicShort}"
                                    } else {
                                        "#$normalCounter"
                                    }
                                    val isPeak = s.weightKg == exBreakdown.maxWeightKg && exBreakdown.maxWeightKg > 0.0
                                    HorizontalDivider(color = CardBorder.copy(alpha = 0.4f), thickness = 1.dp)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isPeak) VividPurple.copy(0.10f) else Color.Transparent)
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier.weight(1f),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .background(setType.containerColor, RoundedCornerShape(8.dp))
                                                    .border(1.dp, setType.borderColor, RoundedCornerShape(8.dp))
                                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = setBadgeText,
                                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                                    color = setType.contentColor,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${DateStreakUtils.formatWeight(s.weightKg)} كجم ${if (isPeak) "🔥" else ""}",
                                            style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                            color = if (isPeak) TextPrimary else Color(0xFFE9D5FF),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                            textAlign = TextAlign.Center,
                                        )
                                        Text("${s.reps} عدة", style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle), color = TextSecondary, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditBodyDialog) {
        FullBodyMeasurementDialog(
            initialStats = bodyStats,
            onSave = { w, f, muscle, height, chest, waist, arm, thigh, notes ->
                onSaveBodyMeasurement(w, f, muscle, height, chest, waist, arm, thigh, notes)
                showEditBodyDialog = false
            },
            onDismiss = { showEditBodyDialog = false },
        )
    }
}

@Composable
private fun BodyStatMetricTile(
    title: String,
    value: String,
    unit: String,
    delta: Double?,
    deltaUnit: String,
    positiveIsGood: Boolean?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle),
                    color = TextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = Lavender,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            if (delta != null) {
                Spacer(Modifier.height(4.dp))
                val deltaColor = when {
                    kotlin.math.abs(delta) <= 0.05 -> Lavender
                    positiveIsGood == null -> RestBlue
                    (delta > 0 && positiveIsGood) || (delta < 0 && !positiveIsGood) -> SuccessGreen
                    else -> MagentaPink
                }
                Text(
                    text = BodyStatsCalculator.formatSignedDelta(delta, deltaUnit),
                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                    color = deltaColor,
                    fontWeight = FontWeight.Bold,
                )
            } else {
                Spacer(Modifier.height(4.dp))
                Text("اضغط للتسجيل", style = MaterialTheme.typography.labelSmall, color = Lavender.copy(alpha = 0.75f))
            }
        }
    }
}

@Composable
private fun CircumferenceChip(
    label: String,
    valueCm: Double?,
    deltaCm: Double?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(
                text = if (valueCm != null) "${DateStreakUtils.formatWeight(valueCm)} سم" else "—",
                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
            )
            if (deltaCm != null) {
                Text(
                    text = BodyStatsCalculator.formatSignedDelta(deltaCm, ""),
                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                    color = LavenderSoft,
                )
            }
        }
    }
}

@Composable
private fun FullBodyMeasurementDialog(
    initialStats: BodyStatsUiState,
    onSave: (
        weightKg: Double,
        fatPercent: Double,
        muscleMassKg: Double?,
        heightCm: Double?,
        chestCm: Double?,
        waistCm: Double?,
        armCm: Double?,
        thighCm: Double?,
        notes: String?,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var weight by remember { mutableStateOf(DateStreakUtils.formatWeight(initialStats.currentWeightKg)) }
    var fat by remember { mutableStateOf(DateStreakUtils.formatWeight(initialStats.currentFatPercent)) }
    var muscle by remember {
        mutableStateOf(if (initialStats.isMeasuredMuscle) DateStreakUtils.formatWeight(initialStats.currentMuscleMassKg) else "")
    }
    var height by remember { mutableStateOf(initialStats.currentHeightCm?.let(DateStreakUtils::formatWeight).orEmpty()) }
    var chest by remember { mutableStateOf(initialStats.chestCm?.let(DateStreakUtils::formatWeight).orEmpty()) }
    var waist by remember { mutableStateOf(initialStats.waistCm?.let(DateStreakUtils::formatWeight).orEmpty()) }
    var arm by remember { mutableStateOf(initialStats.armCm?.let(DateStreakUtils::formatWeight).orEmpty()) }
    var thigh by remember { mutableStateOf(initialStats.thighCm?.let(DateStreakUtils::formatWeight).orEmpty()) }
    var notes by remember { mutableStateOf("") }

    fun cleanDecimal(input: String, current: String): String {
        val clean = input.filter { it.isDigit() || it == '.' }
        return if (clean.count { it == '.' } <= 1) clean else current
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = {
            Text(
                text = "تسجيل إحصائية المتدرب الكاملة",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.ExtraBold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weight,
                        onValueChange = { weight = cleanDecimal(it, weight) },
                        label = { Text("الوزن (كجم)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("body_input_weight"),
                        colors = fitPulseTextFieldColors(containerColor = ElevatedSurface),
                    )
                    OutlinedTextField(
                        value = fat,
                        onValueChange = { fat = cleanDecimal(it, fat) },
                        label = { Text("الدهون (%)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("body_input_fat"),
                        colors = fitPulseTextFieldColors(containerColor = ElevatedSurface),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = muscle,
                        onValueChange = { muscle = cleanDecimal(it, muscle) },
                        label = { Text("العضلات (كجم)") },
                        placeholder = { Text("اختياري") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        colors = fitPulseTextFieldColors(containerColor = ElevatedSurface),
                    )
                    OutlinedTextField(
                        value = height,
                        onValueChange = { height = cleanDecimal(it, height) },
                        label = { Text("الطول (سم)") },
                        placeholder = { Text("لحساب BMI") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        colors = fitPulseTextFieldColors(containerColor = ElevatedSurface),
                    )
                }

                Text(
                    text = "قياسات الجسم بالمتر (اختياري):",
                    style = MaterialTheme.typography.labelMedium,
                    color = LavenderSoft,
                    fontWeight = FontWeight.Bold,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = chest,
                        onValueChange = { chest = cleanDecimal(it, chest) },
                        label = { Text("الصدر (سم)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        colors = fitPulseTextFieldColors(containerColor = ElevatedSurface),
                    )
                    OutlinedTextField(
                        value = waist,
                        onValueChange = { waist = cleanDecimal(it, waist) },
                        label = { Text("الخصر (سم)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        colors = fitPulseTextFieldColors(containerColor = ElevatedSurface),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = arm,
                        onValueChange = { arm = cleanDecimal(it, arm) },
                        label = { Text("الذراع (سم)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        colors = fitPulseTextFieldColors(containerColor = ElevatedSurface),
                    )
                    OutlinedTextField(
                        value = thigh,
                        onValueChange = { thigh = cleanDecimal(it, thigh) },
                        label = { Text("الفخذ (سم)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        colors = fitPulseTextFieldColors(containerColor = ElevatedSurface),
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات (اختياري)") },
                    placeholder = { Text("مثلاً: بداية فترة التضخيم") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fitPulseTextFieldColors(containerColor = ElevatedSurface),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val w = weight.toDoubleOrNull() ?: initialStats.currentWeightKg
                    val f = fat.toDoubleOrNull() ?: initialStats.currentFatPercent
                    onSave(
                        w,
                        f,
                        muscle.toDoubleOrNull(),
                        height.toDoubleOrNull(),
                        chest.toDoubleOrNull(),
                        waist.toDoubleOrNull(),
                        arm.toDoubleOrNull(),
                        thigh.toDoubleOrNull(),
                        notes,
                    )
                },
                modifier = Modifier.testTag("save_body_measurement_button"),
                colors = ButtonDefaults.buttonColors(containerColor = VividPurple, contentColor = TextPrimary),
            ) {
                Text("حفظ القياس", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = TextSecondary)
            }
        },
    )
}
