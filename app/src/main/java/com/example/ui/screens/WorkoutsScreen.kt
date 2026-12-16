package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.dp
import com.example.core.database.ExerciseEntity
import com.example.core.database.PackageWithItems
import com.example.core.utils.DateStreakUtils
import com.example.core.utils.MuscleGroupMeta
import com.example.core.utils.MuscleGroups
import com.example.ui.components.AnatomicalMuscleIcon
import com.example.ui.components.AppCard
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.PurpleGradientButton
import com.example.ui.components.ScreenHeader
import com.example.ui.components.fitPulseTextFieldColors
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardHover
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedDim
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.Lavender
import com.example.ui.theme.LavenderSoft
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VividPurple

private val WorkoutCategories = listOf(
    "all" to "الكل",
    "upper" to "جزء علوي",
    "lower" to "جزء سفلي",
    "arms" to "ذراعين",
    "core" to "بطن",
)

@Composable
fun WorkoutsScreen(
    exercises: List<ExerciseEntity>,
    packages: List<PackageWithItems>,
    onAddExerciseToToday: (Long) -> Unit,
    onCreateExercise: (name: String, muscleGroup: String, sets: Int, reps: Int, weightKg: Double) -> Unit,
    onUpdateExercise: (ExerciseEntity) -> Unit,
    onDeleteExercise: (Long) -> Unit,
    onAddPackageToToday: (Long) -> Unit,
    onCreatePackage: () -> Unit,
    onEditPackage: (PackageWithItems) -> Unit,
    onDeletePackage: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("all") }
    var activeMuscleMeta by remember { mutableStateOf<MuscleGroupMeta?>(null) }
    var packagePendingDelete by remember { mutableStateOf<PackageWithItems?>(null) }

    val exercisesByGroup = remember(exercises) {
        exercises.groupBy { MuscleGroups.normalize(it.muscleGroup) }
    }

    val filteredGroups = remember(selectedCategory, searchQuery, exercisesByGroup) {
        val q = searchQuery.trim().lowercase()
        MuscleGroups.groups.filter { meta ->
            val matchCat = selectedCategory == "all" || meta.category == selectedCategory
            val groupExercises = exercisesByGroup[meta.id].orEmpty()
            val matchSearch = q.isEmpty() ||
                meta.arTitle.lowercase().contains(q) ||
                meta.enTitle.lowercase().contains(q) ||
                groupExercises.any { it.name.lowercase().contains(q) }
            matchCat && matchSearch
        }
    }

    val haptic = LocalHapticFeedback.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp)
            .testTag("workouts_lazy_column"),
        contentPadding = PaddingValues(top = 10.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "مكتبة التمارين",
                subtitle = "اختر المجموعة العضلية لاستعراض التمارين والأوزان",
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("ابحث عن عضلة أو تمرين...") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = LavenderSoft)
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("muscle_search_input"),
                colors = fitPulseTextFieldColors(containerColor = CardSurface),
            )
        }

        item(key = "workouts_filters") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WorkoutCategories.forEach { (catId, label) ->
                    val active = selectedCategory == catId
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedCategory = catId
                            }
                            .testTag("filter_chip_$catId"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) VividPurple else CardSurface,
                        border = BorderStroke(1.dp, if (active) VividPurple else CardBorder),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) TextPrimary else Color(0xFFE9D5FF),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        )
                    }
                }
            }
        }

        items(filteredGroups, key = { it.id }) { meta ->
            val count = exercisesByGroup[meta.id].orEmpty().size
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeMuscleMeta = meta
                    }
                    .testTag("muscle_card_${meta.id}"),
                shape = RoundedCornerShape(24.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, CardBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .border(1.dp, VividPurple.copy(alpha = 0.42f), RoundedCornerShape(15.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            AnatomicalMuscleIcon(
                                muscleGroup = meta.id,
                                size = 64.dp,
                                cornerRadius = 15.dp,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = meta.arTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "${meta.enTitle} • $count تمارين",
                                style = MaterialTheme.typography.bodyMedium.merge(TabularNumberStyle),
                                color = TextSecondary,
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        VividPurple.copy(alpha = 0.20f),
                                        ObsidianBg,
                                    ),
                                ),
                                shape = RoundedCornerShape(12.dp),
                            )
                            .border(1.dp, VividPurple.copy(alpha = 0.38f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = LavenderSoft,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        // Packages section preserved inside Workouts tab!
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "باكدجات التمارين",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Text(
                        text = "أضف خطة كاملة لليوم بضغطة واحدة",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
                Surface(
                    modifier = Modifier
                        .clickable(onClick = onCreatePackage)
                        .testTag("create_package_fab"),
                    shape = RoundedCornerShape(12.dp),
                    color = VividPurple.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, VividPurple.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Lavender, modifier = Modifier.size(16.dp))
                        Text("باكدج جديد", style = MaterialTheme.typography.labelMedium, color = Lavender)
                    }
                }
            }
        }

        items(packages, key = { "pkg_${it.pkg.id}" }) { pkgWithItems ->
            val pkg = pkgWithItems.pkg
            AppCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(pkg.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            if (pkg.isPreset) {
                                Box(
                                    modifier = Modifier
                                        .background(VividPurple.copy(0.2f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                ) {
                                    Text("جاهز", style = MaterialTheme.typography.labelSmall, color = Lavender)
                                }
                            }
                        }
                        if (!pkg.description.isNullOrBlank()) {
                            Text(pkg.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                    if (!pkg.isPreset) {
                        Row {
                            IconButton(onClick = { onEditPackage(pkgWithItems) }) {
                                Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = Lavender, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { packagePendingDelete = pkgWithItems }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "حذف", tint = DangerRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = pkgWithItems.items.joinToString(" • ") {
                        "${it.exercise.name} (${it.item.sets}×${it.item.reps})"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                PurpleGradientButton(
                    text = "إضافة الباكدج لتمارين اليوم",
                    icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                    height = 42.dp,
                    onClick = { onAddPackageToToday(pkg.id) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "add_package_today_${pkg.id}",
                )
            }
        }
    }

    activeMuscleMeta?.let { meta ->
        val groupExercises = exercisesByGroup[meta.id].orEmpty()
        MuscleDetailBottomSheet(
            meta = meta,
            exercises = groupExercises,
            onAddToToday = { ex ->
                activeMuscleMeta = null
                onAddExerciseToToday(ex.id)
            },
            onCreateExercise = { name, sets, reps, weight ->
                onCreateExercise(name, meta.id, sets, reps, weight)
            },
            onUpdateExercise = onUpdateExercise,
            onDeleteExercise = onDeleteExercise,
            onDismiss = { activeMuscleMeta = null },
        )
    }

    packagePendingDelete?.let { target ->
        ConfirmActionDialog(
            title = "حذف الباكدج",
            message = "هل تريد حذف باكدج \"${target.pkg.name}\" نهائيًا؟",
            onConfirm = {
                onDeletePackage(target.pkg.id)
                packagePendingDelete = null
            },
            onDismiss = { packagePendingDelete = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MuscleDetailBottomSheet(
    meta: MuscleGroupMeta,
    exercises: List<ExerciseEntity>,
    onAddToToday: (ExerciseEntity) -> Unit,
    onCreateExercise: (name: String, sets: Int, reps: Int, weightKg: Double) -> Unit,
    onUpdateExercise: (ExerciseEntity) -> Unit,
    onDeleteExercise: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showForm by remember { mutableStateOf(false) }
    var editingExercise by remember { mutableStateOf<ExerciseEntity?>(null) }

    var formName by remember { mutableStateOf("") }
    var formSets by remember { mutableStateOf("3") }
    var formReps by remember { mutableStateOf("12") }
    var formWeight by remember { mutableStateOf("20") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF130D24),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, VividPurple.copy(alpha = 0.42f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnatomicalMuscleIcon(
                            muscleGroup = meta.id,
                            size = 56.dp,
                            cornerRadius = 14.dp,
                        )
                    }
                    Column {
                        Text(meta.arTitle, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text(
                            text = "${exercises.size} تمارين مسجلة",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .size(34.dp)
                        .clickable(onClick = onDismiss),
                    shape = RoundedCornerShape(10.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, CardBorder),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("✕", color = TextSecondary)
                    }
                }
            }

            if (showForm) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, VividPurple.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (editingExercise == null) "إضافة تمرين جديد" else "تعديل بيانات التمرين",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        OutlinedTextField(
                            value = formName,
                            onValueChange = { formName = it },
                            label = { Text("اسم التمرين") },
                            placeholder = { Text("مثلاً: تفتيح بالدمبل") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = fitPulseTextFieldColors(containerColor = ElevatedSurface),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = formSets,
                                onValueChange = { formSets = it.filter(Char::isDigit) },
                                label = { Text("مجموعات") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                colors = fitPulseTextFieldColors(containerColor = ElevatedSurface),
                            )
                            OutlinedTextField(
                                value = formReps,
                                onValueChange = { formReps = it.filter(Char::isDigit) },
                                label = { Text("العدات") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                colors = fitPulseTextFieldColors(containerColor = ElevatedSurface),
                            )
                            OutlinedTextField(
                                value = formWeight,
                                onValueChange = { v ->
                                    val clean = v.filter { it.isDigit() || it == '.' }
                                    if (clean.count { it == '.' } <= 1) formWeight = clean
                                },
                                label = { Text("كجم") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                colors = fitPulseTextFieldColors(containerColor = ElevatedSurface),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PurpleGradientButton(
                                text = "حفظ التمرين",
                                height = 40.dp,
                                enabled = formName.isNotBlank(),
                                onClick = {
                                    val s = (formSets.toIntOrNull() ?: 3).coerceIn(1, 20)
                                    val r = (formReps.toIntOrNull() ?: 12).coerceIn(1, 200)
                                    val w = (formWeight.toDoubleOrNull() ?: 20.0).coerceAtLeast(0.0)
                                    val ed = editingExercise
                                    if (ed != null) {
                                        onUpdateExercise(
                                            ed.copy(
                                                name = formName.trim(),
                                                defaultSets = s,
                                                defaultReps = r,
                                                defaultWeightKg = w,
                                            )
                                        )
                                    } else {
                                        onCreateExercise(formName.trim(), s, r, w)
                                    }
                                    showForm = false
                                    editingExercise = null
                                },
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = {
                                    showForm = false
                                    editingExercise = null
                                },
                                border = BorderStroke(1.dp, CardBorder),
                            ) {
                                Text("إلغاء", color = TextSecondary)
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(exercises, key = { it.id }) { ex ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, CardBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ex.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = "${ex.defaultSets} مجموعات × ${ex.defaultReps} عدة • ${DateStreakUtils.formatWeight(ex.defaultWeightKg)} كجم",
                                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                    color = Lavender,
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    modifier = Modifier.clickable { onAddToToday(ex) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = VividPurple.copy(alpha = 0.22f),
                                ) {
                                    Text(
                                        text = "+ لليوم",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Lavender,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    )
                                }
                                Surface(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clickable {
                                            editingExercise = ex
                                            formName = ex.name
                                            formSets = ex.defaultSets.toString()
                                            formReps = ex.defaultReps.toString()
                                            formWeight = DateStreakUtils.formatWeight(ex.defaultWeightKg)
                                            showForm = true
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = CardSurface,
                                    border = BorderStroke(1.dp, CardBorder),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("✎", color = Lavender, textAlign = TextAlign.Center)
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clickable { onDeleteExercise(ex.id) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = DangerRedDim,
                                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.35f)),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "حذف",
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

            PurpleGradientButton(
                text = "+ إضافة تمرين جديد لهذه العضلة",
                height = 46.dp,
                onClick = {
                    editingExercise = null
                    formName = ""
                    formSets = "3"
                    formReps = "12"
                    formWeight = "20"
                    showForm = true
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}