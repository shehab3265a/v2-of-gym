package com.example.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.database.AppDatabase
import com.example.core.database.BodyMeasurementEntity
import com.example.core.database.ExerciseAliasEntity
import com.example.core.database.ExerciseEntity
import com.example.core.database.FlatWorkoutSetRow
import com.example.core.database.PackageWithItems
import com.example.core.preferences.UserPreferencesRepository
import com.example.core.utils.BodyStatsCalculator
import com.example.core.utils.BodyStatsUiState
import com.example.core.utils.DateStreakUtils
import com.example.core.utils.MuscleGroups
import com.example.core.utils.WorkoutSetType
import com.example.data.remote.AuthActionResult
import com.example.data.remote.AuthRepository
import com.example.data.remote.ProfileUpdateResult
import com.example.data.remote.SupabaseClientProvider
import com.example.data.repository.GymRepository
import com.example.data.repository.PackageItemDraft
import com.example.data.repository.SyncResult
import com.example.data.sync.SyncScheduler
import com.example.notifications.NotificationChannels
import com.example.notifications.RestTimerForegroundService
import com.example.notifications.TimerStateBus
import com.example.notifications.WorkoutReminderScheduler
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    HOME("الرئيسية"),
    WORKOUTS("التمارين"),
    TIMER("المؤقت"),
    STATS("الإحصائيات"),
    PROFILE("البروفايل"),
}

@Immutable
data class AuthUiState(
    val isResolved: Boolean = false,
    val isAuthenticated: Boolean = false,
    val isOfflineMode: Boolean = false,
    val userId: String = "",
    val email: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val isSupabaseConfigured: Boolean = SupabaseClientProvider.isConfigured,
    val isGoogleSignInConfigured: Boolean = SupabaseClientProvider.isGoogleSignInConfigured,
)

@Immutable
data class ProfileUiState(
    val fullName: String = "",
    val username: String = "",
    val pendingSync: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
)

@Immutable
data class CloudSyncUiState(
    val isSyncing: Boolean = false,
    val lastSyncMillis: Long = 0L,
    val lastError: String? = null,
)

@Immutable
data class ExerciseWorkoutGroup(
    val workoutId: Long,
    val exerciseId: Long,
    val exerciseName: String,
    val muscleGroup: String,
    val sets: List<FlatWorkoutSetRow>,
)

@Immutable
data class RestTimerState(
    val selectedDurationSeconds: Int = 90,
    val totalSeconds: Int = 90,
    val remainingSeconds: Int = 90,
    val isRunning: Boolean = false,
    val finishedJustNow: Boolean = false,
)

@Immutable
data class DailyActivityBar(
    val dayIso: String,
    val dayLabel: String,
    val volumeKg: Double,
    val fillRatio: Float,
    val isToday: Boolean,
    val isRest: Boolean,
)

@Immutable
data class HomeUiState(
    val streak: Int = 0,
    val totalWorkoutDays: Int = 0,
    val userLevel: Int = 1,
    val isTodayRestWithoutSets: Boolean = false,
    val todayTargetTitle: String = "تمرين الصدر والتراي",
    val todayExercisesCount: Int = 0,
    val todayMuscles: List<String> = listOf("صدر علوي", "صدر مستوي", "ترايسبس"),
    val estimatedCalories: Int = 0,
    val totalVolumeText: String = "0",
    val weeklyHoursText: String = "0.0",
    val activeWeekDays: Int = 0,
    val dailyBars: List<DailyActivityBar> = emptyList(),
)

@Immutable
data class WeeklyVolumeBar(
    val label: String,
    val volumeKg: Double,
    val volumeText: String,
    val ratio: Float,
    val isCurrent: Boolean,
)

@Immutable
data class PersonalRecordItem(
    val exerciseName: String,
    val maxWeightKg: Double,
    val formattedWeight: String,
)

@Immutable
data class WorkoutSessionSummary(
    val date: String,
    val shortSlashAndDay: String,
    val fullArabicDate: String,
    val primaryMuscleArabic: String,
    val totalVolumeFormatted: String,
    val exerciseCount: Int,
    val setCount: Int,
    val exercises: List<SessionExerciseBreakdown>,
)

@Immutable
data class SessionExerciseBreakdown(
    val exerciseName: String,
    val muscleArabic: String,
    val maxWeightKg: Double,
    val maxWeightFormatted: String,
    val sets: List<FlatWorkoutSetRow>,
)

@Immutable
data class StatsUiState(
    val sixWeeksBars: List<WeeklyVolumeBar> = emptyList(),
    val thisWeekTonsFormatted: String = "0",
    val topPRs: List<PersonalRecordItem> = emptyList(),
    val workoutSessions: List<WorkoutSessionSummary> = emptyList(),
)

