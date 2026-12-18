package com.example.ui.components

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.example.core.catalog.ExerciseMatchCandidate
import com.example.core.database.ExerciseAliasEntity
import com.example.core.database.ExerciseEntity
import com.example.core.database.MediaStatus
import com.example.core.utils.MuscleGroups
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.Lavender
import com.example.ui.theme.LavenderSoft
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VividPurple

private val FallbackHeroBrush = Brush.linearGradient(
    colors = listOf(Color(0xFF150B2E), Color(0xFF2B1254), Color(0xFF4C1D95)),
)

fun hasBundledExerciseAsset(context: Context, mediaPath: String): Boolean {
    if (mediaPath.isBlank()) return false
    val fullPath = "exercises/$mediaPath"
    return runCatching {
        context.assets.openFd(fullPath).use { true }
    }.getOrElse {
        runCatching {
            context.assets.open(fullPath).use { true }
        }.getOrDefault(false)
    }
}

@OptIn(UnstableApi::class)
@Composable
fun ExerciseMediaViewport(
    exercise: ExerciseEntity,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val canAttemptPlayback = remember(exercise.id, exercise.mediaPath, exercise.mediaStatus) {
        exercise.mediaStatus != MediaStatus.NOT_AVAILABLE &&
            exercise.mediaPath.isNotBlank() &&
            hasBundledExerciseAsset(context, exercise.mediaPath)
    }

    var playbackFailed by remember(exercise.id, exercise.mediaPath) { mutableStateOf(false) }

    if (!canAttemptPlayback || playbackFailed) {
        MissingVideoFallbackCard(
            exercise = exercise,
            modifier = modifier.testTag("exercise_media_fallback"),
        )
        return
    }

    val exoPlayer = remember(exercise.mediaPath) {
        val renderersFactory = DefaultRenderersFactory(context).setEnableDecoderFallback(true)
        ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(AudioAttributes.DEFAULT, /* handleAudioFocus = */ false)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 0f
                playWhenReady = true
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                    .build()
            }
    }

    DisposableEffect(exoPlayer, exercise.mediaPath) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playbackFailed = true
            }
        }
        exoPlayer.addListener(listener)
        exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse("asset:///exercises/${exercise.mediaPath}")))
        exoPlayer.prepare()
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 280.dp)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(20.dp))
                .background(FallbackHeroBrush)
                .border(1.dp, VividPurple.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                .testTag("exercise_video_player"),
            contentAlignment = Alignment.Center,
        ) {
            ContentFrame(
                player = exoPlayer,
                modifier = Modifier.fillMaxSize(),
                surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                contentScale = ContentScale.Fit,
                keepContentOnReset = true,
                shutter = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(FallbackHeroBrush),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = Lavender,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                },
            )

            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(10.dp),
                color = ObsidianBg.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, CardBorder),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.VolumeOff,
                        contentDescription = null,
                        tint = Lavender,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "أوفلاين • تكرار تلقائي",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        fontSize = 10.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun MissingVideoFallbackCard(
    exercise: ExerciseEntity,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(FallbackHeroBrush)
            .border(1.dp, VividPurple.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(ObsidianBg.copy(alpha = 0.55f))
                .border(1.dp, Lavender.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.FitnessCenter,
                contentDescription = null,
                tint = Lavender,
                modifier = Modifier.size(26.dp),
            )
        }

        Text(
            text = exercise.name,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
        )
        if (exercise.primaryName.isNotBlank() && exercise.primaryName != exercise.name) {
            Text(
                text = exercise.primaryName,
                style = MaterialTheme.typography.bodyMedium,
                color = LavenderSoft,
                textAlign = TextAlign.Center,
            )
        }

        if (exercise.targetAreas.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianBg.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, VividPurple.copy(alpha = 0.45f)),
            ) {
                Text(
                    text = "الاستهداف: ${exercise.targetAreas}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Lavender,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }

        Text(
            text = exercise.instructions.ifBlank {
                "فيديو التمرين غير متوفر حالياً. حافظ على ثبات الوضعية والتحكم في المسار الحركي مع التنفس المنتظم."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary.copy(alpha = 0.92f),
            textAlign = TextAlign.Center,
        )
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExerciseDemoBottomSheet(
    exercise: ExerciseEntity,
    aliases: List<ExerciseAliasEntity>,
    onAddToToday: (() -> Unit)? = null,
    onAddAlias: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newAliasInput by remember { mutableStateOf("") }
    var showAliasInput by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF130D24),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    if (exercise.primaryName.isNotBlank() && exercise.primaryName != exercise.name) {
                        Text(
                            text = exercise.primaryName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LavenderSoft,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_exercise_demo_sheet"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إغلاق",
                        tint = TextSecondary,
                    )
                }
            }

            ExerciseMediaViewport(exercise = exercise)

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MuscleBadge(muscleGroup = exercise.muscleGroup)
                exercise.secondaryMuscleGroupsList().forEach { sec ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ElectricPurple.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, VividPurple.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = "مشترك: ${MuscleGroups.toArabic(sec)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Lavender,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                if (exercise.targetAreas.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, CardBorder),
                    ) {
                        Text(
                            text = exercise.targetAreas,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (exercise.instructions.isNotBlank() && exercise.mediaStatus != MediaStatus.NOT_AVAILABLE) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, CardBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "طريقة الأداء الصحيحة",
                            style = MaterialTheme.typography.labelLarge,
                            color = Lavender,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = exercise.instructions,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
            }

            if (aliases.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "المسميات الشائعة (${aliases.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = LavenderSoft,
                        fontWeight = FontWeight.Bold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        aliases.distinctBy { it.normalizedAlias }.forEach { alias ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ElevatedSurface,
                                border = BorderStroke(1.dp, CardBorder),
                            ) {
                                Text(
                                    text = alias.alias,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (onAddAlias != null) {
                if (showAliasInput) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = newAliasInput,
                            onValueChange = { newAliasInput = it },
                            placeholder = { Text("مثلاً: اسم الجيم المصري") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = fitPulseTextFieldColors(containerColor = ObsidianBg),
                        )
                        Button(
                            onClick = {
                                if (newAliasInput.isNotBlank()) {
                                    onAddAlias(newAliasInput.trim())
                                    newAliasInput = ""
                                    showAliasInput = false
                                }
                            },
                            enabled = newAliasInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = VividPurple),
                        ) {
                            Text("حفظ")
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { showAliasInput = true },
                        border = BorderStroke(1.dp, CardBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = Lavender,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("أضف اسم مصري / بديل لهذا التمرين", color = LavenderSoft)
                    }
                }
            }

            if (onAddToToday != null) {
                Spacer(Modifier.height(4.dp))
                PurpleGradientButton(
                    text = "+ إضافة التمرين لليوم",
                    height = 48.dp,
                    onClick = onAddToToday,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "demo_sheet_add_today",
                )
            }
        }
    }
}

@Composable
fun AliasMatchConfirmationDialog(
    userInputName: String,
    matchCandidate: ExerciseMatchCandidate,
    onConfirmLinkAlias: () -> Unit,
    onCreateSeparate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val matchedEx = matchCandidate.exercise
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Link,
                    contentDescription = null,
                    tint = Lavender,
                )
                Text("تم العثور على تمرين مطابق", color = TextPrimary, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "الاسم \"$userInputName\" يطابق التمرين الموجود أدناه. هل تريد حفظه كاسم بديل له بدلاً من تكرار التمرين؟",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianBg,
                    border = BorderStroke(1.dp, VividPurple.copy(alpha = 0.45f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = matchedEx.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        if (matchedEx.primaryName.isNotBlank()) {
                            Text(
                                text = matchedEx.primaryName,
                                style = MaterialTheme.typography.labelMedium,
                                color = LavenderSoft,
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = MuscleGroups.toArabic(matchedEx.muscleGroup),
                                style = MaterialTheme.typography.labelSmall,
                                color = Lavender,
                                fontWeight = FontWeight.Bold,
                            )
                            if (matchedEx.targetAreas.isNotBlank()) {
                                Text("•", color = TextMuted)
                                Text(
                                    text = matchedEx.targetAreas,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }
                        }
                        if (matchedEx.mediaStatus == MediaStatus.BUNDLED) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayCircleFilled,
                                    contentDescription = null,
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "يرتبط بنفس فيديو التمرين مباشرة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SuccessGreen,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmLinkAlias,
                modifier = Modifier.testTag("confirm_link_alias_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VividPurple,
                    contentColor = TextPrimary,
                ),
            ) {
                Text("ربط كاسم بديل", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDismiss) {
                    Text("إلغاء", color = TextMuted)
                }
                TextButton(
                    onClick = onCreateSeparate,
                    modifier = Modifier.testTag("create_separate_exercise_button"),
                ) {
                    Text("إنشاء منفصل", color = Lavender)
                }
            }
        },
    )
}
