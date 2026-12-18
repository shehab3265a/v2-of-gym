package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.ExerciseAliasEntity
import com.example.core.database.ExerciseEntity
import com.example.core.database.PackageWithItems
import com.example.core.utils.DateStreakUtils
import com.example.data.repository.PackageItemDraft
import com.example.ui.components.AppCard
import com.example.ui.components.MuscleBadge
import com.example.ui.components.PurpleGradientButton
import com.example.ui.components.fitPulseTextFieldColors
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.Lavender
import com.example.ui.theme.LavenderSoft
import com.example.ui.theme.NeonAccentBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VividPurple

private var nextPackageDraftUid = 1L

private data class EditablePackageItem(
    val uid: Long = nextPackageDraftUid++,
    val exercise: ExerciseEntity,
    val setsText: String = "3",
    val repsText: String = "10",
    val weightText: String = "20",
)

@Composable
fun PackageEditorScreen(
    editingPackage: PackageWithItems?,
    exercises: List<ExerciseEntity>,
    aliasesByExerciseRowId: Map<Long, List<ExerciseAliasEntity>> = emptyMap(),
    onCreateCustomExercise: (name: String, muscleGroup: String, targetAreas: String, onCreated: (Long) -> Unit) -> Unit,
    onLinkAlias: ((ExerciseEntity, String) -> Unit)? = null,
    onAddAlias: ((ExerciseEntity, String) -> Unit)? = null,
    onSave: (packageId: Long?, name: String, description: String?, items: List<PackageItemDraft>) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)

    var name by remember(editingPackage) {
        mutableStateOf(editingPackage?.pkg?.name.orEmpty())
    }
    var description by remember(editingPackage) {
        mutableStateOf(editingPackage?.pkg?.description.orEmpty())
    }
    val draftItems = remember(editingPackage) {
        mutableStateListOf<EditablePackageItem>().apply {
            editingPackage?.items?.forEach { itemWithEx ->
                add(
                    EditablePackageItem(
                        exercise = itemWithEx.exercise,
                        setsText = itemWithEx.item.sets.toString(),
                        repsText = itemWithEx.item.reps.toString(),
                        weightText = DateStreakUtils.formatWeight(itemWithEx.item.weightKg),
                    )
                )
            }
        }
    }

    var showPicker by remember { mutableStateOf(false) }

    val canSave = name.isNotBlank() && draftItems.isNotEmpty()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("package_editor_back"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع",
                            tint = TextPrimary,
                        )
                    }
                    Text(
                        text = if (editingPackage == null) "إنشاء باكدج جديد" else "تعديل الباكدج",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                    )
                }
            }

            item {
                AppCard {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم الباكدج") },
                        placeholder = { Text("مثلاً: Upper Body") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("package_name_input"),
                        colors = fitPulseTextFieldColors(),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("وصف مختصر (اختياري)") },
                        placeholder = { Text("مثلاً: تمرين الجزء العلوي مرتين أسبوعيًا") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("package_desc_input"),
                        colors = fitPulseTextFieldColors(),
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "تمارين الباكدج (${draftItems.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    OutlinedButton(
                        onClick = { showPicker = true },
                        border = BorderStroke(1.dp, NeonAccentBorder),
                        modifier = Modifier.testTag("package_add_exercise_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = Lavender,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("إضافة تمرين", color = Lavender, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (draftItems.isEmpty()) {
                item {
                    AppCard {
                        Text(
                            text = "لم تضف تمارين بعد. اضغط \"إضافة تمرين\" لاختيار التمارين وتحديد المجموعات والأوزان.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
            }

            itemsIndexed(draftItems, key = { _, item -> item.uid }) { index, item ->
                AppCard(contentPadding = PaddingValues(12.dp)) {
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
                            Text(
                                text = item.exercise.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            MuscleBadge(muscleGroup = item.exercise.muscleGroup)
                        }
                        IconButton(
                            onClick = { draftItems.removeAt(index) },
                            modifier = Modifier.testTag("remove_package_item_$index"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "إزالة التمرين",
                                tint = DangerRed,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LabeledNumberBox(
                            label = "المجموعات",
                            value = item.setsText,
                            onValueChange = { v ->
                                draftItems[index] = item.copy(setsText = v.filter { it.isDigit() })
                            },
                            isDecimal = false,
                            modifier = Modifier.weight(1f),
                        )
                        LabeledNumberBox(
                            label = "التكرارات",
                            value = item.repsText,
                            onValueChange = { v ->
                                draftItems[index] = item.copy(repsText = v.filter { it.isDigit() })
                            },
                            isDecimal = false,
                            modifier = Modifier.weight(1f),
                        )
                        LabeledNumberBox(
                            label = "الوزن (كجم)",
                            value = item.weightText,
                            onValueChange = { v ->
                                val clean = v.filter { it.isDigit() || it == '.' }
                                if (clean.count { it == '.' } <= 1) {
                                    draftItems[index] = item.copy(weightText = clean)
                                }
                            },
                            isDecimal = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        PurpleGradientButton(
            text = "حفظ الباكدج",
            icon = Icons.Default.Save,
            enabled = canSave,
            onClick = {
                val payload = draftItems.map {
                    PackageItemDraft(
                        exerciseId = it.exercise.id,
                        sets = (it.setsText.toIntOrNull() ?: 3).coerceIn(1, 20),
                        reps = (it.repsText.toIntOrNull() ?: 10).coerceIn(1, 200),
                        weightKg = (it.weightText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                    )
                }
                onSave(editingPackage?.pkg?.id, name, description, payload)
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
                .fillMaxWidth(),
            testTag = "save_package_button",
        )
    }

    if (showPicker) {
        ExercisePickerSheet(
            exercises = exercises,
            aliasesByExerciseRowId = aliasesByExerciseRowId,
            onSelectExercise = { ex ->
                showPicker = false
                draftItems.add(EditablePackageItem(exercise = ex))
            },
            onCreateExercise = { exName, muscle, targetAreas ->
                showPicker = false
                onCreateCustomExercise(exName, muscle, targetAreas) { newId ->
                    draftItems.add(
                        EditablePackageItem(
                            exercise = ExerciseEntity(
                                id = newId,
                                name = exName,
                                muscleGroup = muscle,
                                targetAreas = targetAreas,
                                isCustom = true,
                            )
                        )
                    )
                }
            },
            onLinkAlias = { ex, alias ->
                showPicker = false
                onLinkAlias?.invoke(ex, alias)
                draftItems.add(EditablePackageItem(exercise = ex))
            },
            onAddAlias = onAddAlias,
            onDismiss = { showPicker = false },
        )
    }
}

@Composable
private fun LabeledNumberBox(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    isDecimal: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LavenderSoft,
            fontWeight = FontWeight.Bold,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .background(ElevatedSurface, RoundedCornerShape(10.dp))
                .border(1.dp, Lavender.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                cursorBrush = SolidColor(VividPurple),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (isDecimal) KeyboardType.Decimal else KeyboardType.Number,
                ),
                textStyle = TextStyle(
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    fontSize = 15.sp,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