private data class PendingSetEdit(
    val weightKg: Double,
    val reps: Int,
    val job: Job,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val repository = GymRepository(db)
    private val prefs = UserPreferencesRepository(application)
    private val authRepository = AuthRepository(prefs)

    private val _authUiState = MutableStateFlow(AuthUiState())
    val authUiState: StateFlow<AuthUiState> = _authUiState.asStateFlow()

    private val _cloudSyncState = MutableStateFlow(CloudSyncUiState())
    val cloudSyncState: StateFlow<CloudSyncUiState> = _cloudSyncState.asStateFlow()

    val activeUserId: StateFlow<String> = authUiState
        .map { if (it.isAuthenticated) it.userId else "" }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    private val _currentTab = MutableStateFlow(AppTab.HOME)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _todayIso = MutableStateFlow(DateStreakUtils.todayIso())
    val todayIso: StateFlow<String> = _todayIso.asStateFlow()

    private val _activeExerciseId = MutableStateFlow<Long?>(null)
    val activeExerciseId: StateFlow<Long?> = _activeExerciseId.asStateFlow()

    private val _editingPackage = MutableStateFlow<PackageWithItems?>(null)
    val editingPackage: StateFlow<PackageWithItems?> = _editingPackage.asStateFlow()

    private val _isPackageEditorOpen = MutableStateFlow(false)
    val isPackageEditorOpen: StateFlow<Boolean> = _isPackageEditorOpen.asStateFlow()

    private val _profileEditState = MutableStateFlow(Pair(false, null as String?))

    val userName: StateFlow<String> = prefs.userName
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val profileUiState: StateFlow<ProfileUiState> = combine(
        activeUserId.flatMapLatest { uid -> prefs.observeUserProfile(uid) },
        _profileEditState,
    ) { cached, (isSaving, err) ->
        ProfileUiState(
            fullName = cached.fullName,
            username = cached.username,
            pendingSync = cached.pendingSync,
            isSaving = isSaving,
            errorMessage = err,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProfileUiState())

    val displayedUserName: StateFlow<String> = combine(
        authUiState,
        profileUiState,
        userName,
    ) { auth, profile, offlineName ->
        if (auth.isAuthenticated) {
            profile.username.ifBlank { profile.fullName.ifBlank { offlineName } }
        } else {
            offlineName
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val hasSeenWelcome: StateFlow<Boolean> = prefs.hasSeenWelcome
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val bodyWeightKg: StateFlow<Double> = prefs.bodyWeightKg
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 79.5)

    val bodyFatPercent: StateFlow<Double> = prefs.bodyFatPercent
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 13.2)

    val bodyStatsUiState: StateFlow<BodyStatsUiState> = combine(
        activeUserId.flatMapLatest { uid -> repository.observeBodyMeasurements(uid) },
        bodyWeightKg,
        bodyFatPercent,
    ) { list, fallbackW, fallbackF ->
        BodyStatsCalculator.buildUiState(
            measurements = list,
            fallbackWeightKg = fallbackW,
            fallbackFatPercent = fallbackF,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BodyStatsUiState())

    val reminderEnabled: StateFlow<Boolean> = prefs.reminderEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val reminderHour: StateFlow<Int> = prefs.reminderHour
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 14)

    val reminderMinute: StateFlow<Int> = prefs.reminderMinute
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val exercises: StateFlow<List<ExerciseEntity>> = activeUserId
        .flatMapLatest { uid -> repository.observeExercises(uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exerciseAliases: StateFlow<List<ExerciseAliasEntity>> = activeUserId
        .flatMapLatest { uid -> repository.observeExerciseAliases(uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val aliasesByExerciseRowId: StateFlow<Map<Long, List<ExerciseAliasEntity>>> = exerciseAliases
        .map { list -> list.groupBy { it.exerciseRowId } }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val packages: StateFlow<List<PackageWithItems>> = activeUserId
        .flatMapLatest { uid -> repository.observeAllPackages(uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todaySets: StateFlow<List<FlatWorkoutSetRow>> = combine(_todayIso, activeUserId) { date, uid ->
        date to uid
    }
        .flatMapLatest { (date, uid) -> repository.observeSetsForDate(date, uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayExerciseGroups: StateFlow<List<ExerciseWorkoutGroup>> = todaySets
        .map { sets ->
            val grouped = linkedMapOf<Long, MutableList<FlatWorkoutSetRow>>()
            sets.forEach { row ->
                grouped.getOrPut(row.exerciseId) { mutableListOf() }.add(row)
            }
            grouped.values.map { list ->
                val first = list.first()
                ExerciseWorkoutGroup(
                    workoutId = first.workoutId,
                    exerciseId = first.exerciseId,
                    exerciseName = first.exerciseName,
                    muscleGroup = first.muscleGroup,
                    sets = list.sortedBy { it.setNumber },
                )
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSets: StateFlow<List<FlatWorkoutSetRow>> = activeUserId
        .flatMapLatest { uid -> repository.observeAllSets(uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val restDates: StateFlow<Set<String>> = activeUserId
        .flatMapLatest { uid -> repository.observeAllRestDates(uid) }
        .map { it.toSet() }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val homeUiState: StateFlow<HomeUiState> = combine(
        _todayIso,
        todaySets,
        allSets,
        restDates,
        packages,
    ) { today, tSets, aSets, rDates, pkgs ->
        val doneSets = aSets.filter { it.isDone }
        val byDate = doneSets.groupBy { it.workoutDate }
        val workoutDates = byDate.keys
        val streak = DateStreakUtils.calculateStreak(workoutDates, rDates, today)
        val weekDates = DateStreakUtils.currentWeekSaturdayToFriday(today)
        val weekDateSet = weekDates.toHashSet()
        val weekDoneSets = doneSets.filter { it.workoutDate in weekDateSet }

        val totalVolumeKg = doneSets.sumOf { it.weightKg * it.reps }
        val weeklySessions = weekDoneSets.mapTo(HashSet()) { it.workoutDate }.size
        val weeklyHours = (weeklySessions * 45 + weekDoneSets.size * 2) / 60.0
        val todayDoneCount = tSets.count { it.isDone }
        val estimatedCalories = (if (todayDoneCount > 0) todayDoneCount else weekDoneSets.size) * 38

        val rawWeek = weekDates.map { d ->
            val v = byDate[d].orEmpty().sumOf { it.weightKg * it.reps }
            d to v
        }
        val maxVol = (rawWeek.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(100.0)
        val dailyBars = rawWeek.map { (d, v) ->
            val isToday = d == today
            val isRest = d in rDates && v <= 0.0
            val ratio = (v / maxVol).toFloat().coerceIn(0f, 1f)
            val fillRatio = when {
                v > 0.0 -> ratio.coerceAtLeast(0.25f)
                isRest -> 0.25f
                else -> 0.14f
            }
            DailyActivityBar(
                dayIso = d,
                dayLabel = if (isToday) "اليوم" else DateStreakUtils.arabicDayShort(d),
                volumeKg = v,
                fillRatio = fillRatio,
                isToday = isToday,
                isRest = isRest,
            )
        }

        val todayExercisesCount = tSets.mapTo(HashSet()) { it.exerciseId }.size
        val todayTargetTitle = if (tSets.isNotEmpty()) {
            val topMuscle = MuscleGroups.toArabic(tSets.first().muscleGroup)
            "تمرين $topMuscle والتركيز اليومي"
        } else {
            pkgs.firstOrNull()?.pkg?.name ?: "تمرين الصدر والتراي"
        }
        val todayMuscles = if (tSets.isNotEmpty()) {
            tSets.map { MuscleGroups.toArabic(it.muscleGroup) }.distinct()
        } else {
            pkgs.firstOrNull()?.items?.map { MuscleGroups.toArabic(it.exercise.muscleGroup) }?.distinct()
                ?: listOf("صدر علوي", "صدر مستوي", "ترايسبس")
        }

        HomeUiState(
            streak = streak,
            totalWorkoutDays = workoutDates.size,
            userLevel = (workoutDates.size / 3) + 1,
            isTodayRestWithoutSets = today in rDates && today !in workoutDates,
            todayTargetTitle = todayTargetTitle,
            todayExercisesCount = todayExercisesCount,
            todayMuscles = todayMuscles,
            estimatedCalories = estimatedCalories,
            totalVolumeText = DateStreakUtils.formatVolume(totalVolumeKg),
            weeklyHoursText = String.format(java.util.Locale.US, "%.1f", weeklyHours),
            activeWeekDays = weekDates.count { it in workoutDates },
            dailyBars = dailyBars,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    val statsUiState: StateFlow<StatsUiState> = combine(_todayIso, allSets) { today, aSets ->
        val doneSets = aSets.filter { it.isDone }
        val byDate = doneSets.groupBy { it.workoutDate }

        val sixWeekRaw = DateStreakUtils.lastSixWeeks(today).map { (label, dates) ->
            val volKg = dates.sumOf { d -> byDate[d].orEmpty().sumOf { it.weightKg * it.reps } }
            label to volKg
        }
        val maxVol = (sixWeekRaw.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1000.0)
        val sixWeeksBars = sixWeekRaw.mapIndexed { idx, (label, volKg) ->
            val isCurrent = idx == sixWeekRaw.lastIndex
            val ratio = (volKg / maxVol).toFloat().coerceIn(0f, 1f)
            val volText = when {
                volKg >= 1000.0 -> "${DateStreakUtils.formatWeight(volKg / 1000.0)}t"
                volKg > 0.0 -> "${volKg.toInt()}"
                else -> "0t"
            }
            WeeklyVolumeBar(
                label = label,
                volumeKg = volKg,
                volumeText = volText,
                ratio = ratio,
                isCurrent = isCurrent,
            )
        }
        val thisWeekTons = (sixWeeksBars.lastOrNull()?.volumeKg ?: 0.0) / 1000.0

        val topPRs = doneSets.groupBy { it.exerciseName }
            .mapValues { (_, list) -> list.maxOfOrNull { it.weightKg } ?: 0.0 }
            .entries
            .filter { it.value > 0.0 }
            .sortedByDescending { it.value }
            .take(4)
            .map { (name, maxW) ->
                PersonalRecordItem(
                    exerciseName = name,
                    maxWeightKg = maxW,
                    formattedWeight = DateStreakUtils.formatWeight(maxW),
                )
            }

        val sessions = byDate.entries
            .sortedByDescending { it.key }
            .map { (date, sets) ->
                val sessionVol = sets.sumOf { it.weightKg * it.reps }
                val grouped = sets.groupBy { it.exerciseName }
                val breakdown = grouped.entries.map { (exName, exSets) ->
                    val maxW = exSets.maxOfOrNull { it.weightKg } ?: 0.0
                    SessionExerciseBreakdown(
                        exerciseName = exName,
                        muscleArabic = MuscleGroups.toArabic(exSets.first().muscleGroup),
                        maxWeightKg = maxW,
                        maxWeightFormatted = DateStreakUtils.formatWeight(maxW),
                        sets = exSets.sortedBy { it.setNumber },
                    )
                }
                WorkoutSessionSummary(
                    date = date,
                    shortSlashAndDay = "${DateStreakUtils.shortSlashDate(date)} • ${DateStreakUtils.arabicDayFull(date)}",
                    fullArabicDate = DateStreakUtils.arabicDateFull(date),
                    primaryMuscleArabic = MuscleGroups.toArabic(sets.first().muscleGroup),
                    totalVolumeFormatted = DateStreakUtils.formatVolume(sessionVol),
                    exerciseCount = grouped.size,
                    setCount = sets.size,
                    exercises = breakdown,
                )
            }

        StatsUiState(
            sixWeeksBars = sixWeeksBars,
            thisWeekTonsFormatted = DateStreakUtils.formatWeight(thisWeekTons),
            topPRs = topPRs,
            workoutSessions = sessions,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatsUiState())

    private val _restTimer = MutableStateFlow(RestTimerState())
    val restTimer: StateFlow<RestTimerState> = _restTimer.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isAppReady = MutableStateFlow(false)
    val isAppReady: StateFlow<Boolean> = _isAppReady.asStateFlow()

    private val pendingSetEdits = HashMap<Long, PendingSetEdit>()

    init {
        NotificationChannels.ensureChannels(application)

        // Restore session offline-first immediately from cached DataStore + Room
        viewModelScope.launch(Dispatchers.IO) {
            val cachedUserId = prefs.cachedAuthUserId.first()
            val cachedEmail = prefs.cachedAuthEmail.first()
            val continueOffline = prefs.continueOffline.first()

            when {
                cachedUserId.isNotBlank() -> {
                    _authUiState.update {
                        it.copy(
                            isResolved = true,
                            isAuthenticated = true,
                            isOfflineMode = false,
                            userId = cachedUserId,
                            email = cachedEmail,
                        )
                    }
                    prepareSignedInUser(cachedUserId, showToast = false)
                }
                continueOffline -> {
                    _authUiState.update {
                        it.copy(
                            isResolved = true,
                            isAuthenticated = false,
                            isOfflineMode = true,
                            userId = "",
                            email = "",
                        )
                    }
                    repository.ensureSeeded("")
                }
                else -> {
                    _authUiState.update {
                        it.copy(
                            isResolved = true,
                            isAuthenticated = false,
                            isOfflineMode = false,
                            userId = "",
                            email = "",
                        )
                    }
                }
            }

            _isAppReady.value = true

            if (prefs.reminderEnabled.first()) {
                WorkoutReminderScheduler.scheduleDaily(
                    application,
                    prefs.reminderHour.first(),
                    prefs.reminderMinute.first(),
                )
            }
        }

        // Keep lastSyncMillis updated for the active signed-in user
        viewModelScope.launch {
            activeUserId.flatMapLatest { uid ->
                prefs.observeLastSyncTimestampMillis(uid)
            }.collect { lastSync ->
                _cloudSyncState.update { it.copy(lastSyncMillis = lastSync) }
            }
        }

        // Observe Supabase Auth session updates safely (persisted session refresh / remote sign-out)
        viewModelScope.launch(Dispatchers.IO) {
            authRepository.observeSessionStatus().collect { status ->
                when (status) {
                    is SessionStatus.Authenticated -> {
                        val user = status.session.user
                        val uid = user?.id.orEmpty()
                        val email = user?.email.orEmpty()
                        if (uid.isNotBlank()) {
                            val wasDifferentUser = _authUiState.value.userId != uid || !_authUiState.value.isAuthenticated
                            prefs.setAuthSessionCache(uid, email)
                            _authUiState.update {
                                it.copy(
                                    isResolved = true,
                                    isAuthenticated = true,
                                    isOfflineMode = false,
                                    userId = uid,
                                    email = email,
                                    isSubmitting = false,
                                    errorMessage = null,
                                )
                            }
                            if (wasDifferentUser) {
                                prepareSignedInUser(uid, showToast = false)
                            }
                        }
                    }
                    is SessionStatus.NotAuthenticated -> {
                        // Only force logout if Supabase explicitly emitted a sign-out event
                        if (status.isSignOut && _authUiState.value.isAuthenticated) {
                            prefs.clearAuthSessionCache()
                            _authUiState.update {
                                it.copy(
                                    isResolved = true,
                                    isAuthenticated = false,
                                    isOfflineMode = false,
                                    userId = "",
                                    email = "",
                                )
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }

        // Keep rest timer synced with foreground lock-screen service
        viewModelScope.launch {
            combine(prefs.restTimerSeconds, TimerStateBus.snapshot) { savedDefault, bus ->
                savedDefault to bus
            }.collect { (savedDefault, bus) ->
                _restTimer.update { current ->
                    if (bus.isRunning || bus.finishedJustNow || current.isRunning) {
                        RestTimerState(
                            selectedDurationSeconds = savedDefault,
                            totalSeconds = bus.totalSeconds,
                            remainingSeconds = bus.remainingSeconds,
                            isRunning = bus.isRunning,
                            finishedJustNow = bus.finishedJustNow,
                        )
                    } else {
                        RestTimerState(
                            selectedDurationSeconds = savedDefault,
                            totalSeconds = savedDefault,
                            remainingSeconds = if (current.remainingSeconds in 1 until current.totalSeconds) {
                                current.remainingSeconds
                            } else {
                                savedDefault
                            },
                            isRunning = false,
                            finishedJustNow = false,
                        )
                    }
                }
            }
        }

        // Midnight rollover check
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                val now = DateStreakUtils.todayIso()
                if (now != _todayIso.value) {
                    _todayIso.value = now
                }
            }
        }
    }

    private suspend fun prepareSignedInUser(userId: String, showToast: Boolean) {
        repository.claimOfflineDataForUser(userId)
        SyncScheduler.schedulePeriodicSync(getApplication())
        authRepository.syncProfileForUser(userId, _authUiState.value.email)
        performSyncInternal(userId, showToast = showToast)
        if (db.exerciseDao().count(userId) == 0) {
            repository.ensureSeeded(userId)
        }
    }

    fun signIn(email: String, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _authUiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
            when (val result = authRepository.signIn(email, password)) {
                is AuthActionResult.Authenticated -> {
                    _authUiState.update {
                        it.copy(
                            isResolved = true,
                            isAuthenticated = true,
                            isOfflineMode = false,
                            userId = result.userId,
                            email = result.email,
                            isSubmitting = false,
                            errorMessage = null,
                            infoMessage = null,
                        )
                    }
                    prepareSignedInUser(result.userId, showToast = false)
                    val welcomeTarget = result.username.ifBlank { result.fullName }
                    _snackbarMessage.value = if (welcomeTarget.isNotBlank()) {
                        "أهلاً بك يا $welcomeTarget"
                    } else {
                        "تم تسجيل الدخول بنجاح"
                    }
                }
                is AuthActionResult.EmailConfirmationRequired -> {
                    _authUiState.update {
                        it.copy(
                            isSubmitting = false,
                            infoMessage = "يرجى تأكيد بريدك الإلكتروني (${result.email}) ثم تسجيل الدخول.",
                        )
                    }
                }
                AuthActionResult.Cancelled -> {
                    _authUiState.update { it.copy(isSubmitting = false) }
                }
                is AuthActionResult.Error -> {
                    _authUiState.update {
                        it.copy(isSubmitting = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun signUp(fullName: String, username: String, email: String, password: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _authUiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
            when (val result = authRepository.signUp(fullName, username, email, password)) {
                is AuthActionResult.Authenticated -> {
                    _authUiState.update {
                        it.copy(
                            isResolved = true,
                            isAuthenticated = true,
                            isOfflineMode = false,
                            userId = result.userId,
                            email = result.email,
                            isSubmitting = false,
                            errorMessage = null,
                            infoMessage = null,
                        )
                    }
                    prepareSignedInUser(result.userId, showToast = false)
                    val welcomeTarget = result.username.ifBlank { result.fullName }
                    _snackbarMessage.value = if (welcomeTarget.isNotBlank()) {
                        "أهلاً بك يا $welcomeTarget — تم إنشاء حسابك بنجاح"
                    } else {
                        "تم إنشاء الحساب وتسجيل الدخول بنجاح"
                    }
                }
                is AuthActionResult.EmailConfirmationRequired -> {
                    _authUiState.update {
                        it.copy(
                            isSubmitting = false,
                            errorMessage = null,
                            infoMessage = "تم إنشاء الحساب! تم إرسال رابط التفعيل إلى ${result.email} — فعّل بريدك ثم سجّل الدخول.",
                        )
                    }
                }
                AuthActionResult.Cancelled -> {
                    _authUiState.update { it.copy(isSubmitting = false) }
                }
                is AuthActionResult.Error -> {
                    _authUiState.update {
                        it.copy(isSubmitting = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun signInWithGoogle(context: Context) {
        viewModelScope.launch {
            _authUiState.update { it.copy(isSubmitting = true, errorMessage = null, infoMessage = null) }
            when (val result = authRepository.signInWithGoogle(context)) {
                is AuthActionResult.Authenticated -> {
                    _authUiState.update {
                        it.copy(
                            isResolved = true,
                            isAuthenticated = true,
                            isOfflineMode = false,
                            userId = result.userId,
                            email = result.email,
                            isSubmitting = false,
                            errorMessage = null,
                            infoMessage = null,
                        )
                    }
                    viewModelScope.launch(Dispatchers.IO) {
                        prepareSignedInUser(result.userId, showToast = false)
                    }
                    val welcomeTarget = result.username.ifBlank { result.fullName }
                    _snackbarMessage.value = if (welcomeTarget.isNotBlank()) {
                        "أهلاً بك يا $welcomeTarget"
                    } else {
                        "تم تسجيل الدخول بحساب Google بنجاح"
                    }
                }
                is AuthActionResult.EmailConfirmationRequired -> {
                    _authUiState.update {
                        it.copy(
                            isSubmitting = false,
                            infoMessage = "يرجى تأكيد بريدك الإلكتروني (${result.email}) ثم تسجيل الدخول.",
                        )
                    }
                }
                AuthActionResult.Cancelled -> {
                    _authUiState.update { it.copy(isSubmitting = false) }
                }
                is AuthActionResult.Error -> {
                    _authUiState.update {
                        it.copy(isSubmitting = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun continueOffline() {
        viewModelScope.launch(Dispatchers.IO) {
            authRepository.continueOffline()
            repository.ensureSeeded("")
            _authUiState.update {
                it.copy(
                    isResolved = true,
                    isAuthenticated = false,
                    isOfflineMode = true,
                    userId = "",
                    email = "",
                    isSubmitting = false,
                    errorMessage = null,
                    infoMessage = null,
                )
            }
        }
    }

    fun openAuthScreenFromOffline() {
        viewModelScope.launch(Dispatchers.IO) {
            authRepository.openAuthScreenFromOffline()
            _authUiState.update {
                it.copy(
                    isOfflineMode = false,
                    errorMessage = null,
                    infoMessage = null,
                )
            }
        }
    }

    fun signOut() {
        viewModelScope.launch(Dispatchers.IO) {
            pendingSetEdits.values.forEach { it.job.cancel() }
            pendingSetEdits.clear()
            authRepository.signOut()
            _activeExerciseId.value = null
            _editingPackage.value = null
            _isPackageEditorOpen.value = false
            _currentTab.value = AppTab.HOME
            _profileEditState.value = false to null
            _authUiState.update {
                it.copy(
                    isResolved = true,
                    isAuthenticated = false,
                    isOfflineMode = false,
                    userId = "",
                    email = "",
                    isSubmitting = false,
                    errorMessage = null,
                    infoMessage = null,
                )
            }
            _cloudSyncState.value = CloudSyncUiState()
            _snackbarMessage.value = "تم تسجيل الخروج مع الحفاظ على بياناتك المحلية"
        }
    }

    fun updateProfile(fullName: String, username: String) {
        val uid = activeUserId.value
        viewModelScope.launch(Dispatchers.IO) {
            _profileEditState.value = true to null
            when (val result = authRepository.updateProfile(uid, fullName, username)) {
                is ProfileUpdateResult.Synced -> {
                    _profileEditState.value = false to null
                    _snackbarMessage.value = "تم حفظ وتحديث البروفايل سحابياً"
                }
                is ProfileUpdateResult.SavedOffline -> {
                    _profileEditState.value = false to null
                    _snackbarMessage.value = "تم الحفظ محلياً — سيتم التحديث سحابياً عند الاتصال"
                }
                is ProfileUpdateResult.Error -> {
                    _profileEditState.value = false to result.message
                }
            }
        }
    }

    fun clearProfileMessages() {
        _profileEditState.update { it.first to null }
    }

    fun clearAuthMessages() {
        _authUiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun syncNow() {
        val uid = activeUserId.value
        if (uid.isBlank()) {
            _snackbarMessage.value = "سجّل الدخول أولاً لتفعيل المزامنة السحابية"
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            authRepository.syncProfileForUser(uid, _authUiState.value.email)
            performSyncInternal(uid, showToast = true)
        }
    }

    private suspend fun performSyncInternal(userId: String, showToast: Boolean) {
        if (userId.isBlank()) return
        _cloudSyncState.update { it.copy(isSyncing = true, lastError = null) }
        when (val result = repository.syncWithSupabase(userId, prefs)) {
            is SyncResult.Success -> {
                _cloudSyncState.update {
                    it.copy(
                        isSyncing = false,
                        lastSyncMillis = result.timestampMillis,
                        lastError = null,
                    )
                }
                if (showToast) {
                    _snackbarMessage.value = "تمت المزامنة (رفع ${result.pushedCount} • جلب ${result.pulledCount})"
                }
            }
            is SyncResult.Skipped -> {
                _cloudSyncState.update { it.copy(isSyncing = false) }
                if (showToast) {
                    _snackbarMessage.value = result.reason
                }
            }
            is SyncResult.Failure -> {
                _cloudSyncState.update {
                    it.copy(isSyncing = false, lastError = result.message)
                }
                if (showToast) {
                    _snackbarMessage.value = "تعمل حالياً أوفلاين — ستتم المزامنة تلقائياً عند الاتصال"
                }
            }
        }
    }

    private fun scheduleBackgroundSyncIfSignedIn() {
        if (activeUserId.value.isNotBlank()) {
            SyncScheduler.enqueueImmediateSync(getApplication())
        }
    }

    fun selectTab(tab: AppTab) {
        if (_currentTab.value != tab) {
            _currentTab.value = tab
        }
    }

    fun selectActiveExercise(exerciseId: Long) {
        if (_activeExerciseId.value != exerciseId) {
            _activeExerciseId.value = exerciseId
        }
    }

    fun saveUserName(name: String) {
        viewModelScope.launch {
            prefs.setUserName(name)
        }
    }

    fun dismissWelcome() {
        viewModelScope.launch {
            prefs.dismissWelcome()
        }
    }

    fun saveBodyMetrics(weightKg: Double, fatPercent: Double) {
        saveFullBodyMeasurement(
            weightKg = weightKg,
            fatPercent = fatPercent,
            muscleMassKg = null,
            heightCm = bodyStatsUiState.value.currentHeightCm,
            chestCm = null,
            waistCm = null,
            armCm = null,
            thighCm = null,
            notes = null,
        )
    }

    fun saveFullBodyMeasurement(
        weightKg: Double,
        fatPercent: Double,
        muscleMassKg: Double?,
        heightCm: Double?,
        chestCm: Double?,
        waistCm: Double?,
        armCm: Double?,
        thighCm: Double?,
        notes: String?,
    ) {
        viewModelScope.launch {
            val cleanWeight = weightKg.coerceIn(20.0, 300.0)
            val cleanFat = fatPercent.coerceIn(2.0, 60.0)
            prefs.setBodyMetrics(cleanWeight, cleanFat)
            repository.addBodyMeasurement(
                BodyMeasurementEntity(
                    dateIso = _todayIso.value,
                    weightKg = cleanWeight,
                    bodyFatPercent = cleanFat,
                    muscleMassKg = muscleMassKg?.coerceIn(5.0, 200.0),
                    heightCm = heightCm?.coerceIn(80.0, 250.0),
                    chestCm = chestCm?.coerceIn(40.0, 220.0),
                    waistCm = waistCm?.coerceIn(30.0, 220.0),
                    armCm = armCm?.coerceIn(15.0, 90.0),
                    thighCm = thighCm?.coerceIn(25.0, 140.0),
                    notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                    userId = activeUserId.value,
                )
            )
            scheduleBackgroundSyncIfSignedIn()
            _snackbarMessage.value = "تم تسجيل الإحصائية الكاملة للمتدرب"
        }
    }

    fun deleteBodyMeasurement(id: Long) {
        viewModelScope.launch {
            repository.deleteBodyMeasurement(id)
            scheduleBackgroundSyncIfSignedIn()
            _snackbarMessage.value = "تم حذف سجل القياس"
        }
    }

    fun updateReminderSettings(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            prefs.setReminderSettings(enabled, hour, minute)
            val app = getApplication<Application>()
            if (enabled) {
                WorkoutReminderScheduler.scheduleDaily(app, hour, minute)
                _snackbarMessage.value = "تم ضبط تذكير التمرين اليومي"
            } else {
                WorkoutReminderScheduler.cancelDaily(app)
                _snackbarMessage.value = "تم إيقاف التذكير اليومي"
            }
        }
    }

    fun sendTestReminderNow() {
        viewModelScope.launch {
            val app = getApplication<Application>()
            WorkoutReminderScheduler.showReminderNotificationNow(app, userName.value)
            _snackbarMessage.value = "تم إرسال إشعار تجريبي لشريط الإشعارات وشاشة القفل"
        }
    }

    fun testTimerSoundNow() {
        val app = getApplication<Application>()
        RestTimerForegroundService.playCompletionSound(app)
        RestTimerForegroundService.vibrateDevice(app)
    }

    fun addExerciseToToday(exerciseId: Long, switchToTimerTab: Boolean = false) {
        viewModelScope.launch {
            repository.addExerciseToDate(_todayIso.value, exerciseId, activeUserId.value)
            _activeExerciseId.value = exerciseId
            if (switchToTimerTab) {
                _currentTab.value = AppTab.TIMER
            }
            scheduleBackgroundSyncIfSignedIn()
            _snackbarMessage.value = "تمت إضافة التمرين إلى جلسة اليوم"
        }
    }

    fun createExerciseInLibrary(
        name: String,
        muscleGroup: String,
        sets: Int,
        reps: Int,
        weightKg: Double,
        targetAreas: String = "",
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createCustomExercise(
                name = name,
                muscleGroup = muscleGroup,
                sets = sets,
                reps = reps,
                weightKg = weightKg,
                userId = activeUserId.value,
                targetAreas = targetAreas,
            )
            scheduleBackgroundSyncIfSignedIn()
            _snackbarMessage.value = "تمت إضافة التمرين الجديد"
        }
    }

    fun linkAliasToExercise(
        exercise: ExerciseEntity,
        alias: String,
        addToToday: Boolean = false,
        switchToTimerTab: Boolean = false,
        onLinked: ((ExerciseEntity) -> Unit)? = null,
    ) {
        if (alias.isBlank()) return
        viewModelScope.launch {
            repository.addAliasToExercise(exercise, alias, activeUserId.value)
            if (addToToday) {
                repository.addExerciseToDate(_todayIso.value, exercise.id, activeUserId.value)
                _activeExerciseId.value = exercise.id
                if (switchToTimerTab) {
                    _currentTab.value = AppTab.TIMER
                }
                scheduleBackgroundSyncIfSignedIn()
            }
            onLinked?.invoke(exercise)
            _snackbarMessage.value = "تم ربط الاسم كبديل لتمرين ${exercise.name}"
        }
    }

    fun updateExerciseInLibrary(exercise: ExerciseEntity) {
        viewModelScope.launch {
            repository.updateExercise(exercise)
            scheduleBackgroundSyncIfSignedIn()
            _snackbarMessage.value = "تم تعديل التمرين بنجاح"
        }
    }

    fun deleteExerciseFromLibrary(exerciseId: Long) {
        viewModelScope.launch {
            repository.deleteExercise(exerciseId)
            scheduleBackgroundSyncIfSignedIn()
            _snackbarMessage.value = "تم حذف التمرين من المكتبة"
        }
    }

    fun createCustomExercise(
        name: String,
        muscleGroup: String,
        targetAreas: String = "",
        onCreated: (Long) -> Unit = {},
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val newId = repository.createCustomExercise(
                name = name,
                muscleGroup = muscleGroup,
                userId = activeUserId.value,
                targetAreas = targetAreas,
            )
            scheduleBackgroundSyncIfSignedIn()
            onCreated(newId)
        }
    }

    private fun isTodayLockedAsRest(): Boolean = _todayIso.value in restDates.value

    fun addSetToExercise(workoutId: Long, exerciseId: Long) {
        if (isTodayLockedAsRest()) {
            _snackbarMessage.value = "اليوم راحة — اضغط على أيقونة الراحة لفتح التعديل"
            return
        }
        viewModelScope.launch {
            repository.addSetToExercise(workoutId, exerciseId, activeUserId.value)
            scheduleBackgroundSyncIfSignedIn()
        }
    }

    /**
     * Debounces rapid keystrokes (250ms) so typing weights/reps never triggers Room DB updates
     * and full Flow re-emissions on every character.
     */
    fun updateSet(row: FlatWorkoutSetRow, weightKg: Double, reps: Int) {
        if (isTodayLockedAsRest()) return
        pendingSetEdits[row.id]?.job?.cancel()
        val job = viewModelScope.launch {
            delay(250L)
            pendingSetEdits.remove(row.id)
            repository.updateSet(row.id, weightKg, reps)
            scheduleBackgroundSyncIfSignedIn()
        }
        pendingSetEdits[row.id] = PendingSetEdit(weightKg, reps, job)
    }

    fun toggleSetDone(row: FlatWorkoutSetRow) {
        if (isTodayLockedAsRest()) {
            _snackbarMessage.value = "اليوم راحة — اضغط على أيقونة الراحة لفتح التعديل"
            return
        }
        viewModelScope.launch {
            val pending = pendingSetEdits.remove(row.id)
            if (pending != null) {
                pending.job.cancel()
                repository.updateSet(row.id, pending.weightKg, pending.reps)
            }
            val isNowDone = repository.toggleSetDone(row, activeUserId.value)
            scheduleBackgroundSyncIfSignedIn()
            if (isNowDone) {
                startRestTimer(
                    durationSec = _restTimer.value.selectedDurationSeconds,
                    exerciseName = row.exerciseName,
                )
            }
        }
    }

    fun cycleSetType(row: FlatWorkoutSetRow) {
        if (isTodayLockedAsRest()) {
            _snackbarMessage.value = "اليوم راحة — اضغط على أيقونة الراحة لفتح التعديل"
            return
        }
        val nextType = WorkoutSetType.fromStorageKey(row.setType).next()
        viewModelScope.launch {
            repository.updateSetType(row.id, nextType.storageKey)
            scheduleBackgroundSyncIfSignedIn()
            _snackbarMessage.value = "نوع المجموعة: ${nextType.toastLabel}"
        }
    }

    fun deleteSet(setId: Long) {
        if (isTodayLockedAsRest()) {
            _snackbarMessage.value = "اليوم راحة — اضغط على أيقونة الراحة لفتح التعديل"
            return
        }
        pendingSetEdits.remove(setId)?.job?.cancel()
        viewModelScope.launch {
            repository.deleteSet(setId)
            scheduleBackgroundSyncIfSignedIn()
        }
    }

    fun removeExerciseFromToday(workoutId: Long, exerciseId: Long) {
        if (isTodayLockedAsRest()) {
            _snackbarMessage.value = "اليوم راحة — اضغط على أيقونة الراحة لفتح التعديل"
            return
        }
        viewModelScope.launch {
            repository.removeExerciseFromWorkout(workoutId, exerciseId)
            if (_activeExerciseId.value == exerciseId) {
                _activeExerciseId.value = null
            }
            scheduleBackgroundSyncIfSignedIn()
            _snackbarMessage.value = "تم حذف التمرين من جلسة اليوم"
        }
    }

    fun toggleTodayRestDay() {
        val wasRest = isTodayLockedAsRest()
        if (!wasRest) {
            pendingSetEdits.values.forEach { it.job.cancel() }
            pendingSetEdits.clear()
        }
        viewModelScope.launch {
            repository.toggleRestDay(_todayIso.value, activeUserId.value)
            scheduleBackgroundSyncIfSignedIn()
            _snackbarMessage.value = if (!wasRest) {
                "راحة اليوم مفعّلة — تم قفل التعديل على المجموعات 🌙"
            } else {
                "تم إلغاء راحة اليوم وإعادة فتح التعديل 💪"
            }
        }
    }

    // Packages
    fun openNewPackageEditor() {
        _editingPackage.value = null
        _isPackageEditorOpen.value = true
    }

    fun openEditPackageEditor(pkg: PackageWithItems) {
        _editingPackage.value = pkg
        _isPackageEditorOpen.value = true
    }

    fun closePackageEditor() {
        _isPackageEditorOpen.value = false
        _editingPackage.value = null
    }

    fun savePackage(
        packageId: Long?,
        name: String,
        description: String?,
        items: List<PackageItemDraft>,
    ) {
        if (name.isBlank() || items.isEmpty()) return
        viewModelScope.launch {
            repository.savePackage(packageId, name, description, items, activeUserId.value)
            _isPackageEditorOpen.value = false
            _editingPackage.value = null
            scheduleBackgroundSyncIfSignedIn()
            _snackbarMessage.value = "تم حفظ الباكدج بنجاح"
        }
    }

    fun deleteCustomPackage(packageId: Long) {
        viewModelScope.launch {
            repository.deleteCustomPackage(packageId)
            scheduleBackgroundSyncIfSignedIn()
            _snackbarMessage.value = "تم حذف الباكدج"
        }
    }

    fun addPackageToToday(packageId: Long) {
        viewModelScope.launch {
            repository.addPackageToDate(packageId, _todayIso.value, activeUserId.value)
            _currentTab.value = AppTab.TIMER
            scheduleBackgroundSyncIfSignedIn()
            _snackbarMessage.value = "تمت إضافة الباكدج لتمارين اليوم"
        }
    }

    private fun currentExerciseTitle(): String {
        val activeId = _activeExerciseId.value
        val sets = todaySets.value
        return sets.firstOrNull { it.exerciseId == activeId }?.exerciseName
            ?: sets.firstOrNull()?.exerciseName
            ?: "مؤقت الراحة"
    }

    fun adjustTimer(deltaSeconds: Int) {
        val app = getApplication<Application>()
        val cur = _restTimer.value
        if (cur.isRunning && deltaSeconds == 15) {
            RestTimerForegroundService.add15Seconds(app)
            return
        }
        val next = (cur.remainingSeconds + deltaSeconds).coerceIn(5, 3600)
        val newTotal = maxOf(cur.totalSeconds, next)
        viewModelScope.launch {
            prefs.setRestTimerSeconds(next)
        }
        if (cur.isRunning) {
            RestTimerForegroundService.start(app, next, newTotal, currentExerciseTitle())
        } else {
            _restTimer.value = cur.copy(
                selectedDurationSeconds = next,
                totalSeconds = newTotal,
                remainingSeconds = next,
                finishedJustNow = false,
            )
        }
    }

    fun toggleRestTimerRunPause() {
        val app = getApplication<Application>()
        val state = _restTimer.value
        if (state.isRunning) {
            RestTimerForegroundService.pause(app)
        } else {
            val startFrom = if (state.remainingSeconds <= 0) state.selectedDurationSeconds else state.remainingSeconds
            val total = if (state.remainingSeconds <= 0) state.selectedDurationSeconds else state.totalSeconds
            RestTimerForegroundService.start(app, startFrom, total, currentExerciseTitle())
        }
    }

    fun resetRestTimer() {
        RestTimerForegroundService.stop(getApplication())
        val selected = _restTimer.value.selectedDurationSeconds
        _restTimer.value = RestTimerState(
            selectedDurationSeconds = selected,
            totalSeconds = selected,
            remainingSeconds = selected,
            isRunning = false,
            finishedJustNow = false,
        )
    }

    private fun startRestTimer(durationSec: Int, exerciseName: String) {
        RestTimerForegroundService.start(
            context = getApplication(),
            remainingSec = durationSec,
            totalSec = durationSec,
            exerciseName = exerciseName,
        )
    }

    // Backup / Restore
    suspend fun exportBackupJson(): String = repository.exportBackupJson(activeUserId.value)

    fun importBackupJson(json: String) {
        viewModelScope.launch {
            val result = repository.importBackupJson(json, activeUserId.value)
            if (result.isSuccess) {
                scheduleBackgroundSyncIfSignedIn()
            }
            _snackbarMessage.value = if (result.isSuccess) {
                "تم استيراد النسخة الاحتياطية بنجاح"
            } else {
                "تعذر قراءة ملف النسخة الاحتياطية"
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }
}
