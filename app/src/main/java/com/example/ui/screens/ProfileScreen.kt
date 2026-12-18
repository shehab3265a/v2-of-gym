package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.AuthUiState
import com.example.ui.CloudSyncUiState
import com.example.ui.HomeUiState
import com.example.ui.ProfileUiState
import com.example.ui.components.AppCard
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.PurpleGradientButton
import com.example.ui.components.QuickMetricTile
import com.example.ui.components.ScreenHeader
import com.example.ui.components.fitPulseTextFieldColors
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedDim
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.Lavender
import com.example.ui.theme.LavenderSoft
import com.example.ui.theme.MagentaPink
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenDim
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VividPurple
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ProfileAvatarBrush = Brush.linearGradient(listOf(ElectricPurple, MagentaPink))

@Composable
fun ProfileScreen(
    authState: AuthUiState,
    profileState: ProfileUiState,
    homeState: HomeUiState,
    syncState: CloudSyncUiState,
    offlineCaptainName: String,
    onUpdateProfile: (fullName: String, username: String) -> Unit,
    onUpdateOfflineName: (String) -> Unit,
    onClearProfileMessages: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenAuth: () -> Unit,
    onSignOut: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayedUsername = if (authState.isAuthenticated) {
        profileState.username.ifBlank { profileState.fullName.ifBlank { authState.email.substringBefore("@") } }
    } else {
        offlineCaptainName.ifBlank { "كابتن أوفلاين" }
    }

    val initials = remember(displayedUsername) {
        val clean = displayedUsername.trim()
        if (clean.isEmpty()) "FP" else clean.take(2).uppercase(Locale.getDefault())
    }

    var fullNameInput by remember(authState.userId, profileState.fullName) {
        mutableStateOf(profileState.fullName)
    }
    var usernameInput by remember(authState.userId, profileState.username) {
        mutableStateOf(profileState.username)
    }
    var offlineNameInput by remember(offlineCaptainName) {
        mutableStateOf(offlineCaptainName)
    }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    val formattedLastSync = remember(syncState.lastSyncMillis) {
        if (syncState.lastSyncMillis <= 0L) {
            "لم تتم المزامنة بعد"
        } else {
            val fmt = SimpleDateFormat("yyyy/MM/dd • hh:mm a", Locale.forLanguageTag("ar"))
            fmt.format(Date(syncState.lastSyncMillis))
        }
    }

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp)
            .testTag("profile_lazy_column"),
        contentPadding = PaddingValues(top = 10.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "profile_header", contentType = "profile_header") {
            ScreenHeader(
                title = "البروفايل",
                subtitle = if (authState.isAuthenticated) "حسابك السحابي وبياناتك الشخصية" else "الوضع المحلي الأوفلاين",
            )
        }

        item(key = "profile_hero_card", contentType = "profile_hero_card") {
            AppCard(
                highlighted = true,
                contentPadding = PaddingValues(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .background(ProfileAvatarBrush, RoundedCornerShape(22.dp))
                                .padding(2.5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(CardSurface, RoundedCornerShape(19.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Lavender,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .align(Alignment.BottomEnd)
                                .background(
                                    if (authState.isAuthenticated) SuccessGreen else Lavender,
                                    CircleShape,
                                )
                                .border(2.5.dp, CardSurface, CircleShape),
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = displayedUsername,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("profile_display_username"),
                        )
                        if (authState.isAuthenticated) {
                            if (profileState.fullName.isNotBlank()) {
                                Text(
                                    text = profileState.fullName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = LavenderSoft,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = authState.email,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Text(
                                text = "البيانات محفوظة محلياً على جهازك فقط",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickMetricTile(
                        emoji = "🏆",
                        value = "${homeState.userLevel}",
                        label = "المستوى",
                        modifier = Modifier.weight(1f),
                    )
                    QuickMetricTile(
                        emoji = "🔥",
                        value = "${homeState.streak}",
                        label = "سلسلة الأيام",
                        modifier = Modifier.weight(1f),
                    )
                    QuickMetricTile(
                        emoji = "📅",
                        value = "${homeState.totalWorkoutDays}",
                        label = "أيام التمرين",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item(key = "profile_edit_card", contentType = "profile_edit_card") {
            AppCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (authState.isAuthenticated) "بيانات الحساب" else "بيانات المتدرب",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    if (authState.isAuthenticated && profileState.pendingSync) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = VividPurple.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, VividPurple.copy(alpha = 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudUpload,
                                    contentDescription = null,
                                    tint = Lavender,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "بانتظار المزامنة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Lavender,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (authState.isAuthenticated) {
                    OutlinedTextField(
                        value = fullNameInput,
                        onValueChange = {
                            fullNameInput = it
                            if (profileState.errorMessage != null) onClearProfileMessages()
                        },
                        label = { Text("الاسم الكامل") },
                        placeholder = { Text("مثال: شهاب كمال") },
                        leadingIcon = {
                            Icon(Icons.Outlined.Person, contentDescription = null, tint = Lavender)
                        },
                        singleLine = true,
                        colors = fitPulseTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_full_name_input"),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = {
                            usernameInput = it
                            if (profileState.errorMessage != null) onClearProfileMessages()
                        },
                        label = { Text("اسم المستخدم داخل التطبيق") },
                        placeholder = { Text("مثال: shehab") },
                        leadingIcon = {
                            Icon(Icons.Outlined.AlternateEmail, contentDescription = null, tint = Lavender)
                        },
                        singleLine = true,
                        colors = fitPulseTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_username_input"),
                    )

                    AnimatedVisibility(visible = profileState.errorMessage != null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .testTag("profile_error_banner"),
                            shape = RoundedCornerShape(14.dp),
                            color = DangerRedDim,
                            border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.6f)),
                        ) {
                            Text(
                                text = profileState.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = DangerRed,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (profileState.isSaving) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = VividPurple,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    } else {
                        PurpleGradientButton(
                            text = "حفظ تعديلات البروفايل",
                            icon = Icons.Outlined.Check,
                            onClick = { onUpdateProfile(fullNameInput, usernameInput) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "profile_save_button",
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = offlineNameInput,
                        onValueChange = { offlineNameInput = it },
                        label = { Text("اسم الكابتن داخل التطبيق") },
                        placeholder = { Text("اكتب اسمك") },
                        leadingIcon = {
                            Icon(Icons.Outlined.Person, contentDescription = null, tint = Lavender)
                        },
                        singleLine = true,
                        colors = fitPulseTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_offline_name_input"),
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    PurpleGradientButton(
                        text = "حفظ الاسم",
                        icon = Icons.Outlined.Check,
                        onClick = { onUpdateOfflineName(offlineNameInput) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "profile_save_button",
                    )
                }
            }
        }

        item(key = "profile_sync_backup_card", contentType = "profile_sync_backup_card") {
            AppCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (authState.isAuthenticated) SuccessGreenDim else ObsidianBg,
                        border = BorderStroke(
                            1.dp,
                            if (authState.isAuthenticated) SuccessGreen.copy(alpha = 0.45f) else CardBorder,
                        ),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (authState.isAuthenticated) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = if (authState.isAuthenticated) SuccessGreen else Lavender,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (authState.isAuthenticated) "المزامنة السحابية مفعّلة" else "حساب سحابي غير متصل",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (authState.isAuthenticated) {
                                "آخر مزامنة: $formattedLastSync"
                            } else {
                                "سجّل الدخول أو أنشئ حساباً لحفظ تمارينك ومزامنتها"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (authState.isAuthenticated) {
                    PurpleGradientButton(
                        text = if (syncState.isSyncing) "جاري المزامنة..." else "مزامنة السحابة الآن",
                        icon = Icons.Outlined.Sync,
                        enabled = !syncState.isSyncing,
                        onClick = onSyncNow,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "profile_sync_now_button",
                    )
                } else {
                    PurpleGradientButton(
                        text = "تسجيل الدخول / إنشاء حساب",
                        icon = Icons.AutoMirrored.Outlined.Login,
                        onClick = onOpenAuth,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "profile_open_auth_button",
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onExportBackup,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("profile_export_backup_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CardBorder),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Upload,
                            contentDescription = null,
                            tint = Lavender,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تصدير JSON", style = MaterialTheme.typography.labelLarge, color = LavenderSoft)
                    }

                    OutlinedButton(
                        onClick = onImportBackup,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("profile_import_backup_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CardBorder),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            tint = Lavender,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("استيراد JSON", style = MaterialTheme.typography.labelLarge, color = LavenderSoft)
                    }
                }
            }
        }

        if (authState.isAuthenticated) {
            item(key = "profile_sign_out_card", contentType = "profile_sign_out_card") {
                OutlinedButton(
                    onClick = { showSignOutConfirm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("profile_sign_out_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = DangerRedDim.copy(alpha = 0.45f),
                        contentColor = DangerRed,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = null,
                        tint = DangerRed,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "تسجيل الخروج",
                        style = MaterialTheme.typography.labelLarge,
                        color = DangerRed,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }

    if (showSignOutConfirm) {
        ConfirmActionDialog(
            title = "تسجيل الخروج",
            message = "هل تريد تسجيل الخروج من حسابك؟ ستبقى بياناتك المحفوظة بأمان على جهازك.",
            confirmLabel = "خروج",
            isDestructive = true,
            onConfirm = {
                showSignOutConfirm = false
                onSignOut()
            },
            onDismiss = { showSignOutConfirm = false },
        )
    }
}
