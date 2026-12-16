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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.unit.dp
import com.example.core.database.ExerciseEntity
import com.example.core.utils.MuscleGroups
import com.example.ui.components.AnatomicalMuscleIcon
import com.example.ui.components.MuscleBadge
import com.example.ui.components.fitPulseTextFieldColors
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.Lavender
import com.example.ui.theme.LavenderSoft
import com.example.ui.theme.NeonAccentBorder
import com.example.ui.theme.NeonAccentDim
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VividPurple

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerSheet(
    exercises: List<ExerciseEntity>,
    onSelectExercise: (ExerciseEntity) -> Unit,
    onCreateExercise: (name: String, muscleGroup: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedMuscle by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val filtered = remember(exercises, searchQuery, selectedMuscle) {
        exercises.filter { ex ->
            val norm = MuscleGroups.normalize(ex.muscleGroup)
            val matchesMuscle = selectedMuscle == null || norm == selectedMuscle
            val matchesSearch = searchQuery.isBlank() ||
                ex.name.contains(searchQuery.trim(), ignoreCase = true) ||
                MuscleGroups.toArabic(ex.muscleGroup).contains(searchQuery.trim())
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
                placeholder = { Text("ابحث باسم التمرين أو العضلة...") },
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
                                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                                Column {
                                    Text(
                                        text = exercise.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = "${MuscleGroups.toArabic(exercise.muscleGroup)} • ${exercise.defaultSets} × ${exercise.defaultReps}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LavenderSoft.copy(alpha = 0.85f),
                                    )
                                }
                            }
                            Text(
                                text = "+ إضافة",
                                style = MaterialTheme.typography.labelMedium,
                                color = Lavender,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateCustomExerciseDialog(
            onCreate = { name, muscle ->
                showCreateDialog = false
                onCreateExercise(name, muscle)
            },
            onDismiss = { showCreateDialog = false },
        )
    }
}

@Composable
private fun CreateCustomExerciseDialog(
    onCreate: (name: String, muscleGroup: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var selectedMuscle by remember { mutableStateOf("Chest") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = { Text("إنشاء تمرين جديد", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("مثلاً: تفتيح بالدمبل") },
                    label = { Text("اسم التمرين") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_exercise_name_input"),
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
                        onCreate(name.trim(), selectedMuscle)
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
