package com.example.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.core.database.AppDatabase
import com.example.core.preferences.UserPreferencesRepository
import com.example.data.remote.SupabaseClientProvider
import com.example.data.repository.GymRepository
import com.example.data.repository.SyncResult
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class SupabaseSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!SupabaseClientProvider.isConfigured) {
            return Result.success()
        }
        val prefs = UserPreferencesRepository(applicationContext)
        val cachedUserId = prefs.cachedAuthUserId.first()
        val client = SupabaseClientProvider.clientOrNull() ?: return Result.success()
        val activeUserId = runCatching {
            client.auth.currentSessionOrNull()?.user?.id ?: client.auth.currentUserOrNull()?.id
        }.getOrNull().orEmpty().ifBlank { cachedUserId }

        if (activeUserId.isBlank()) {
            return Result.success()
        }

        val repo = GymRepository(AppDatabase.getInstance(applicationContext))
        return when (repo.syncWithSupabase(activeUserId, prefs)) {
            is SyncResult.Success, is SyncResult.Skipped -> Result.success()
            is SyncResult.Failure -> Result.retry()
        }
    }
}

object SyncScheduler {
    private const val IMMEDIATE_WORK_NAME = "fitpulse_supabase_immediate_sync"
    private const val PERIODIC_WORK_NAME = "fitpulse_supabase_periodic_sync"

    private val networkConstraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun enqueueImmediateSync(context: Context) {
        if (!SupabaseClientProvider.isConfigured) return
        runCatching {
            val request = OneTimeWorkRequestBuilder<SupabaseSyncWorker>()
                .setConstraints(networkConstraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(IMMEDIATE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }
    }

    fun schedulePeriodicSync(context: Context) {
        if (!SupabaseClientProvider.isConfigured) return
        runCatching {
            val request = PeriodicWorkRequestBuilder<SupabaseSyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(networkConstraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(PERIODIC_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
