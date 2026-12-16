package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.utils.DateStreakUtils
import com.example.ui.RestTimerState
import com.example.ui.components.AppCard
import com.example.ui.theme.CardBorder
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.Lavender
import com.example.ui.theme.MagentaPink
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VividPurple
import kotlinx.coroutines.flow.StateFlow

private val TimerButtonGradient = Brush.horizontalGradient(listOf(VividPurple, ElectricPurple))
private val TimerTrackColor = Color(0xFF22193D)

@Composable
fun RestTimerCard(
    timerStateFlow: StateFlow<RestTimerState>,
    onAdjustTimer: (Int) -> Unit,
    onToggleRunPause: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Collected inside RestTimerCard so 1-second ticks never recompose MainActivity or sibling lists
    val timerState by timerStateFlow.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    val targetProgress = if (timerState.totalSeconds > 0) {
        (timerState.remainingSeconds.toFloat() / timerState.totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 240),
        label = "timer_ring_progress",
    )

    AppCard(
        modifier = modifier,
        highlighted = timerState.isRunning || timerState.finishedJustNow,
        contentPadding = PaddingValues(18.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "مؤقت الراحة بين المجموعات",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Circular Glowing Purple-Magenta Progress Ring with cached brushes
            Box(
                modifier = Modifier
                    .size(176.dp)
                    .drawWithCache {
                        val glowAlpha = if (timerState.isRunning) 0.25f else 0.14f
                        val glowBrush = Brush.radialGradient(
                            colors = listOf(VividPurple.copy(alpha = glowAlpha), Color.Transparent),
                        )
                        val glowRadius = size.maxDimension * 0.6f
                        onDrawBehind {
                            drawCircle(brush = glowBrush, radius = glowRadius)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val strokePx = 11.dp.toPx()
                            val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                            val sweepBrush = Brush.sweepGradient(
                                colors = listOf(
                                    MagentaPink,
                                    VividPurple,
                                    ElectricPurple,
                                    MagentaPink,
                                )
                            )
                            onDrawBehind {
                                drawArc(
                                    color = TimerTrackColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = stroke,
                                )
                                val progress = animatedProgress
                                if (progress > 0f) {
                                    drawArc(
                                        brush = sweepBrush,
                                        startAngle = -90f,
                                        sweepAngle = 360f * progress,
                                        useCenter = false,
                                        style = stroke,
                                    )
                                }
                            }
                        }
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = DateStreakUtils.formatTimer(timerState.remainingSeconds),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black,
                        ).merge(TabularNumberStyle),
                        color = if (timerState.finishedJustNow) SuccessGreen else TextPrimary,
                        modifier = Modifier.testTag("rest_timer_countdown"),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when {
                            timerState.finishedJustNow -> "انتهت الراحة! ابدأ الآن 🔥"
                            timerState.isRunning -> "جاري حساب فترة الراحة..."
                            else -> "جاهز للعد التنازلي"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (timerState.finishedJustNow) SuccessGreen else Lavender,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick controls row: -15ث | بدء/إيقاف مؤقت | إعادة | +15ث
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TimerSmallButton(
                    label = "-15ث",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAdjustTimer(-15)
                    },
                    testTag = "timer_minus_15",
                )

                val playInteraction = remember { MutableInteractionSource() }
                val playPressed by playInteraction.collectIsPressedAsState()
                val playScale by animateFloatAsState(
                    targetValue = if (playPressed) 0.96f else 1f,
                    animationSpec = tween(durationMillis = 70),
                    label = "play_btn_scale",
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .graphicsLayer {
                            scaleX = playScale
                            scaleY = playScale
                        }
                        .clip(RoundedCornerShape(14.dp))
                        .background(TimerButtonGradient)
                        .clickable(
                            interactionSource = playInteraction,
                            indication = ripple(color = Color.White.copy(alpha = 0.25f)),
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleRunPause()
                        }
                        .testTag("rest_timer_play_pause"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (timerState.isRunning) "إيقاف مؤقت" else "بدء المؤقت",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                TimerSmallButton(
                    label = "إعادة",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onReset()
                    },
                    testTag = "rest_timer_reset",
                )

                TimerSmallButton(
                    label = "+15ث",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onAdjustTimer(15)
                    },
                    testTag = "timer_plus_15",
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianBg, RoundedCornerShape(12.dp))
                    .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "🔔 يظهر المؤقت على شاشة القفل ويعمل صوت عند انتهاء الوقت",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun TimerSmallButton(
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(durationMillis = 70),
        label = "timer_small_scale",
    )

    Surface(
        modifier = Modifier
            .height(46.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Lavender.copy(alpha = 0.25f)),
                onClick = onClick,
            )
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = ObsidianBg,
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                color = Lavender,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
