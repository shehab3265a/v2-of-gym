package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gym_tracker_prefs")

data class CachedUserProfile(
    val fullName: String = "",
    val username: String = "",
    val pendingSync: Boolean = false,
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val HAS_SEEN_WELCOME = booleanPreferencesKey("has_seen_welcome")
        val REST_TIMER_SECONDS = intPreferencesKey("rest_timer_seconds")
        val BODY_WEIGHT_KG = doublePreferencesKey("body_weight_kg")
        val BODY_FAT_PERCENT = doublePreferencesKey("body_fat_percent")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")

        val CACHED_AUTH_USER_ID = stringPreferencesKey("cached_auth_user_id")
        val CACHED_AUTH_EMAIL = stringPreferencesKey("cached_auth_email")
        val CONTINUE_OFFLINE = booleanPreferencesKey("continue_offline")

        fun lastSyncKey(userId: String) = longPreferencesKey("last_sync_millis_$userId")
        fun profileFullNameKey(userId: String) = stringPreferencesKey("profile_full_name_$userId")
        fun profileUsernameKey(userId: String) = stringPreferencesKey("profile_username_$userId")
        fun profilePendingSyncKey(userId: String) = booleanPreferencesKey("profile_pending_sync_$userId")
    }

    val userName: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.USER_NAME].orEmpty()
    }

    val hasSeenWelcome: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.HAS_SEEN_WELCOME] ?: false
    }

    val restTimerSeconds: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[Keys.REST_TIMER_SECONDS] ?: 90).coerceIn(5, 3600)
    }

    val bodyWeightKg: Flow<Double> = context.dataStore.data.map { prefs ->
        prefs[Keys.BODY_WEIGHT_KG] ?: 79.5
    }

    val bodyFatPercent: Flow<Double> = context.dataStore.data.map { prefs ->
        prefs[Keys.BODY_FAT_PERCENT] ?: 13.2
    }

    val reminderEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.REMINDER_ENABLED] ?: true
    }

    val reminderHour: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.REMINDER_HOUR] ?: 14 // 2:00 PM midday default
    }

    val reminderMinute: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.REMINDER_MINUTE] ?: 0
    }

    val cachedAuthUserId: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.CACHED_AUTH_USER_ID].orEmpty()
    }

    val cachedAuthEmail: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.CACHED_AUTH_EMAIL].orEmpty()
    }

    val continueOffline: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.CONTINUE_OFFLINE] ?: false
    }

    fun observeLastSyncTimestampMillis(userId: String): Flow<Long> = context.dataStore.data.map { prefs ->
        if (userId.isBlank()) 0L else prefs[Keys.lastSyncKey(userId)] ?: 0L
    }

    suspend fun getLastSyncTimestampMillis(userId: String): Long {
        if (userId.isBlank()) return 0L
        return context.dataStore.data.first()[Keys.lastSyncKey(userId)] ?: 0L
    }

    suspend fun setLastSyncTimestampMillis(userId: String, timestampMillis: Long) {
        if (userId.isBlank()) return
        context.dataStore.edit { prefs ->
            prefs[Keys.lastSyncKey(userId)] = timestampMillis
        }
    }

    fun observeUserProfile(userId: String): Flow<CachedUserProfile> = context.dataStore.data.map { prefs ->
        if (userId.isBlank()) {
            CachedUserProfile(
                fullName = "",
                username = prefs[Keys.USER_NAME].orEmpty(),
                pendingSync = false,
            )
        } else {
            CachedUserProfile(
                fullName = prefs[Keys.profileFullNameKey(userId)].orEmpty(),
                username = prefs[Keys.profileUsernameKey(userId)].orEmpty(),
                pendingSync = prefs[Keys.profilePendingSyncKey(userId)] ?: false,
            )
        }
    }

    suspend fun getUserProfileCache(userId: String): CachedUserProfile {
        if (userId.isBlank()) {
            val prefs = context.dataStore.data.first()
            return CachedUserProfile(
                fullName = "",
                username = prefs[Keys.USER_NAME].orEmpty(),
                pendingSync = false,
            )
        }
        val prefs = context.dataStore.data.first()
        return CachedUserProfile(
            fullName = prefs[Keys.profileFullNameKey(userId)].orEmpty(),
            username = prefs[Keys.profileUsernameKey(userId)].orEmpty(),
            pendingSync = prefs[Keys.profilePendingSyncKey(userId)] ?: false,
        )
    }

    suspend fun saveUserProfileCache(
        userId: String,
        fullName: String,
        username: String,
        pendingSync: Boolean,
    ) {
        if (userId.isBlank()) return
        val cleanFullName = fullName.trim()
        val cleanUsername = username.trim()
        context.dataStore.edit { prefs ->
            prefs[Keys.profileFullNameKey(userId)] = cleanFullName
            prefs[Keys.profileUsernameKey(userId)] = cleanUsername
            prefs[Keys.profilePendingSyncKey(userId)] = pendingSync
            val display = cleanUsername.ifBlank { cleanFullName }
            if (display.isNotBlank()) {
                prefs[Keys.USER_NAME] = display
            }
            prefs[Keys.HAS_SEEN_WELCOME] = true
        }
    }

    suspend fun setAuthSessionCache(userId: String, email: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CACHED_AUTH_USER_ID] = userId
            prefs[Keys.CACHED_AUTH_EMAIL] = email
            prefs[Keys.CONTINUE_OFFLINE] = false
        }
    }

    suspend fun clearAuthSessionCache() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.CACHED_AUTH_USER_ID)
            prefs.remove(Keys.CACHED_AUTH_EMAIL)
            prefs[Keys.CONTINUE_OFFLINE] = false
        }
    }

    suspend fun setContinueOffline(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CONTINUE_OFFLINE] = enabled
        }
    }

    suspend fun setUserName(name: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = name.trim()
            prefs[Keys.HAS_SEEN_WELCOME] = true
        }
    }

    suspend fun dismissWelcome() {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_SEEN_WELCOME] = true
        }
    }

    suspend fun setRestTimerSeconds(seconds: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REST_TIMER_SECONDS] = seconds.coerceIn(5, 3600)
        }
    }

    suspend fun setBodyMetrics(weightKg: Double, fatPercent: Double) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BODY_WEIGHT_KG] = weightKg.coerceIn(20.0, 300.0)
            prefs[Keys.BODY_FAT_PERCENT] = fatPercent.coerceIn(2.0, 60.0)
        }
    }

    suspend fun setReminderSettings(enabled: Boolean, hour: Int, minute: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REMINDER_ENABLED] = enabled
            prefs[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }
}
