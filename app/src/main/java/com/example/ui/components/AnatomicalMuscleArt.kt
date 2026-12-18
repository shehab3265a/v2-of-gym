package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

private val TileFallbackBg = Color(0xFF16102B)

@DrawableRes
fun muscleDrawableRes(muscleKey: String): Int = when (muscleKey.trim().lowercase()) {
    "chest" -> R.drawable.muscle_chest
    "back" -> R.drawable.muscle_back
    "traps", "trapezius" -> R.drawable.muscle_traps
    "lower back", "lower_back" -> R.drawable.muscle_lower_back
    "legs", "quads", "quadriceps" -> R.drawable.muscle_quadriceps
    "hamstrings" -> R.drawable.muscle_hamstrings
    "glutes" -> R.drawable.muscle_glutes
    "calves" -> R.drawable.muscle_calves
    "inner thighs", "inner_thighs", "adductors" -> R.drawable.muscle_inner_thighs
    "shoulders" -> R.drawable.muscle_shoulders
    "arms", "biceps" -> R.drawable.muscle_biceps
    "triceps" -> R.drawable.muscle_triceps
    "forearms" -> R.drawable.muscle_forearms
    "core", "abs" -> R.drawable.muscle_abs
    "obliques", "abductors" -> R.drawable.muscle_obliques
    else -> R.drawable.muscle_chest
}

@Composable
fun AnatomicalMuscleIcon(
    muscleGroup: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    cornerRadius: Dp = 14.dp,
    borderColor: Color? = null,
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(TileFallbackBg)
            .then(
                if (borderColor != null) {
                    Modifier.border(1.dp, borderColor, shape)
                } else {
                    Modifier
                }
            ),
    ) {
        Image(
            painter = painterResource(id = muscleDrawableRes(muscleGroup)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Trim the baked dark outer frame around the 512x512 assets so artwork fills edge-to-edge.
                    scaleX = 1.11f
                    scaleY = 1.11f
                },
        )
    }
}
