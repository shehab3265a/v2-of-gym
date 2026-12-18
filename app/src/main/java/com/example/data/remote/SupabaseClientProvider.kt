package com.example.data.remote

import com.example.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.OffsetDateTime

object SupabaseClientProvider {
    private val supabaseUrl: String
        get() = BuildConfig.SUPABASE_URL.trim()

    private val supabaseAnonKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    val isConfigured: Boolean
        get() = supabaseUrl.startsWith("https://") &&
            !supabaseUrl.contains("YOUR_SUPABASE", ignoreCase = true) &&
            supabaseAnonKey.isNotBlank() &&
            !supabaseAnonKey.contains("YOUR_SUPABASE", ignoreCase = true)

    val googleWebClientId: String
        get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()

    val isGoogleSignInConfigured: Boolean
        get() = isConfigured &&
            googleWebClientId.isNotBlank() &&
            !googleWebClientId.contains("YOUR_GOOGLE", ignoreCase = true)

    @Volatile
    private var cachedClient: SupabaseClient? = null

    fun clientOrNull(): SupabaseClient? {
        if (!isConfigured) return null
        return cachedClient ?: synchronized(this) {
            cachedClient ?: createSupabaseClient(
                supabaseUrl = supabaseUrl,
                supabaseKey = supabaseAnonKey,
            ) {
                install(Auth)
                install(Postgrest)
            }.also { cachedClient = it }
        }
    }
}

object SyncTimestampUtils {
    fun toIsoUtc(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis.coerceAtLeast(0L)).toString()

    fun parseToMillis(iso: String?): Long {
        if (iso.isNullOrBlank()) return System.currentTimeMillis()
        return runCatching {
            OffsetDateTime.parse(iso).toInstant().toEpochMilli()
        }.getOrElse {
            runCatching {
                Instant.parse(iso).toEpochMilli()
            }.getOrDefault(System.currentTimeMillis())
        }
    }
}

@Serializable
data class RemoteExerciseDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val name: String,
    @SerialName("muscle_group") val muscleGroup: String,
    @SerialName("is_custom") val isCustom: Boolean = false,
    @SerialName("default_sets") val defaultSets: Int = 3,
    @SerialName("default_reps") val defaultReps: Int = 12,
    @SerialName("default_weight_kg") val defaultWeightKg: Double = 20.0,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
)

@Serializable
data class RemoteWorkoutDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val date: String,
    val title: String? = null,
    val notes: String? = null,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
)

@Serializable
data class RemoteWorkoutSetDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("workout_id") val workoutId: String,
    @SerialName("exercise_id") val exerciseId: String,
    @SerialName("set_number") val setNumber: Int,
    @SerialName("weight_kg") val weightKg: Double,
    val reps: Int,
    @SerialName("is_done") val isDone: Boolean = false,
    @SerialName("set_type") val setType: String = "normal",
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
)

@Serializable
data class RemotePackageDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val name: String,
    val description: String? = null,
    @SerialName("is_preset") val isPreset: Boolean = false,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
)

@Serializable
data class RemotePackageItemDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("package_id") val packageId: String,
    @SerialName("exercise_id") val exerciseId: String,
    val sets: Int,
    val reps: Int,
    @SerialName("weight_kg") val weightKg: Double,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
)

@Serializable
data class RemoteRestDayDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val date: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
)

@Serializable
data class RemoteBodyMeasurementDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("recorded_at_millis") val recordedAtMillis: Long,
    @SerialName("date_iso") val dateIso: String,
    @SerialName("weight_kg") val weightKg: Double,
    @SerialName("body_fat_percent") val bodyFatPercent: Double,
    @SerialName("muscle_mass_kg") val muscleMassKg: Double? = null,
    @SerialName("height_cm") val heightCm: Double? = null,
    @SerialName("chest_cm") val chestCm: Double? = null,
    @SerialName("waist_cm") val waistCm: Double? = null,
    @SerialName("arm_cm") val armCm: Double? = null,
    @SerialName("thigh_cm") val thighCm: Double? = null,
    val notes: String? = null,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
)

@Serializable
data class RemoteProfileDto(
    val id: String,
    @SerialName("full_name") val fullName: String,
    val username: String,
    @SerialName("updated_at") val updatedAt: String,
)

