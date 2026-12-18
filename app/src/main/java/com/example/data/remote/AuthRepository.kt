package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.core.preferences.CachedUserProfile
import com.example.core.preferences.UserPreferencesRepository
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.security.MessageDigest
import java.util.UUID

sealed interface AuthActionResult {
    data class Authenticated(
        val userId: String,
        val email: String,
        val fullName: String = "",
        val username: String = "",
    ) : AuthActionResult

    data class EmailConfirmationRequired(val email: String) : AuthActionResult
    data object Cancelled : AuthActionResult
    data class Error(val message: String) : AuthActionResult
}

sealed interface ProfileUpdateResult {
    data class Synced(val fullName: String, val username: String) : ProfileUpdateResult
    data class SavedOffline(val fullName: String, val username: String) : ProfileUpdateResult
    data class Error(val message: String) : ProfileUpdateResult
}

class AuthRepository(
    private val prefs: UserPreferencesRepository,
) {
    val isSupabaseConfigured: Boolean
        get() = SupabaseClientProvider.isConfigured

    fun observeSessionStatus(): Flow<SessionStatus> {
        val client = SupabaseClientProvider.clientOrNull() ?: return emptyFlow()
        return client.auth.sessionStatus
    }

    suspend fun signIn(rawEmail: String, password: String): AuthActionResult {
        val cleanEmail = rawEmail.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return AuthActionResult.Error("يرجى إدخال بريد إلكتروني صحيح")
        }
        if (password.length < 6) {
            return AuthActionResult.Error("كلمة المرور يجب أن تكون 6 أحرف على الأقل")
        }
        val client = SupabaseClientProvider.clientOrNull()
            ?: return AuthActionResult.Error("يرجى إضافة SUPABASE_URL و SUPABASE_ANON_KEY في إعدادات الأسرار (.env) أولاً")

        return try {
            client.auth.signInWith(Email) {
                email = cleanEmail
                this.password = password
            }
            val user = client.auth.currentUserOrNull()
                ?: client.auth.currentSessionOrNull()?.user
            val userId = user?.id.orEmpty()
            if (userId.isBlank()) {
                AuthActionResult.Error("تعذر تأكيد جلسة الدخول، يرجى المحاولة مرة أخرى")
            } else {
                val resolvedEmail = user?.email ?: cleanEmail
                prefs.setAuthSessionCache(userId = userId, email = resolvedEmail)
                val syncedProfile = syncProfileInternal(
                    client = client,
                    userId = userId,
                    email = resolvedEmail,
                    metadata = user?.userMetadata,
                )
                AuthActionResult.Authenticated(
                    userId = userId,
                    email = resolvedEmail,
                    fullName = syncedProfile.fullName,
                    username = syncedProfile.username,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthActionResult.Error(mapAuthErrorToArabic(e))
        }
    }

    suspend fun signUp(
        rawFullName: String,
        rawUsername: String,
        rawEmail: String,
        password: String,
    ): AuthActionResult {
        val cleanFullName = rawFullName.trim()
        val cleanUsername = rawUsername.trim()
        val cleanEmail = rawEmail.trim()

        if (cleanFullName.length < 2) {
            return AuthActionResult.Error("يرجى إدخال الاسم الكامل (حرفين على الأقل)")
        }
        if (cleanUsername.length < 2) {
            return AuthActionResult.Error("يرجى إدخال اسم المستخدم (حرفين على الأقل)")
        }
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return AuthActionResult.Error("يرجى إدخال بريد إلكتروني صحيح")
        }
        if (password.length < 6) {
            return AuthActionResult.Error("كلمة المرور يجب أن تكون 6 أحرف على الأقل")
        }
        val client = SupabaseClientProvider.clientOrNull()
            ?: return AuthActionResult.Error("يرجى إضافة SUPABASE_URL و SUPABASE_ANON_KEY في إعدادات الأسرار (.env) أولاً")

        return try {
            val isUsernameAvailable = runCatching {
                client.postgrest.rpc(
                    function = "is_username_available",
                    parameters = buildJsonObject {
                        put("candidate", cleanUsername)
                    },
                ).decodeAs<Boolean>()
            }.getOrNull()

            if (isUsernameAvailable == false) {
                return AuthActionResult.Error("اسم المستخدم مستخدم بالفعل، يرجى اختيار اسم آخر")
            }

            client.auth.signUpWith(Email) {
                email = cleanEmail
                this.password = password
                data = buildJsonObject {
                    put("full_name", cleanFullName)
                    put("username", cleanUsername)
                }
            }
            val session = client.auth.currentSessionOrNull()
            val user = session?.user ?: client.auth.currentUserOrNull()
            val userId = user?.id.orEmpty()
            if (session != null && userId.isNotBlank()) {
                val resolvedEmail = user?.email ?: cleanEmail
                prefs.setAuthSessionCache(userId = userId, email = resolvedEmail)
                val nowIso = SyncTimestampUtils.toIsoUtc(System.currentTimeMillis())
                val pushed = runCatching {
                    client.from("profiles").upsert(
                        RemoteProfileDto(
                            id = userId,
                            fullName = cleanFullName,
                            username = cleanUsername,
                            updatedAt = nowIso,
                        )
                    )
                }.isSuccess
                prefs.saveUserProfileCache(
                    userId = userId,
                    fullName = cleanFullName,
                    username = cleanUsername,
                    pendingSync = !pushed,
                )
                AuthActionResult.Authenticated(
                    userId = userId,
                    email = resolvedEmail,
                    fullName = cleanFullName,
                    username = cleanUsername,
                )
            } else {
                AuthActionResult.EmailConfirmationRequired(cleanEmail)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AuthActionResult.Error(mapAuthErrorToArabic(e))
        }
    }

    suspend fun signInWithGoogle(context: Context): AuthActionResult {
        val client = SupabaseClientProvider.clientOrNull()
            ?: return AuthActionResult.Error("يرجى إضافة SUPABASE_URL و SUPABASE_ANON_KEY في إعدادات الأسرار (.env) أولاً")
        if (!SupabaseClientProvider.isGoogleSignInConfigured) {
            return AuthActionResult.Error("يرجى إضافة GOOGLE_WEB_CLIENT_ID في إعدادات الأسرار (.env) أولاً")
        }

        val webClientId = SupabaseClientProvider.googleWebClientId
        val uiContext = context.findActivity() ?: context
        val rawNonce = UUID.randomUUID().toString()
        val hashedNonce = sha256Hex(rawNonce)
        val credentialManager = CredentialManager.create(uiContext)

        val credentialResponse: GetCredentialResponse = try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .setNonce(hashedNonce)
                .build()
            val primaryRequest = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            withContext(Dispatchers.Main) {
                credentialManager.getCredential(
                    request = primaryRequest,
                    context = uiContext,
                )
            }
        } catch (_: NoCredentialException) {
            try {
                val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
                    .setNonce(hashedNonce)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(signInWithGoogleOption)
                    .build()
                withContext(Dispatchers.Main) {
                    credentialManager.getCredential(
                        request = fallbackRequest,
                        context = uiContext,
                    )
                }
            } catch (_: NoCredentialException) {
                return AuthActionResult.Error("لم يتم العثور على حساب Google على هذا الجهاز، يمكنك المتابعة بالبريد الإلكتروني")
            } catch (_: GetCredentialCancellationException) {
                return AuthActionResult.Cancelled
            } catch (e: GetCredentialException) {
                return AuthActionResult.Error(mapGoogleCredentialError(e))
            }
        } catch (_: GetCredentialCancellationException) {
            return AuthActionResult.Cancelled
        } catch (e: GetCredentialException) {
            return AuthActionResult.Error(mapGoogleCredentialError(e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return AuthActionResult.Error(mapAuthErrorToArabic(e))
        }

        val credential = credentialResponse.credential
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return AuthActionResult.Error("نوع بيانات الاعتماد المستلم غير متوافق مع Google")
        }

        val googleCredential = try {
            GoogleIdTokenCredential.createFrom(credential.data)
        } catch (_: GoogleIdTokenParsingException) {
            return AuthActionResult.Error("تعذر قراءة رمز الدخول من حساب Google")
        }

        return withContext(Dispatchers.IO) {
            try {
                client.auth.signInWith(IDToken) {
                    idToken = googleCredential.idToken
                    provider = Google
                    nonce = rawNonce
                }
                val user = client.auth.currentUserOrNull()
                    ?: client.auth.currentSessionOrNull()?.user
                val userId = user?.id.orEmpty()
                if (userId.isBlank()) {
                    AuthActionResult.Error("تعذر تأكيد جلسة الدخول عبر Google، يرجى المحاولة مرة أخرى")
                } else {
                    val resolvedEmail = user?.email.orEmpty().ifBlank { googleCredential.id }
                    prefs.setAuthSessionCache(userId = userId, email = resolvedEmail)
                    val syncedProfile = syncProfileInternal(
                        client = client,
                        userId = userId,
                        email = resolvedEmail,
                        metadata = user?.userMetadata,
                        fallbackDisplayName = googleCredential.displayName.orEmpty(),
                    )
                    AuthActionResult.Authenticated(
                        userId = userId,
                        email = resolvedEmail,
                        fullName = syncedProfile.fullName,
                        username = syncedProfile.username,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AuthActionResult.Error(mapAuthErrorToArabic(e))
            }
        }
    }

    suspend fun syncProfileForUser(userId: String, email: String = ""): CachedUserProfile {
        val local = prefs.getUserProfileCache(userId)
        if (userId.isBlank()) return local
        val client = SupabaseClientProvider.clientOrNull() ?: return local
        val user = runCatching { client.auth.currentUserOrNull() }.getOrNull()
        return syncProfileInternal(
            client = client,
            userId = userId,
            email = email.ifBlank { user?.email.orEmpty() },
            metadata = user?.userMetadata,
        )
    }

    suspend fun updateProfile(
        userId: String,
        rawFullName: String,
        rawUsername: String,
    ): ProfileUpdateResult {
        val cleanFullName = rawFullName.trim()
        val cleanUsername = rawUsername.trim()

        if (cleanFullName.length < 2) {
            return ProfileUpdateResult.Error("يرجى إدخال الاسم الكامل (حرفين على الأقل)")
        }
        if (cleanUsername.length < 2) {
            return ProfileUpdateResult.Error("يرجى إدخال اسم المستخدم (حرفين على الأقل)")
        }
        if (userId.isBlank()) {
            prefs.setUserName(cleanUsername)
            return ProfileUpdateResult.SavedOffline(cleanFullName, cleanUsername)
        }

        val previous = prefs.getUserProfileCache(userId)
        val client = SupabaseClientProvider.clientOrNull()
        if (client == null) {
            prefs.saveUserProfileCache(
                userId = userId,
                fullName = cleanFullName,
                username = cleanUsername,
                pendingSync = true,
            )
            return ProfileUpdateResult.SavedOffline(cleanFullName, cleanUsername)
        }

        return try {
            val nowIso = SyncTimestampUtils.toIsoUtc(System.currentTimeMillis())
            client.from("profiles").upsert(
                RemoteProfileDto(
                    id = userId,
                    fullName = cleanFullName,
                    username = cleanUsername,
                    updatedAt = nowIso,
                )
            )
            runCatching {
                client.auth.updateUser {
                    data = buildJsonObject {
                        put("full_name", cleanFullName)
                        put("username", cleanUsername)
                    }
                }
            }
            prefs.saveUserProfileCache(
                userId = userId,
                fullName = cleanFullName,
                username = cleanUsername,
                pendingSync = false,
            )
            ProfileUpdateResult.Synced(cleanFullName, cleanUsername)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.message.orEmpty().lowercase()
            if ("duplicate" in msg || "unique" in msg || "23505" in msg || "idx_profiles_username_lower" in msg) {
                prefs.saveUserProfileCache(
                    userId = userId,
                    fullName = previous.fullName,
                    username = previous.username,
                    pendingSync = previous.pendingSync,
                )
                ProfileUpdateResult.Error("اسم المستخدم مستخدم بالفعل، يرجى اختيار اسم آخر")
            } else {
                prefs.saveUserProfileCache(
                    userId = userId,
                    fullName = cleanFullName,
                    username = cleanUsername,
                    pendingSync = true,
                )
                ProfileUpdateResult.SavedOffline(cleanFullName, cleanUsername)
            }
        }
    }

    private suspend fun syncProfileInternal(
        client: SupabaseClient,
        userId: String,
        email: String,
        metadata: JsonObject?,
        fallbackDisplayName: String = "",
    ): CachedUserProfile {
        val local = prefs.getUserProfileCache(userId)
        if (local.pendingSync && (local.fullName.isNotBlank() || local.username.isNotBlank())) {
            val pushed = runCatching {
                client.from("profiles").upsert(
                    RemoteProfileDto(
                        id = userId,
                        fullName = local.fullName.ifBlank { local.username },
                        username = local.username.ifBlank { local.fullName },
                        updatedAt = SyncTimestampUtils.toIsoUtc(System.currentTimeMillis()),
                    )
                )
            }.isSuccess
            if (pushed) {
                prefs.saveUserProfileCache(
                    userId = userId,
                    fullName = local.fullName,
                    username = local.username,
                    pendingSync = false,
                )
                return local.copy(pendingSync = false)
            }
            return local
        }

        val remote = runCatching {
            client.from("profiles")
                .select {
                    filter { eq("id", userId) }
                }
                .decodeList<RemoteProfileDto>()
                .firstOrNull()
        }.getOrNull()

        if (remote != null) {
            val isAutoGeneratedUsername = remote.username.startsWith("user_") && remote.username.length == 13
            val candidateUsername = if (isAutoGeneratedUsername && fallbackDisplayName.isNotBlank()) {
                fallbackDisplayName.trim()
            } else {
                remote.username
            }
            val candidateFullName = remote.fullName.ifBlank { fallbackDisplayName.trim() }
            var finalUsername = remote.username
            var finalFullName = remote.fullName
            if (candidateUsername != remote.username || candidateFullName != remote.fullName) {
                val updated = runCatching {
                    client.from("profiles").upsert(
                        RemoteProfileDto(
                            id = userId,
                            fullName = candidateFullName,
                            username = candidateUsername,
                            updatedAt = SyncTimestampUtils.toIsoUtc(System.currentTimeMillis()),
                        )
                    )
                }.isSuccess
                if (updated) {
                    finalUsername = candidateUsername
                    finalFullName = candidateFullName
                }
            }
            prefs.saveUserProfileCache(
                userId = userId,
                fullName = finalFullName,
                username = finalUsername,
                pendingSync = false,
            )
            return CachedUserProfile(
                fullName = finalFullName,
                username = finalUsername,
                pendingSync = false,
            )
        }

        val metaFullName = metadata?.get("full_name")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            .ifBlank { metadata?.get("name")?.jsonPrimitive?.contentOrNull?.trim().orEmpty() }
            .ifBlank { fallbackDisplayName.trim() }
        val metaUsername = metadata?.get("username")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val fallbackName = local.fullName
            .ifBlank { metaFullName }
            .ifBlank { email.substringBefore("@").trim() }
        val fallbackUsername = local.username
            .ifBlank { metaUsername }
            .ifBlank { fallbackName }

        if (fallbackName.isNotBlank() || fallbackUsername.isNotBlank()) {
            val pushed = runCatching {
                client.from("profiles").upsert(
                    RemoteProfileDto(
                        id = userId,
                        fullName = fallbackName.ifBlank { fallbackUsername },
                        username = fallbackUsername.ifBlank { fallbackName },
                        updatedAt = SyncTimestampUtils.toIsoUtc(System.currentTimeMillis()),
                    )
                )
            }.isSuccess
            prefs.saveUserProfileCache(
                userId = userId,
                fullName = fallbackName,
                username = fallbackUsername,
                pendingSync = !pushed,
            )
            return CachedUserProfile(
                fullName = fallbackName,
                username = fallbackUsername,
                pendingSync = !pushed,
            )
        }
        return local
    }

    suspend fun signOut() {
        runCatching {
            SupabaseClientProvider.clientOrNull()?.auth?.signOut()
        }
        prefs.clearAuthSessionCache()
    }

    suspend fun continueOffline() {
        prefs.setContinueOffline(true)
    }

    suspend fun openAuthScreenFromOffline() {
        prefs.setContinueOffline(false)
    }

    private fun mapGoogleCredentialError(error: GetCredentialException): String {
        val msg = error.message.orEmpty().lowercase()
        return when {
            "network" in msg || "timeout" in msg ->
                "لا يوجد اتصال بالإنترنت حالياً — يمكنك المتابعة أوفلاين"
            "developer_error" in msg || "10" in msg ->
                "تحقق من إعدادات GOOGLE_WEB_CLIENT_ID وبصمة SHA-1 في Google Cloud"
            else ->
                "تعذر إتمام تسجيل الدخول بحساب Google، يرجى المحاولة مرة أخرى"
        }
    }

    private fun mapAuthErrorToArabic(error: Exception): String {
        val msg = error.message.orEmpty().lowercase()
        return when {
            "invalid login credentials" in msg || "invalid_credentials" in msg ->
                "البريد الإلكتروني أو كلمة المرور غير صحيحة"
            "email not confirmed" in msg ->
                "يرجى تفعيل بريدك الإلكتروني أولاً عبر رابط التأكيد المرسل إليك"
            "user already registered" in msg || "already been registered" in msg ->
                "هذا البريد مسجل بالفعل، يمكنك تسجيل الدخول مباشرة"
            "idx_profiles_username_lower" in msg || "duplicate" in msg || "unique" in msg || "database error saving new user" in msg ->
                "اسم المستخدم مستخدم بالفعل أو تعذر حفظ البيانات، جرّب اسم مستخدم آخر"
            "network" in msg || "timeout" in msg || "unable to resolve host" in msg || "connect" in msg ->
                "لا يوجد اتصال بالإنترنت حالياً — يمكنك المتابعة أوفلاين"
            "password" in msg && "6" in msg ->
                "كلمة المرور يجب أن تكون 6 أحرف على الأقل"
            else ->
                "تعذر إتمام العملية، تأكد من الاتصال والبيانات وحاول مجدداً"
        }
    }

    private fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
