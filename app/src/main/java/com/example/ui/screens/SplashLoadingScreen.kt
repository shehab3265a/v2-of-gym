package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AmbientPurple
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.Lavender
import com.example.ui.theme.MagentaPink
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VividPurple
import kotlinx.coroutines.launch

private val ProgressBarBrush = Brush.horizontalGradient(
    colors = listOf(ElectricPurple, VividPurple, MagentaPink),
)

@Composable
fun SplashLoadingScreen(
    modifier: Modifier = Modifier,
) {
    val logoScale = remember { Animatable(0.82f) }
    val contentAlpha = remember { Animatable(0f) }
    val loadProgress = remember { Animatable(0.08f) }

    LaunchedEffect(Unit) {
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
        launch {
            contentAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
            )
        }
        launch {
            loadProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2500, easing = FastOutSlowInEasing),
            )
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .drawWithCache {
                    val centerGlow = Brush.radialGradient(
                        colors = listOf(VividPurple.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.42f),
                        radius = (size.maxDimension * 0.45f).coerceAtLeast(1f),
                    )
                    val topCornerGlow = Brush.radialGradient(
                        colors = listOf(AmbientPurple.copy(alpha = 0.65f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.1f),
                        radius = (size.maxDimension * 0.55f).coerceAtLeast(1f),
                    )
                    val bottomGlow = Brush.radialGradient(
                        colors = listOf(MagentaPink.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.2f, size.height * 0.88f),
                        radius = (size.maxDimension * 0.45f).coerceAtLeast(1f),
                    )
                    onDrawBehind {
                        drawCircle(brush = topCornerGlow)
                        drawCircle(brush = bottomGlow)
                        drawCircle(brush = centerGlow)
                    }
                }
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("splash_loading_screen"),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp)
                    .graphicsLayer { alpha = contentAlpha.value },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(136.dp)
                        .graphicsLayer {
                            scaleX = logoScale.value
                            scaleY = logoScale.value
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_fitpulse_brand),
                        contentDescription = stringResource(id = R.string.splash_brand_title),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(124.dp)
                            .clip(RoundedCornerShape(5.dp)),
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = stringResource(id = R.string.splash_brand_title),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black,
                    color = TextPrimary,
                    letterSpacing = 0.6.sp,
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = stringResource(id = R.string.splash_brand_subtitle),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Lavender.copy(alpha = 0.88f),
                    letterSpacing = 2.4.sp,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(32.dp))

                Box(
                    modifier = Modifier
                        .width(196.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF1F1638)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(loadProgress.value)
                            .clip(RoundedCornerShape(999.dp))
                            .background(ProgressBarBrush),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(id = R.string.splash_loading_label),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSecondary,
                )
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
                    .graphicsLayer { alpha = contentAlpha.value }
                    .testTag("splash_developer_credit"),
                shape = RoundedCornerShape(999.dp),
                color = CardSurface.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, VividPurple.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(
                                brush = Brush.linearGradient(listOf(VividPurple, MagentaPink)),
                                shape = CircleShape,
                            ),
                    )
                    Text(
                        text = stringResource(id = R.string.splash_developed_by_prefix),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSecondary,
                    )
                    Text(
                        text = stringResource(id = R.string.splash_developer_name),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Lavender,
                    )
                }
            }
        }
    }
}
