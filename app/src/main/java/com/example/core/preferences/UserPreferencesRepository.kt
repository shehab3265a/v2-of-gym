package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gym_tracker_prefs")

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
