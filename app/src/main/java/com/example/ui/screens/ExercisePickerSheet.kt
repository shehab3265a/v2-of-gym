package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.catalog.ExerciseMatchCandidate
import com.example.core.catalog.ExerciseMatcher
import com.example.core.database.ExerciseAliasEntity
import com.example.core.database.ExerciseEntity
import com.example.core.utils.MuscleGroups
import com.example.ui.components.AliasMatchConfirmationDialog
import com.example.ui.components.AnatomicalMuscleIcon
import com.example.ui.components.ExerciseDemoBottomSheet
import com.example.ui.components.fitPulseTextFieldColors
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.Lavender
import com.example.ui.theme.LavenderSoft
import com.example.ui.theme.NeonAccentBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VividPurple

private data class PendingPickerMatch(
    val inputName: String,
    val muscleGroup: String,
    val targetAreas: String,
    val candidate: ExerciseMatchCandidate,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerSheet(
    exercises: List<ExerciseEntity>,
    aliasesByExerciseRowId: Map<Long, List<ExerciseAliasEntity>> = emptyMap(),
    onSelectExercise: (ExerciseEntity) -> Unit,
    onCreateExercise: (name: String, muscleGroup: String, targetAreas: String) -> Unit,
    onLinkAlias: ((ExerciseEntity, String) -> Unit)? = null,
    onAddAlias: ((ExerciseEntity, String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedMuscle by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var previewExercise by remember { mutableStateOf<ExerciseEntity?>(null) }
    var pendingMatch by remember { mutableStateOf<PendingPickerMatch?>(null) }

    val filtered = remember(exercises, aliasesByExerciseRowId, searchQuery, selectedMuscle) {
        exercises.filter { ex ->
            val matchesMuscle = selectedMuscle == null || ex.belongsToMuscleGroup(selectedMuscle!!)
            val aliases = aliasesByExerciseRowId[ex.id].orEmpty()
            val matchesSearch = ExerciseMatcher.matchesSearchQuery(ex, aliases, searchQuery)
            matchesMuscle && matchesSearch
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF130D24),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "اختر تمرينًا لإضافته لليوم",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                OutlinedButton(
                    onClick = { showCreateDialog = true },
                    border = BorderStroke(1.dp, NeonAccentBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("create_custom_exercise_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = Lavender,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("تمرين جديد", color = Lavender, fontWeight = FontWeight.Bold)
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("ابحث بالاسم أو اللفظ المصري (مثل: سكوت، هامر)...") },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = LavenderSoft)
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exercise_search_input"),
                colors = fitPulseTextFieldColors(containerColor = ObsidianBg),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedMuscle == null,
                    onClick = { selectedMuscle = null },
                    label = { Text("الكل") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = ElevatedSurface,
                        labelColor = LavenderSoft,
                        selectedContainerColor = VividPurple.copy(alpha = 0.35f),
                        selectedLabelColor = TextPrimary,
                    ),
                )
                MuscleGroups.allEnglish.forEach { muscle ->
                    FilterChip(
                        selected = selectedMuscle == muscle,
                        onClick = {
                            selectedMuscle = if (selectedMuscle == muscle) null else muscle
                        },
                        label = { Text(MuscleGroups.toArabic(muscle)) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ElevatedSurface,
                            labelColor = LavenderSoft,
                            selectedContainerColor = VividPurple.copy(alpha = 0.35f),
                            selectedLabelColor = TextPrimary,
                        ),
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.id }) { exercise ->
                    val targetNote = exercise.targetAreas.takeIf { it.isNotBlank() }
                    val subtitle = buildString {
                        append(MuscleGroups.toArabic(exercise.muscleGroup))
                        if (targetNote != null) {
                            append(" • ")
                            append(targetNote)
                        }
                        append(" • ${exercise.defaultSets} × ${exercise.defaultReps}")
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectExercise(exercise) }
                            .testTag("exercise_pick_item_${exercise.id}"),
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, CardBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AnatomicalMuscleIcon(
                                    muscleGroup = MuscleGroups.normalize(exercise.muscleGroup),
                                    size = 38.dp,
                                    cornerRadius = 10.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = exercise.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LavenderSoft.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { previewExercise = exercise },
                                    modifier = Modifier.testTag("exercise_demo_button_${exercise.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayCircleFilled,
                                        contentDescription = "عرض فيديو التمرين",
                                        tint = Lavender,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Text(
                                    text = "+ إضافة",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Lavender,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(end = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateCustomExerciseDialog(
            initialMuscle = selectedMuscle ?: "Chest",
            onCreate = { name, muscle, targetAreas ->
                val matches = ExerciseMatcher.findStrongMatches(
                    rawQuery = name,
                    selectedMuscleGroup = muscle,
                    selectedTargetAreas = targetAreas,
                    exercises = exercises,
                    aliasesByExerciseRowId = aliasesByExerciseRowId,
                )
                showCreateDialog = false
                val topMatch = matches.firstOrNull()
                if (topMatch != null && onLinkAlias != null) {
                    pendingMatch = PendingPickerMatch(
                        inputName = name,
                        muscleGroup = muscle,
                        targetAreas = targetAreas,
                        candidate = topMatch,
                    )
                } else {
                    onCreateExercise(name, muscle, targetAreas)
                }
            },
            onDismiss = { showCreateDialog = false },
        )
    }

    pendingMatch?.let { match ->
        AliasMatchConfirmationDialog(
            userInputName = match.inputName,
            matchCandidate = match.candidate,
            onConfirmLinkAlias = {
                onLinkAlias?.invoke(match.candidate.exercise, match.inputName)
                pendingMatch = null
            },
            onCreateSeparate = {
                onCreateExercise(match.inputName, match.muscleGroup, match.targetAreas)
                pendingMatch = null
            },
            onDismiss = { pendingMatch = null },
        )
    }

    previewExercise?.let { target ->
        ExerciseDemoBottomSheet(
            exercise = target,
            aliases = aliasesByExerciseRowId[target.id].orEmpty(),
            onAddToToday = {
                previewExercise = null
                onSelectExercise(target)
            },
            onAddAlias = onAddAlias?.let { cb -> { alias -> cb(target, alias) } },
            onDismiss = { previewExercise = null },
        )
    }
}

@Composable
private fun CreateCustomExerciseDialog(
    initialMuscle: String,
    onCreate: (name: String, muscleGroup: String, targetAreas: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var targetAreas by remember { mutableStateOf("") }
    var selectedMuscle by remember { mutableStateOf(initialMuscle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = { Text("إنشاء تمرين جديد", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("مثلاً: تفتيح بالدمبل أو سكوت") },
                    label = { Text("اسم التمرين") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_exercise_name_input"),
                    colors = fitPulseTextFieldColors(containerColor = ElevatedSurface),
                )
                OutlinedTextField(
                    value = targetAreas,
                    onValueChange = { targetAreas = it },
                    placeholder = { Text("مثلاً: Upper Chest، Long Head (اختياري)") },
                    label = { Text("المنطقة المستهدفة (اختياري)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_exercise_target_input"),
                    colors = fitPulseTextFieldColors(containerColor = ElevatedSurface),
                )
                Text(
                    text = "العضلة المستهدفة",
                    style = MaterialTheme.typography.labelLarge,
                    color = LavenderSoft,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MuscleGroups.allEnglish.forEach { muscle ->
                        FilterChip(
                            selected = selectedMuscle == muscle,
                            onClick = { selectedMuscle = muscle },
                            label = { Text(MuscleGroups.toArabic(muscle)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ElevatedSurface,
                                labelColor = LavenderSoft,
                                selectedContainerColor = VividPurple.copy(alpha = 0.35f),
                                selectedLabelColor = TextPrimary,
                            ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onCreate(name.trim(), selectedMuscle, targetAreas.trim())
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_new_exercise_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VividPurple,
                    contentColor = TextPrimary,
                ),
            ) {
                Text("إضافة", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = TextSecondary)
            }
        },
    )
}
