package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.AuthUiState
import com.example.ui.components.AppCard
import com.example.ui.components.PurpleGradientButton
import com.example.ui.components.fitPulseTextFieldColors
import com.example.ui.theme.AmbientPurple
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedDim
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.Lavender
import com.example.ui.theme.LavenderSoft
import com.example.ui.theme.MagentaPink
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenDim
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VividPurple

@Composable
fun AuthScreen(
    authState: AuthUiState,
    onSignIn: (email: String, password: String) -> Unit,
    onSignUp: (fullName: String, username: String, email: String, password: String) -> Unit,
    onGoogleSignIn: (Context) -> Unit,
    onContinueOffline: () -> Unit,
    onClearMessages: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var isSignUpMode by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    val submitAction = {
        if (!authState.isSubmitting) {
            if (isSignUpMode) {
                onSignUp(fullName, username, email, password)
            } else {
                onSignIn(email, password)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .drawWithCache {
                val topGlow = Brush.radialGradient(
                    colors = listOf(AmbientPurple.copy(alpha = 0.85f), Color.Transparent),
                    center = Offset(size.width * 0.8f, size.height * 0.1f),
                    radius = (size.maxDimension * 0.65f).coerceAtLeast(1f),
                )
                val bottomGlow = Brush.radialGradient(
                    colors = listOf(ObsidianDeep.copy(alpha = 0.9f), Color.Transparent),
                    center = Offset(size.width * 0.2f, size.height * 0.88f),
                    radius = (size.maxDimension * 0.55f).coerceAtLeast(1f),
                )
                onDrawBehind {
                    drawCircle(brush = topGlow)
                    drawCircle(brush = bottomGlow)
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Brand Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(listOf(ElectricPurple.copy(alpha = 0.35f), MagentaPink.copy(alpha = 0.25f)))
                        )
                        .border(1.dp, VividPurple.copy(alpha = 0.5f), RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_fitpulse_brand),
                        contentDescription = "شعار FitPulse",
                        modifier = Modifier.size(48.dp),
                    )
                }
                Text(
                    text = "FitPulse • مزامنة التمارين",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "سجّل تمارينك أوفلاين في الجيم وزامنها تلقائياً على حسابك السحابي عند توفر الإنترنت",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }

            // Auth Card
            AppCard(
                highlighted = true,
                contentPadding = PaddingValues(20.dp),
            ) {
                // Mode Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianBg)
                        .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AuthModeTab(
                        label = "تسجيل الدخول",
                        selected = !isSignUpMode,
                        onClick = {
                            if (isSignUpMode) {
                                isSignUpMode = false
                                onClearMessages()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auth_tab_signin"),
                    )
                    AuthModeTab(
                        label = "إنشاء حساب",
                        selected = isSignUpMode,
                        onClick = {
                            if (!isSignUpMode) {
                                isSignUpMode = true
                                onClearMessages()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auth_tab_signup"),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                AnimatedVisibility(visible = isSignUpMode) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = {
                                fullName = it
                                if (authState.errorMessage != null || authState.infoMessage != null) {
                                    onClearMessages()
                                }
                            },
                            label = { Text("الاسم الكامل") },
                            placeholder = { Text("مثال: شهاب كمال") },
                            leadingIcon = {
                                Icon(Icons.Outlined.Person, contentDescription = null, tint = Lavender)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next,
                            ),
                            colors = fitPulseTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_full_name_input"),
                        )

                        OutlinedTextField(
                            value = username,
                            onValueChange = {
                                username = it
                                if (authState.errorMessage != null || authState.infoMessage != null) {
                                    onClearMessages()
                                }
                            },
                            label = { Text("اسم المستخدم (يظهر داخل التطبيق)") },
                            placeholder = { Text("مثال: shehab") },
                            leadingIcon = {
                                Icon(Icons.Outlined.AlternateEmail, contentDescription = null, tint = Lavender)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Next,
                            ),
                            colors = fitPulseTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_username_input"),
                        )

                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        if (authState.errorMessage != null || authState.infoMessage != null) {
                            onClearMessages()
                        }
                    },
                    label = { Text("البريد الإلكتروني") },
                    placeholder = { Text("example@email.com") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Email, contentDescription = null, tint = Lavender)
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    colors = fitPulseTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_email_input"),
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        if (authState.errorMessage != null || authState.infoMessage != null) {
                            onClearMessages()
                        }
                    },
                    label = { Text("كلمة المرور") },
                    placeholder = { Text("6 أحرف على الأقل") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Lock, contentDescription = null, tint = Lavender)
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (passwordVisible) "إخفاء كلمة المرور" else "إظهار كلمة المرور",
                                tint = LavenderSoft,
                            )
                        }
                    },
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitAction() }),
                    colors = fitPulseTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auth_password_input"),
                )

                AnimatedVisibility(visible = !authState.isSupabaseConfigured) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianBg,
                        border = BorderStroke(1.dp, VividPurple.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            text = "ملاحظة: لتفعيل المزامنة السحابية أضف SUPABASE_URL و SUPABASE_ANON_KEY في الأسرار (.env). يمكنك المتابعة أوفلاين الآن.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LavenderSoft,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                AnimatedVisibility(visible = authState.errorMessage != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .testTag("auth_error_banner"),
                        shape = RoundedCornerShape(14.dp),
                        color = DangerRedDim,
                        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.6f)),
                    ) {
                        Text(
                            text = authState.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = DangerRed,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                AnimatedVisibility(visible = authState.infoMessage != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .testTag("auth_info_banner"),
                        shape = RoundedCornerShape(14.dp),
                        color = SuccessGreenDim,
                        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.6f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MarkEmailRead,
                                contentDescription = null,
                                tint = SuccessGreen,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = authState.infoMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SuccessGreen,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (authState.isSubmitting) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = VividPurple,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                } else {
                    PurpleGradientButton(
                        text = if (isSignUpMode) "إنشاء حساب جديد" else "تسجيل الدخول",
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        onClick = submitAction,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "auth_submit_button",
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = CardBorder,
                    )
                    Text(
                        text = "أو",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = CardBorder,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedButton(
                    onClick = { onGoogleSignIn(context) },
                    enabled = !authState.isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("google_sign_in_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, VividPurple.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = ObsidianBg,
                        contentColor = TextPrimary,
                    ),
                ) {
                    Surface(
                        modifier = Modifier.size(24.dp),
                        shape = CircleShape,
                        color = Color.White,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "G",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF4285F4),
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "المتابعة بحساب Google",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            // Continue Offline Option
            OutlinedButton(
                onClick = onContinueOffline,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("continue_offline_button"),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, CardBorder),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudOff,
                    contentDescription = null,
                    tint = Lavender,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "المتابعة بدون حساب (أوفلاين)",
                    style = MaterialTheme.typography.labelLarge,
                    color = LavenderSoft,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun AuthModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = if (selected) VividPurple.copy(alpha = 0.25f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, VividPurple.copy(alpha = 0.6f)) else null,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) TextPrimary else TextSecondary,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            )
        }
    }
}
