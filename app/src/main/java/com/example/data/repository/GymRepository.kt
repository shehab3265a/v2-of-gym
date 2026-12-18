package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.catalog.CatalogExerciseSpec
import com.example.core.catalog.ExerciseCatalog
import com.example.core.catalog.ExerciseMatcher
import com.example.core.database.AppDatabase
import com.example.core.database.BodyMeasurementEntity
import com.example.core.database.ExerciseAliasEntity
import com.example.core.database.ExerciseEntity
import com.example.core.database.FlatWorkoutSetRow
import com.example.core.database.MediaStatus
import com.example.core.database.PackageEntity
import com.example.core.database.PackageItemEntity
import com.example.core.database.PackageWithItems
import com.example.core.database.RestDayEntity
import com.example.core.database.SyncStatus
import com.example.core.database.WorkoutEntity
import com.example.core.database.WorkoutSetEntity
import com.example.core.preferences.UserPreferencesRepository
import com.example.data.remote.RemoteBodyMeasurementDto
import com.example.data.remote.RemoteExerciseDto
import com.example.data.remote.RemotePackageDto
import com.example.data.remote.RemotePackageItemDto
import com.example.data.remote.RemoteRestDayDto
import com.example.data.remote.RemoteWorkoutDto
import com.example.data.remote.RemoteWorkoutSetDto
import com.example.data.remote.SupabaseClientProvider
import com.example.data.remote.SyncTimestampUtils
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class PackageItemDraft(
    val exerciseId: Long,
    val sets: Int,
    val reps: Int,
    val weightKg: Double,
)

sealed interface SyncResult {
    data class Success(val pushedCount: Int, val pulledCount: Int, val timestampMillis: Long) : SyncResult
    data class Skipped(val reason: String) : SyncResult
    data class Failure(val message: String) : SyncResult
}

class GymRepository(private val db: AppDatabase) {
    private val exerciseDao = db.exerciseDao()
    private val exerciseAliasDao = db.exerciseAliasDao()
    private val workoutDao = db.workoutDao()
    private val packageDao = db.packageDao()
    private val restDayDao = db.restDayDao()
    private val bodyMeasurementDao = db.bodyMeasurementDao()

    companion object {
        private val syncMutex = Mutex()
    }

    fun observeExercises(userId: String = ""): Flow<List<ExerciseEntity>> =
        exerciseDao.observeAll(userId)

    fun observeExerciseAliases(userId: String = ""): Flow<List<ExerciseAliasEntity>> =
        exerciseAliasDao.observeAll(userId)

    fun observeSetsForDate(date: String, userId: String = ""): Flow<List<FlatWorkoutSetRow>> =
        workoutDao.observeSetsForDate(date, userId)

    fun observeAllSets(userId: String = ""): Flow<List<FlatWorkoutSetRow>> =
        workoutDao.observeAllSets(userId)

    fun observeAllRestDates(userId: String = ""): Flow<List<String>> =
        restDayDao.observeAllRestDates(userId)

    fun observeAllPackages(userId: String = ""): Flow<List<PackageWithItems>> =
        packageDao.observeAllPackagesWithItems(userId).map { packages ->
            packages.map { pkgWithItems ->
                pkgWithItems.copy(
                    items = pkgWithItems.items.filter { !it.item.isDeleted && !it.exercise.isDeleted }
                )
            }
        }

    fun observeBodyMeasurements(userId: String = ""): Flow<List<BodyMeasurementEntity>> =
        bodyMeasurementDao.observeAll(userId)

    suspend fun addBodyMeasurement(measurement: BodyMeasurementEntity): Long {
        val now = System.currentTimeMillis()
        return bodyMeasurementDao.insert(
            measurement.copy(
                updatedAt = now,
                isDeleted = false,
                syncStatus = SyncStatus.PENDING,
            )
        )
    }

    suspend fun deleteBodyMeasurement(id: Long) {
        bodyMeasurementDao.softDeleteById(id, System.currentTimeMillis())
    }

    suspend fun ensureSeeded(userId: String = "") {
        db.withTransaction {
            if (exerciseDao.count(userId) > 0) {
                exerciseDao.migrateLegacyTriceps(userId)
                exerciseDao.migrateLegacyBiceps(userId)
                exerciseDao.migrateLegacyAbs(userId)
            }

            val now = System.currentTimeMillis()
            val existingRows = exerciseDao.getAllIncludingDeletedOnce(userId)
            val byExerciseId = HashMap<String, ExerciseEntity>(existingRows.size)
            val byNormalizedName = HashMap<String, ExerciseEntity>(existingRows.size)
            for (row in existingRows) {
                if (row.exerciseId.isNotBlank()) {
                    byExerciseId.putIfAbsent(row.exerciseId, row)
                }
                val norm = ExerciseMatcher.normalizeText(row.name)
                if (norm.isNotEmpty()) {
                    byNormalizedName.putIfAbsent(norm, row)
                }
            }

            val rowByCatalogId = HashMap<String, Long>(ExerciseCatalog.allSeedExercises.size)
            val aliasesToInsert = mutableListOf<ExerciseAliasEntity>()

            for (spec in ExerciseCatalog.allSeedExercises) {
                val matchedExisting = byExerciseId[spec.exerciseId]
                    ?: byNormalizedName[ExerciseMatcher.normalizeText(spec.displayNameAr)]
                    ?: byNormalizedName[ExerciseMatcher.normalizeText(spec.primaryName)]
                    ?: spec.legacySeedNames.firstNotNullOfOrNull { legacy ->
                        byNormalizedName[ExerciseMatcher.normalizeText(legacy)]
                    }

                val rowId = if (matchedExisting != null) {
                    val needsMetadataUpdate = !matchedExisting.isCustom && (
                        matchedExisting.exerciseId != spec.exerciseId ||
                            matchedExisting.primaryName != spec.primaryName ||
                            matchedExisting.muscleGroup != spec.muscleGroup ||
                            matchedExisting.secondaryMuscleGroups != spec.secondaryMuscleGroups ||
                            matchedExisting.targetAreas != spec.targetAreas ||
                            matchedExisting.mediaPath != spec.mediaPath ||
                            matchedExisting.mediaStatus != spec.mediaStatus ||
                            matchedExisting.instructions != spec.instructions
                        )
                    if (needsMetadataUpdate) {
                        exerciseDao.update(
                            matchedExisting.copy(
                                exerciseId = spec.exerciseId,
                                primaryName = spec.primaryName,
                                muscleGroup = spec.muscleGroup,
                                secondaryMuscleGroups = spec.secondaryMuscleGroups,
                                targetAreas = spec.targetAreas,
                                mediaPath = spec.mediaPath,
                                mediaStatus = spec.mediaStatus,
                                instructions = spec.instructions,
                            )
                        )
                    }
                    matchedExisting.id
                } else {
                    exerciseDao.insert(
                        ExerciseEntity(
                            name = spec.displayNameAr,
                            muscleGroup = spec.muscleGroup,
                            isCustom = false,
                            defaultSets = spec.defaultSets,
                            defaultReps = spec.defaultReps,
                            defaultWeightKg = spec.defaultWeightKg,
                            userId = userId,
                            updatedAt = now,
                            exerciseId = spec.exerciseId,
                            primaryName = spec.primaryName,
                            secondaryMuscleGroups = spec.secondaryMuscleGroups,
                            targetAreas = spec.targetAreas,
                            mediaPath = spec.mediaPath,
                            mediaStatus = spec.mediaStatus,
                            instructions = spec.instructions,
                        )
                    )
                }

                rowByCatalogId[spec.exerciseId] = rowId
                collectSeedAliasesForSpec(spec, rowId, userId, now, aliasesToInsert)
            }

            // Ensure custom exercises also have a normalized alias for their own name
            for (row in existingRows) {
                if (row.isCustom && !row.isDeleted) {
                    val stableId = row.exerciseId.ifBlank { "custom_${row.id}" }
                    val norm = ExerciseMatcher.normalizeText(row.name)
                    if (norm.isNotEmpty()) {
                        aliasesToInsert.add(
                            ExerciseAliasEntity(
                                exerciseRowId = row.id,
                                exerciseId = stableId,
                                alias = row.name,
                                normalizedAlias = norm,
                                language = if (row.name.any { it in '\u0600'..'\u06FF' }) "ar" else "en",
                                isUserAdded = true,
                                userId = userId,
                                createdAt = now,
                            )
                        )
                    }
                }
            }

            if (aliasesToInsert.isNotEmpty()) {
                exerciseAliasDao.insertAllIgnore(aliasesToInsert)
            }

            fun catalogRowId(catalogExerciseId: String): Long =
                rowByCatalogId[catalogExerciseId] ?: rowByCatalogId.values.first()

            if (packageDao.count(userId) == 0 && rowByCatalogId.isNotEmpty()) {
                val chestTriId = packageDao.insertPackage(
                    PackageEntity(
                        name = "تمرين الصدر والتراي",
                        description = "Chest & Triceps Hypertrophy",
                        isPreset = true,
                        userId = userId,
                        updatedAt = now,
                    )
                )
                packageDao.insertPackageItems(
                    listOf(
                        PackageItemEntity(packageId = chestTriId, exerciseId = catalogRowId("chest_barbell_bench_press"), sets = 4, reps = 10, weightKg = 80.0, userId = userId, updatedAt = now),
                        PackageItemEntity(packageId = chestTriId, exerciseId = catalogRowId("chest_incline_dumbbell_press"), sets = 3, reps = 12, weightKg = 30.0, userId = userId, updatedAt = now),
                        PackageItemEntity(packageId = chestTriId, exerciseId = catalogRowId("triceps_cable_triceps_pushdown"), sets = 3, reps = 15, weightKg = 25.0, userId = userId, updatedAt = now),
                    )
                )

                val backBiId = packageDao.insertPackage(
                    PackageEntity(
                        name = "الظهر والبايسبس",
                        description = "Back & Biceps Pull Day",
                        isPreset = true,
                        userId = userId,
                        updatedAt = now,
                    )
                )
                packageDao.insertPackageItems(
                    listOf(
                        PackageItemEntity(packageId = backBiId, exerciseId = catalogRowId("back_lat_pulldown"), sets = 4, reps = 12, weightKg = 65.0, userId = userId, updatedAt = now),
                        PackageItemEntity(packageId = backBiId, exerciseId = catalogRowId("back_bent_over_barbell_row"), sets = 4, reps = 10, weightKg = 70.0, userId = userId, updatedAt = now),
                        PackageItemEntity(packageId = backBiId, exerciseId = catalogRowId("biceps_alternating_dumbbell_curl"), sets = 3, reps = 12, weightKg = 16.0, userId = userId, updatedAt = now),
                    )
                )

                val legDayId = packageDao.insertPackage(
                    PackageEntity(
                        name = "الأرجل والأكتاف",
                        description = "Lower Body & Shoulders",
                        isPreset = true,
                        userId = userId,
                        updatedAt = now,
                    )
                )
                packageDao.insertPackageItems(
                    listOf(
                        PackageItemEntity(packageId = legDayId, exerciseId = catalogRowId("legs_barbell_back_squat"), sets = 4, reps = 8, weightKg = 110.0, userId = userId, updatedAt = now),
                        PackageItemEntity(packageId = legDayId, exerciseId = catalogRowId("legs_leg_press"), sets = 4, reps = 12, weightKg = 180.0, userId = userId, updatedAt = now),
                        PackageItemEntity(packageId = legDayId, exerciseId = catalogRowId("shoulders_seated_dumbbell_shoulder_press"), sets = 4, reps = 10, weightKg = 26.0, userId = userId, updatedAt = now),
                    )
                )
            }
        }
    }

    private fun collectSeedAliasesForSpec(
        spec: CatalogExerciseSpec,
        rowId: Long,
        userId: String,
        now: Long,
        out: MutableList<ExerciseAliasEntity>,
    ) {
        val seenNorms = HashSet<String>()
        fun addIfNew(raw: String, lang: String) {
            val clean = raw.trim()
            val norm = ExerciseMatcher.normalizeText(clean)
            if (clean.isNotEmpty() && norm.isNotEmpty() && seenNorms.add(norm)) {
                out.add(
                    ExerciseAliasEntity(
                        exerciseRowId = rowId,
                        exerciseId = spec.exerciseId,
                        alias = clean,
                        normalizedAlias = norm,
                        language = lang,
                        isUserAdded = false,
                        userId = userId,
                        createdAt = now,
                    )
                )
            }
        }
        addIfNew(spec.primaryName, "en")
        addIfNew(spec.displayNameAr, "ar")
        spec.egyptianAliases.forEach { addIfNew(it, "ar") }
        spec.legacySeedNames.forEach { addIfNew(it, "ar") }
    }

    /**
     * Automatically attaches offline guest data (userId == "") to a newly signed-in account
     * without overwriting any existing records belonging to that userId.
     */
    suspend fun claimOfflineDataForUser(targetUserId: String) {
        if (targetUserId.isBlank()) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            val hasOfflineWorkouts = workoutDao.getAllWorkoutsIncludingDeletedOnce("").isNotEmpty()
            val hasOfflineCustomExercises = exerciseDao.getAllIncludingDeletedOnce("").any { it.isCustom }
            val hasOfflineCustomPackages = packageDao.getAllPackagesOnce("").any { !it.isPreset }
            val hasOfflineMeasurements = bodyMeasurementDao.getAllOnce("").isNotEmpty()
            val hasOfflineRestDays = restDayDao.getAllRestDaysOnce("").isNotEmpty()

            // If targetUserId already has seeded data and offline guest only had untouched defaults,
            // leave offline defaults untouched or clean only if user actually logged offline activity.
            val userAlreadyHasExercises = exerciseDao.count(targetUserId) > 0
            val offlineHasUserContent = hasOfflineWorkouts || hasOfflineCustomExercises ||
                hasOfflineCustomPackages || hasOfflineMeasurements || hasOfflineRestDays

            if (userAlreadyHasExercises && !offlineHasUserContent) {
                return@withTransaction
            }

            exerciseDao.claimOfflineRows(targetUserId, now)
            exerciseAliasDao.claimOfflineAliases(targetUserId)
            packageDao.claimOfflinePackages(targetUserId, now)
            packageDao.claimOfflinePackageItems(targetUserId, now)
            bodyMeasurementDao.claimOfflineRows(targetUserId, now)

            val offlineWorkouts = workoutDao.getAllWorkoutsIncludingDeletedOnce("")
            for (offlineWorkout in offlineWorkouts) {
                val existingTargetWorkout = workoutDao.getWorkoutByDateAnyStateOnce(offlineWorkout.date, targetUserId)
                if (existingTargetWorkout == null) {
                    workoutDao.updateWorkout(
                        offlineWorkout.copy(
                            userId = targetUserId,
                            updatedAt = now,
                            syncStatus = SyncStatus.PENDING,
                        )
                    )
                } else {
                    workoutDao.moveSetsToWorkout(
                        sourceWorkoutId = offlineWorkout.id,
                        targetWorkoutId = existingTargetWorkout.id,
                        targetUserId = targetUserId,
                        now = now,
                    )
                    if (existingTargetWorkout.isDeleted && !offlineWorkout.isDeleted) {
                        workoutDao.updateWorkout(
                            existingTargetWorkout.copy(
                                isDeleted = false,
                                updatedAt = now,
                                syncStatus = SyncStatus.PENDING,
                            )
                        )
                    }
                    workoutDao.deleteWorkoutById(offlineWorkout.id)
                }
            }
            workoutDao.claimOfflineSets(targetUserId, now)

            val offlineRestDays = restDayDao.getAllRestDaysOnce("")
            for (rd in offlineRestDays) {
                val existing = restDayDao.getByUserAndDateOnce(targetUserId, rd.date)
                if (existing == null) {
                    restDayDao.insert(
                        rd.copy(
                            userId = targetUserId,
                            updatedAt = now,
                            syncStatus = SyncStatus.PENDING,
                        )
                    )
                }
                restDayDao.deleteByDate(rd.date, "")
            }
        }
    }

    private suspend fun getOrCreateWorkoutId(date: String, userId: String): Long {
        val now = System.currentTimeMillis()
        val anyExisting = workoutDao.getWorkoutByDateAnyStateOnce(date, userId)
        if (anyExisting != null) {
            if (anyExisting.isDeleted) {
                workoutDao.updateWorkout(
                    anyExisting.copy(
                        isDeleted = false,
                        updatedAt = now,
                        syncStatus = SyncStatus.PENDING,
                    )
                )
            }
            return anyExisting.id
        }
        val insertedId = workoutDao.insertWorkout(
            WorkoutEntity(
                date = date,
                userId = userId,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING,
            )
        )
        if (insertedId != -1L) return insertedId
        return workoutDao.getWorkoutByDateAnyStateOnce(date, userId)!!.id
    }

    suspend fun createCustomExercise(
        name: String,
        muscleGroup: String,
        sets: Int = 3,
        reps: Int = 12,
        weightKg: Double = 20.0,
        userId: String = "",
        targetAreas: String = "",
        secondaryMuscleGroups: String = "",
    ): Long {
        val now = System.currentTimeMillis()
        val trimmed = name.trim()
        val stableId = "custom_${UUID.randomUUID().toString().take(8)}"
        return db.withTransaction {
            val rowId = exerciseDao.insert(
                ExerciseEntity(
                    name = trimmed,
                    muscleGroup = muscleGroup,
                    isCustom = true,
                    defaultSets = sets.coerceIn(1, 20),
                    defaultReps = reps.coerceIn(1, 200),
                    defaultWeightKg = weightKg.coerceAtLeast(0.0),
                    userId = userId,
                    updatedAt = now,
                    syncStatus = SyncStatus.PENDING,
                    exerciseId = stableId,
                    primaryName = trimmed,
                    secondaryMuscleGroups = secondaryMuscleGroups.trim(),
                    targetAreas = targetAreas.trim(),
                    mediaPath = "",
                    mediaStatus = MediaStatus.NOT_AVAILABLE,
                )
            )
            val norm = ExerciseMatcher.normalizeText(trimmed)
            if (norm.isNotEmpty()) {
                exerciseAliasDao.insertIgnore(
                    ExerciseAliasEntity(
                        exerciseRowId = rowId,
                        exerciseId = stableId,
                        alias = trimmed,
                        normalizedAlias = norm,
                        language = if (trimmed.any { it in '\u0600'..'\u06FF' }) "ar" else "en",
                        isUserAdded = true,
                        userId = userId,
                        createdAt = now,
                    )
                )
            }
            rowId
        }
    }

    suspend fun addAliasToExercise(
        exercise: ExerciseEntity,
        rawAlias: String,
        userId: String = "",
    ): Boolean {
        val clean = rawAlias.trim()
        val norm = ExerciseMatcher.normalizeText(clean)
        if (clean.isEmpty() || norm.isEmpty()) return false
        val stableId = exercise.exerciseId.ifBlank { "custom_${exercise.id}" }
        val lang = if (clean.any { it in '\u0600'..'\u06FF' }) "ar" else "en"
        val insertedId = exerciseAliasDao.insertIgnore(
            ExerciseAliasEntity(
                exerciseRowId = exercise.id,
                exerciseId = stableId,
                alias = clean,
                normalizedAlias = norm,
                language = lang,
                isUserAdded = true,
                userId = userId,
                createdAt = System.currentTimeMillis(),
            )
        )
        return insertedId != -1L
    }

    suspend fun updateExercise(exercise: ExerciseEntity) {
        exerciseDao.update(
            exercise.copy(
                updatedAt = System.currentTimeMillis(),
                syncStatus = SyncStatus.PENDING,
            )
        )
    }

    suspend fun deleteExercise(exerciseId: Long) {
        exerciseDao.softDeleteById(exerciseId, System.currentTimeMillis())
    }

    suspend fun addExerciseToDate(date: String, exerciseId: Long, userId: String = "") {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val workoutId = getOrCreateWorkoutId(date, userId)
            val existingForToday = workoutDao.getSetsForWorkoutExerciseOnce(workoutId, exerciseId)
            val nextStartNumber = (existingForToday.maxOfOrNull { it.setNumber } ?: 0) + 1

            val exercise = exerciseDao.getByIdOnce(exerciseId)
            val lastPlayed = workoutDao.getRecentDoneSetsForExercise(exerciseId, date, userId)
            val defaultSetsCount = (exercise?.defaultSets ?: 3).coerceIn(1, 12)
            val defaultWeight = lastPlayed.firstOrNull()?.weightKg ?: exercise?.defaultWeightKg ?: 20.0
            val defaultReps = lastPlayed.firstOrNull()?.reps ?: exercise?.defaultReps ?: 12

            val setsToInsert = (0 until defaultSetsCount).map { index ->
                val refSet = lastPlayed.getOrNull(index)
                WorkoutSetEntity(
                    workoutId = workoutId,
                    exerciseId = exerciseId,
                    setNumber = nextStartNumber + index,
                    weightKg = refSet?.weightKg ?: defaultWeight,
                    reps = refSet?.reps ?: defaultReps,
                    isDone = false,
                    setType = refSet?.setType ?: "normal",
                    userId = userId,
                    updatedAt = now,
                    syncStatus = SyncStatus.PENDING,
                )
            }
            workoutDao.insertSets(setsToInsert)
            restDayDao.softDeleteByDate(date, userId, now)
        }
    }

    suspend fun addSetToExercise(workoutId: Long, exerciseId: Long, userId: String = "") {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = workoutDao.getSetsForWorkoutExerciseOnce(workoutId, exerciseId)
            val last = existing.lastOrNull()
            val nextSetNumber = (existing.maxOfOrNull { it.setNumber } ?: 0) + 1
            val resolvedUserId = last?.userId ?: workoutDao.getWorkoutByIdOnce(workoutId)?.userId ?: userId
            workoutDao.insertSet(
                WorkoutSetEntity(
                    workoutId = workoutId,
                    exerciseId = exerciseId,
                    setNumber = nextSetNumber,
                    weightKg = last?.weightKg ?: 20.0,
                    reps = last?.reps ?: 10,
                    isDone = false,
                    userId = resolvedUserId,
                    updatedAt = now,
                    syncStatus = SyncStatus.PENDING,
                )
            )
        }
    }

    suspend fun updateSet(setId: Long, weightKg: Double, reps: Int) {
        workoutDao.updateSetValues(
            setId = setId,
            weightKg = weightKg.coerceAtLeast(0.0),
            reps = reps.coerceAtLeast(0),
            updatedAt = System.currentTimeMillis(),
        )
    }

    suspend fun toggleSetDone(row: FlatWorkoutSetRow, userId: String = ""): Boolean {
        val now = System.currentTimeMillis()
        val newDone = !row.isDone
        workoutDao.updateSetDone(setId = row.id, isDone = newDone, updatedAt = now)
        if (newDone) {
            val workoutUserId = workoutDao.getWorkoutByIdOnce(row.workoutId)?.userId ?: userId
            restDayDao.softDeleteByDate(row.workoutDate, workoutUserId, now)
        }
        return newDone
    }

    suspend fun updateSetType(setId: Long, setType: String) {
        workoutDao.updateSetType(
            setId = setId,
            setType = setType,
            updatedAt = System.currentTimeMillis(),
        )
    }

    suspend fun deleteSet(setId: Long) {
        workoutDao.softDeleteSetById(setId, System.currentTimeMillis())
    }

    suspend fun removeExerciseFromWorkout(workoutId: Long, exerciseId: Long) {
        workoutDao.softDeleteExerciseFromWorkout(workoutId, exerciseId, System.currentTimeMillis())
    }

    suspend fun toggleRestDay(date: String, userId: String = "") {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = restDayDao.getByUserAndDateOnce(userId, date)
            if (existing != null && !existing.isDeleted) {
                restDayDao.softDeleteByDate(date, userId, now)
            } else if (existing != null) {
                restDayDao.insert(
                    existing.copy(
                        isDeleted = false,
                        updatedAt = now,
                        syncStatus = SyncStatus.PENDING,
                    )
                )
            } else {
                restDayDao.insert(
                    RestDayEntity(
                        date = date,
                        userId = userId,
                        updatedAt = now,
                        syncStatus = SyncStatus.PENDING,
                    )
                )
            }
        }
    }

    suspend fun savePackage(
        packageId: Long?,
        name: String,
        description: String?,
        items: List<PackageItemDraft>,
        userId: String = "",
    ) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val targetId = if (packageId == null || packageId == 0L) {
                packageDao.insertPackage(
                    PackageEntity(
                        name = name.trim(),
                        description = description?.trim()?.takeIf { it.isNotEmpty() },
                        isPreset = false,
                        userId = userId,
                        updatedAt = now,
                        syncStatus = SyncStatus.PENDING,
                    )
                )
            } else {
                val existing = packageDao.getPackageByIdOnce(packageId)
                if (existing != null && !existing.isDeleted) {
                    packageDao.updatePackage(
                        existing.copy(
                            name = name.trim(),
                            description = description?.trim()?.takeIf { it.isNotEmpty() },
                            updatedAt = now,
                            syncStatus = SyncStatus.PENDING,
                        )
                    )
                    packageDao.softDeleteItemsByPackageId(packageId, now)
                    packageId
                } else {
                    packageDao.insertPackage(
                        PackageEntity(
                            name = name.trim(),
                            description = description?.trim()?.takeIf { it.isNotEmpty() },
                            isPreset = false,
                            userId = userId,
                            updatedAt = now,
                            syncStatus = SyncStatus.PENDING,
                        )
                    )
                }
            }
            val resolvedUserId = packageDao.getPackageByIdOnce(targetId)?.userId ?: userId
            val entities = items.map { draft ->
                PackageItemEntity(
                    packageId = targetId,
                    exerciseId = draft.exerciseId,
                    sets = draft.sets.coerceIn(1, 20),
                    reps = draft.reps.coerceIn(1, 200),
                    weightKg = draft.weightKg.coerceAtLeast(0.0),
                    userId = resolvedUserId,
                    updatedAt = now,
                    syncStatus = SyncStatus.PENDING,
                )
            }
            packageDao.insertPackageItems(entities)
        }
    }

    suspend fun deleteCustomPackage(packageId: Long) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            packageDao.softDeleteItemsByPackageId(packageId, now)
            packageDao.softDeleteCustomPackage(packageId, now)
        }
    }

    suspend fun addPackageToDate(packageId: Long, date: String, userId: String = "") {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val pkg = packageDao.getPackageWithItemsOnce(packageId) ?: return@withTransaction
            val resolvedUserId = pkg.pkg.userId.ifBlank { userId }
            val workoutId = getOrCreateWorkoutId(date, resolvedUserId)
            val toInsert = mutableListOf<WorkoutSetEntity>()
            for (itemWithExercise in pkg.items.filter { !it.item.isDeleted && !it.exercise.isDeleted }) {
                val item = itemWithExercise.item
                val existing = workoutDao.getSetsForWorkoutExerciseOnce(workoutId, item.exerciseId)
                val startNum = (existing.maxOfOrNull { it.setNumber } ?: 0) + 1
                for (i in 0 until item.sets) {
                    toInsert.add(
                        WorkoutSetEntity(
                            workoutId = workoutId,
                            exerciseId = item.exerciseId,
                            setNumber = startNum + i,
                            weightKg = item.weightKg,
                            reps = item.reps,
                            isDone = false,
                            userId = resolvedUserId,
                            updatedAt = now,
                            syncStatus = SyncStatus.PENDING,
                        )
                    )
                }
            }
            if (toInsert.isNotEmpty()) {
                workoutDao.insertSets(toInsert)
                restDayDao.softDeleteByDate(date, resolvedUserId, now)
            }
        }
    }

    /**
     * Offline-First Bidirectional Sync with Supabase PostgREST:
     * 1. Push all local PENDING rows (inserts, updates, soft-deletes) in FK order.
     * 2. Pull remote rows where updated_at > lastSyncTimestamp and upsert using Last-Write-Wins.
     */
    suspend fun syncWithSupabase(
        userId: String,
        prefs: UserPreferencesRepository,
    ): SyncResult = syncMutex.withLock {
        if (userId.isBlank()) {
            return@withLock SyncResult.Skipped("المستخدم غير مسجل الدخول")
        }
        val client = SupabaseClientProvider.clientOrNull()
            ?: return@withLock SyncResult.Skipped("إعدادات Supabase غير مضافة بعد")

        val session = client.auth.currentSessionOrNull()
        val sessionUserId = session?.user?.id ?: client.auth.currentUserOrNull()?.id
        if (session == null || sessionUserId != userId) {
            return@withLock SyncResult.Skipped("الجلسة السحابية غير نشطة")
        }

        return@withLock try {
            var pushedCount = 0
            var pulledCount = 0
            val syncStartedAt = System.currentTimeMillis()

            // --- PHASE 1: PUSH LOCAL PENDING CHANGES ---

            // 1.1 Exercises
            val pendingExercises = exerciseDao.getPendingSyncOnce(userId)
            if (pendingExercises.isNotEmpty()) {
                val dtos = pendingExercises.map { ex ->
                    RemoteExerciseDto(
                        id = ex.remoteId,
                        userId = userId,
                        name = ex.name,
                        muscleGroup = ex.muscleGroup,
                        isCustom = ex.isCustom,
                        defaultSets = ex.defaultSets,
                        defaultReps = ex.defaultReps,
                        defaultWeightKg = ex.defaultWeightKg,
                        updatedAt = SyncTimestampUtils.toIsoUtc(ex.updatedAt),
                        isDeleted = ex.isDeleted,
                    )
                }
                client.from("exercises").upsert(dtos)
                pendingExercises.forEach { exerciseDao.markSyncedByRemoteId(it.remoteId, it.updatedAt) }
                pushedCount += pendingExercises.size
            }

            // 1.2 Workouts
            val pendingWorkouts = workoutDao.getPendingWorkoutsSyncOnce(userId)
            for (workout in pendingWorkouts) {
                val dto = RemoteWorkoutDto(
                    id = workout.remoteId,
                    userId = userId,
                    date = workout.date,
                    title = workout.title,
                    notes = workout.notes,
                    updatedAt = SyncTimestampUtils.toIsoUtc(workout.updatedAt),
                    isDeleted = workout.isDeleted,
                )
                try {
                    client.from("workouts").upsert(dto)
                    workoutDao.markWorkoutSyncedByRemoteId(workout.remoteId, workout.updatedAt)
                    pushedCount++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Handle unique (user_id, date) collision when two devices created workouts on the same day offline
                    val existingRemote = runCatching {
                        client.from("workouts").select {
                            filter {
                                eq("user_id", userId)
                                eq("date", workout.date)
                            }
                        }.decodeList<RemoteWorkoutDto>().firstOrNull()
                    }.getOrNull()

                    if (existingRemote != null) {
                        val merged = workout.copy(
                            remoteId = existingRemote.id,
                            updatedAt = maxOf(workout.updatedAt, SyncTimestampUtils.parseToMillis(existingRemote.updatedAt)),
                        )
                        workoutDao.updateWorkout(merged)
                        client.from("workouts").upsert(
                            dto.copy(
                                id = existingRemote.id,
                                updatedAt = SyncTimestampUtils.toIsoUtc(merged.updatedAt),
                            )
                        )
                        workoutDao.markWorkoutSyncedByRemoteId(existingRemote.id, merged.updatedAt)
                        pushedCount++
                    } else {
                        throw e
                    }
                }
            }

            // 1.3 Packages
            val pendingPackages = packageDao.getPendingPackagesSyncOnce(userId)
            if (pendingPackages.isNotEmpty()) {
                val dtos = pendingPackages.map { pkg ->
                    RemotePackageDto(
                        id = pkg.remoteId,
                        userId = userId,
                        name = pkg.name,
                        description = pkg.description,
                        isPreset = pkg.isPreset,
                        updatedAt = SyncTimestampUtils.toIsoUtc(pkg.updatedAt),
                        isDeleted = pkg.isDeleted,
                    )
                }
                client.from("packages").upsert(dtos)
                pendingPackages.forEach { packageDao.markPackageSyncedByRemoteId(it.remoteId, it.updatedAt) }
                pushedCount += pendingPackages.size
            }

            // 1.4 Workout Sets
            val pendingSets = workoutDao.getPendingSetsSyncOnce(userId)
            if (pendingSets.isNotEmpty()) {
                val setDtos = mutableListOf<RemoteWorkoutSetDto>()
                for (set in pendingSets) {
                    val parentWorkout = workoutDao.getWorkoutByIdOnce(set.workoutId) ?: continue
                    val parentExercise = exerciseDao.getByIdOnce(set.exerciseId) ?: continue
                    setDtos.add(
                        RemoteWorkoutSetDto(
                            id = set.remoteId,
                            userId = userId,
                            workoutId = parentWorkout.remoteId,
                            exerciseId = parentExercise.remoteId,
                            setNumber = set.setNumber,
                            weightKg = set.weightKg,
                            reps = set.reps,
                            isDone = set.isDone,
                            setType = set.setType,
                            updatedAt = SyncTimestampUtils.toIsoUtc(set.updatedAt),
                            isDeleted = set.isDeleted,
                        )
                    )
                }
                if (setDtos.isNotEmpty()) {
                    client.from("workout_sets").upsert(setDtos)
                    pendingSets.forEach { workoutDao.markSetSyncedByRemoteId(it.remoteId, it.updatedAt) }
                    pushedCount += setDtos.size
                }
            }

            // 1.5 Package Items
            val pendingPackageItems = packageDao.getPendingPackageItemsSyncOnce(userId)
            if (pendingPackageItems.isNotEmpty()) {
                val itemDtos = mutableListOf<RemotePackageItemDto>()
                for (item in pendingPackageItems) {
                    val parentPkg = packageDao.getPackageByIdOnce(item.packageId) ?: continue
                    val parentExercise = exerciseDao.getByIdOnce(item.exerciseId) ?: continue
                    itemDtos.add(
                        RemotePackageItemDto(
                            id = item.remoteId,
                            userId = userId,
                            packageId = parentPkg.remoteId,
                            exerciseId = parentExercise.remoteId,
                            sets = item.sets,
                            reps = item.reps,
                            weightKg = item.weightKg,
                            updatedAt = SyncTimestampUtils.toIsoUtc(item.updatedAt),
                            isDeleted = item.isDeleted,
                        )
                    )
                }
                if (itemDtos.isNotEmpty()) {
                    client.from("package_items").upsert(itemDtos)
                    pendingPackageItems.forEach { packageDao.markPackageItemSyncedByRemoteId(it.remoteId, it.updatedAt) }
                    pushedCount += itemDtos.size
                }
            }

            // 1.6 Rest Days
            val pendingRestDays = restDayDao.getPendingSyncOnce(userId)
            for (rd in pendingRestDays) {
                val dto = RemoteRestDayDto(
                    id = rd.remoteId,
                    userId = userId,
                    date = rd.date,
                    updatedAt = SyncTimestampUtils.toIsoUtc(rd.updatedAt),
                    isDeleted = rd.isDeleted,
                )
                try {
                    client.from("rest_days").upsert(dto)
                    restDayDao.markSyncedByRemoteId(rd.remoteId, rd.updatedAt)
                    pushedCount++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val existingRemote = runCatching {
                        client.from("rest_days").select {
                            filter {
                                eq("user_id", userId)
                                eq("date", rd.date)
                            }
                        }.decodeList<RemoteRestDayDto>().firstOrNull()
                    }.getOrNull()
                    if (existingRemote != null) {
                        val mergedUpdated = maxOf(rd.updatedAt, SyncTimestampUtils.parseToMillis(existingRemote.updatedAt))
                        restDayDao.insert(
                            rd.copy(
                                remoteId = existingRemote.id,
                                updatedAt = mergedUpdated,
                            )
                        )
                        client.from("rest_days").upsert(
                            dto.copy(
                                id = existingRemote.id,
                                updatedAt = SyncTimestampUtils.toIsoUtc(mergedUpdated),
                            )
                        )
                        restDayDao.markSyncedByRemoteId(existingRemote.id, mergedUpdated)
                        pushedCount++
                    } else {
                        throw e
                    }
                }
            }

            // 1.7 Body Measurements
            val pendingMeasurements = bodyMeasurementDao.getPendingSyncOnce(userId)
            if (pendingMeasurements.isNotEmpty()) {
                val dtos = pendingMeasurements.map { bm ->
                    RemoteBodyMeasurementDto(
                        id = bm.remoteId,
                        userId = userId,
                        recordedAtMillis = bm.recordedAtMillis,
                        dateIso = bm.dateIso,
                        weightKg = bm.weightKg,
                        bodyFatPercent = bm.bodyFatPercent,
                        muscleMassKg = bm.muscleMassKg,
                        heightCm = bm.heightCm,
                        chestCm = bm.chestCm,
                        waistCm = bm.waistCm,
                        armCm = bm.armCm,
                        thighCm = bm.thighCm,
                        notes = bm.notes,
                        updatedAt = SyncTimestampUtils.toIsoUtc(bm.updatedAt),
                        isDeleted = bm.isDeleted,
                    )
                }
                client.from("body_measurements").upsert(dtos)
                pendingMeasurements.forEach { bodyMeasurementDao.markSyncedByRemoteId(it.remoteId, it.updatedAt) }
                pushedCount += pendingMeasurements.size
            }

            // --- PHASE 2: PULL REMOTE CHANGES (LWW) ---
            val lastSyncMillis = prefs.getLastSyncTimestampMillis(userId)
            val sinceIso = if (lastSyncMillis > 0L) {
                SyncTimestampUtils.toIsoUtc((lastSyncMillis - 5_000L).coerceAtLeast(0L))
            } else {
                null
            }

            val remoteExercises = client.from("exercises").select {
                filter {
                    eq("user_id", userId)
                    if (sinceIso != null) gt("updated_at", sinceIso)
                }
            }.decodeList<RemoteExerciseDto>()

            val remoteWorkouts = client.from("workouts").select {
                filter {
                    eq("user_id", userId)
                    if (sinceIso != null) gt("updated_at", sinceIso)
                }
            }.decodeList<RemoteWorkoutDto>()

            val remotePackages = client.from("packages").select {
                filter {
                    eq("user_id", userId)
                    if (sinceIso != null) gt("updated_at", sinceIso)
                }
            }.decodeList<RemotePackageDto>()

            val remoteWorkoutSets = client.from("workout_sets").select {
                filter {
                    eq("user_id", userId)
                    if (sinceIso != null) gt("updated_at", sinceIso)
                }
            }.decodeList<RemoteWorkoutSetDto>()

            val remotePackageItems = client.from("package_items").select {
                filter {
                    eq("user_id", userId)
                    if (sinceIso != null) gt("updated_at", sinceIso)
                }
            }.decodeList<RemotePackageItemDto>()

            val remoteRestDays = client.from("rest_days").select {
                filter {
                    eq("user_id", userId)
                    if (sinceIso != null) gt("updated_at", sinceIso)
                }
            }.decodeList<RemoteRestDayDto>()

            val remoteMeasurements = client.from("body_measurements").select {
                filter {
                    eq("user_id", userId)
                    if (sinceIso != null) gt("updated_at", sinceIso)
                }
            }.decodeList<RemoteBodyMeasurementDto>()

            db.withTransaction {
                // 2.1 Exercises
                for (r in remoteExercises) {
                    val remoteTs = SyncTimestampUtils.parseToMillis(r.updatedAt)
                    val local = exerciseDao.getByRemoteIdOnce(r.id)
                    if (local == null || remoteTs >= local.updatedAt) {
                        val normRemoteName = ExerciseMatcher.normalizeText(r.name)
                        val matchedCatalog = if (!r.isCustom) {
                            ExerciseCatalog.allSeedExercises.firstOrNull { spec ->
                                ExerciseMatcher.normalizeText(spec.displayNameAr) == normRemoteName ||
                                    ExerciseMatcher.normalizeText(spec.primaryName) == normRemoteName ||
                                    spec.legacySeedNames.any { ExerciseMatcher.normalizeText(it) == normRemoteName }
                            }
                        } else null

                        val entity = ExerciseEntity(
                            id = local?.id ?: 0,
                            name = r.name,
                            muscleGroup = matchedCatalog?.muscleGroup ?: r.muscleGroup,
                            isCustom = r.isCustom,
                            defaultSets = r.defaultSets,
                            defaultReps = r.defaultReps,
                            defaultWeightKg = r.defaultWeightKg,
                            remoteId = r.id,
                            userId = userId,
                            updatedAt = remoteTs,
                            isDeleted = r.isDeleted,
                            syncStatus = SyncStatus.SYNCED,
                            exerciseId = local?.exerciseId?.ifBlank { null } ?: matchedCatalog?.exerciseId ?: "remote_${r.id.take(8)}",
                            primaryName = local?.primaryName?.ifBlank { null } ?: matchedCatalog?.primaryName ?: r.name,
                            secondaryMuscleGroups = local?.secondaryMuscleGroups?.ifBlank { null } ?: matchedCatalog?.secondaryMuscleGroups.orEmpty(),
                            targetAreas = local?.targetAreas?.ifBlank { null } ?: matchedCatalog?.targetAreas.orEmpty(),
                            mediaPath = local?.mediaPath?.ifBlank { null } ?: matchedCatalog?.mediaPath.orEmpty(),
                            mediaStatus = local?.mediaStatus?.takeIf { it != MediaStatus.NOT_AVAILABLE } ?: matchedCatalog?.mediaStatus ?: MediaStatus.NOT_AVAILABLE,
                            instructions = local?.instructions?.ifBlank { null } ?: matchedCatalog?.instructions.orEmpty(),
                        )
                        if (local == null) exerciseDao.insert(entity) else exerciseDao.update(entity)
                        pulledCount++
                    }
                }

                // 2.2 Workouts
                for (r in remoteWorkouts) {
                    val remoteTs = SyncTimestampUtils.parseToMillis(r.updatedAt)
                    val localByRemote = workoutDao.getWorkoutByRemoteIdOnce(r.id)
                    val localByDate = localByRemote ?: workoutDao.getWorkoutByDateAnyStateOnce(r.date, userId)
                    if (localByDate == null || remoteTs >= localByDate.updatedAt) {
                        val entity = WorkoutEntity(
                            id = localByDate?.id ?: 0,
                            date = r.date,
                            title = r.title,
                            notes = r.notes,
                            remoteId = r.id,
                            userId = userId,
                            updatedAt = remoteTs,
                            isDeleted = r.isDeleted,
                            syncStatus = SyncStatus.SYNCED,
                        )
                        if (localByDate == null) workoutDao.insertWorkout(entity) else workoutDao.updateWorkout(entity)
                        pulledCount++
                    }
                }

                // 2.3 Packages
                for (r in remotePackages) {
                    val remoteTs = SyncTimestampUtils.parseToMillis(r.updatedAt)
                    val local = packageDao.getPackageByRemoteIdOnce(r.id)
                    if (local == null || remoteTs >= local.updatedAt) {
                        val entity = PackageEntity(
                            id = local?.id ?: 0,
                            name = r.name,
                            description = r.description,
                            isPreset = r.isPreset,
                            remoteId = r.id,
                            userId = userId,
                            updatedAt = remoteTs,
                            isDeleted = r.isDeleted,
                            syncStatus = SyncStatus.SYNCED,
                        )
                        if (local == null) packageDao.insertPackage(entity) else packageDao.updatePackage(entity)
                        pulledCount++
                    }
                }

                // 2.4 Workout Sets
                for (r in remoteWorkoutSets) {
                    val remoteTs = SyncTimestampUtils.parseToMillis(r.updatedAt)
                    val parentWorkout = workoutDao.getWorkoutByRemoteIdOnce(r.workoutId) ?: continue
                    val parentExercise = exerciseDao.getByRemoteIdOnce(r.exerciseId) ?: continue
                    val local = workoutDao.getSetByRemoteIdOnce(r.id)
                    if (local == null || remoteTs >= local.updatedAt) {
                        val entity = WorkoutSetEntity(
                            id = local?.id ?: 0,
                            workoutId = parentWorkout.id,
                            exerciseId = parentExercise.id,
                            setNumber = r.setNumber,
                            weightKg = r.weightKg,
                            reps = r.reps,
                            isDone = r.isDone,
                            setType = r.setType,
                            remoteId = r.id,
                            userId = userId,
                            updatedAt = remoteTs,
                            isDeleted = r.isDeleted,
                            syncStatus = SyncStatus.SYNCED,
                        )
                        if (local == null) workoutDao.insertSet(entity) else workoutDao.updateSet(entity)
                        pulledCount++
                    }
                }

                // 2.5 Package Items
                for (r in remotePackageItems) {
                    val remoteTs = SyncTimestampUtils.parseToMillis(r.updatedAt)
                    val parentPkg = packageDao.getPackageByRemoteIdOnce(r.packageId) ?: continue
                    val parentExercise = exerciseDao.getByRemoteIdOnce(r.exerciseId) ?: continue
                    val local = packageDao.getPackageItemByRemoteIdOnce(r.id)
                    if (local == null || remoteTs >= local.updatedAt) {
                        packageDao.insertPackageItem(
                            PackageItemEntity(
                                id = local?.id ?: 0,
                                packageId = parentPkg.id,
                                exerciseId = parentExercise.id,
                                sets = r.sets,
                                reps = r.reps,
                                weightKg = r.weightKg,
                                remoteId = r.id,
                                userId = userId,
                                updatedAt = remoteTs,
                                isDeleted = r.isDeleted,
                                syncStatus = SyncStatus.SYNCED,
                            )
                        )
                        pulledCount++
                    }
                }

                // 2.6 Rest Days
                for (r in remoteRestDays) {
                    val remoteTs = SyncTimestampUtils.parseToMillis(r.updatedAt)
                    val local = restDayDao.getByRemoteIdOnce(r.id)
                        ?: restDayDao.getByUserAndDateOnce(userId, r.date)
                    if (local == null || remoteTs >= local.updatedAt) {
                        restDayDao.insert(
                            RestDayEntity(
                                date = r.date,
                                remoteId = r.id,
                                userId = userId,
                                updatedAt = remoteTs,
                                isDeleted = r.isDeleted,
                                syncStatus = SyncStatus.SYNCED,
                            )
                        )
                        pulledCount++
                    }
                }

                // 2.7 Body Measurements
                for (r in remoteMeasurements) {
                    val remoteTs = SyncTimestampUtils.parseToMillis(r.updatedAt)
                    val local = bodyMeasurementDao.getByRemoteIdOnce(r.id)
                    if (local == null || remoteTs >= local.updatedAt) {
                        bodyMeasurementDao.insert(
                            BodyMeasurementEntity(
                                id = local?.id ?: 0,
                                recordedAtMillis = r.recordedAtMillis,
                                dateIso = r.dateIso,
                                weightKg = r.weightKg,
                                bodyFatPercent = r.bodyFatPercent,
                                muscleMassKg = r.muscleMassKg,
                                heightCm = r.heightCm,
                                chestCm = r.chestCm,
                                waistCm = r.waistCm,
                                armCm = r.armCm,
                                thighCm = r.thighCm,
                                notes = r.notes,
                                remoteId = r.id,
                                userId = userId,
                                updatedAt = remoteTs,
                                isDeleted = r.isDeleted,
                                syncStatus = SyncStatus.SYNCED,
                            )
                        )
                        pulledCount++
                    }
                }
            }

            prefs.setLastSyncTimestampMillis(userId, syncStartedAt)
            SyncResult.Success(
                pushedCount = pushedCount,
                pulledCount = pulledCount,
                timestampMillis = syncStartedAt,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SyncResult.Failure(e.message ?: "تعذر الاتصال بالسحابة")
        }
    }

    suspend fun exportBackupJson(userId: String = ""): String {
        val exercises = exerciseDao.getAllOnce(userId)
        val workouts = workoutDao.getAllWorkoutsOnce(userId)
        val sets = workoutDao.getAllRawSetsOnce(userId)
        val packages = packageDao.getAllPackagesOnce(userId)
        val packageItems = packageDao.getAllPackageItemsOnce(userId)
        val restDays = restDayDao.getAllRestDaysOnce(userId)
        val bodyMeasurements = bodyMeasurementDao.getAllOnce(userId)

        val root = JSONObject()
        root.put("version", 5)
        root.put("exportedAt", System.currentTimeMillis())

        root.put("exercises", JSONArray().apply {
            exercises.forEach { ex ->
                put(JSONObject().apply {
                    put("id", ex.id)
                    put("remoteId", ex.remoteId)
                    put("name", ex.name)
                    put("muscleGroup", ex.muscleGroup)
                    put("isCustom", ex.isCustom)
                    put("defaultSets", ex.defaultSets)
                    put("defaultReps", ex.defaultReps)
                    put("defaultWeightKg", ex.defaultWeightKg)
                    put("exerciseId", ex.exerciseId)
                    put("primaryName", ex.primaryName)
                    put("secondaryMuscleGroups", ex.secondaryMuscleGroups)
                    put("targetAreas", ex.targetAreas)
                    put("mediaPath", ex.mediaPath)
                    put("mediaStatus", ex.mediaStatus)
                    put("instructions", ex.instructions)
                })
            }
        })
        root.put("workouts", JSONArray().apply {
            workouts.forEach { w ->
                put(JSONObject().apply {
                    put("id", w.id)
                    put("remoteId", w.remoteId)
                    put("date", w.date)
                    put("title", w.title ?: JSONObject.NULL)
                    put("notes", w.notes ?: JSONObject.NULL)
                })
            }
        })
        root.put("workoutSets", JSONArray().apply {
            sets.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("remoteId", s.remoteId)
                    put("workoutId", s.workoutId)
                    put("exerciseId", s.exerciseId)
                    put("setNumber", s.setNumber)
                    put("weightKg", s.weightKg)
                    put("reps", s.reps)
                    put("isDone", s.isDone)
                    put("setType", s.setType)
                })
            }
        })
        root.put("packages", JSONArray().apply {
            packages.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("remoteId", p.remoteId)
                    put("name", p.name)
                    put("description", p.description ?: JSONObject.NULL)
                    put("isPreset", p.isPreset)
                })
            }
        })
        root.put("packageItems", JSONArray().apply {
            packageItems.forEach { pi ->
                put(JSONObject().apply {
                    put("id", pi.id)
                    put("remoteId", pi.remoteId)
                    put("packageId", pi.packageId)
                    put("exerciseId", pi.exerciseId)
                    put("sets", pi.sets)
                    put("reps", pi.reps)
                    put("weightKg", pi.weightKg)
                })
            }
        })
        root.put("restDays", JSONArray().apply {
            restDays.forEach { rd -> put(rd.date) }
        })
        root.put("bodyMeasurements", JSONArray().apply {
            bodyMeasurements.forEach { bm ->
                put(JSONObject().apply {
                    put("remoteId", bm.remoteId)
                    put("recordedAtMillis", bm.recordedAtMillis)
                    put("dateIso", bm.dateIso)
                    put("weightKg", bm.weightKg)
                    put("bodyFatPercent", bm.bodyFatPercent)
                    put("muscleMassKg", bm.muscleMassKg ?: JSONObject.NULL)
                    put("heightCm", bm.heightCm ?: JSONObject.NULL)
                    put("chestCm", bm.chestCm ?: JSONObject.NULL)
                    put("waistCm", bm.waistCm ?: JSONObject.NULL)
                    put("armCm", bm.armCm ?: JSONObject.NULL)
                    put("thighCm", bm.thighCm ?: JSONObject.NULL)
                    put("notes", bm.notes ?: JSONObject.NULL)
                })
            }
        })
        return root.toString(2)
    }

    suspend fun importBackupJson(rawJson: String, userId: String = ""): Result<Unit> = runCatching {
        val root = JSONObject(rawJson)
        val exercisesArr = root.getJSONArray("exercises")
        val workoutsArr = root.getJSONArray("workouts")
        val setsArr = root.getJSONArray("workoutSets")
        val packagesArr = root.optJSONArray("packages") ?: JSONArray()
        val packageItemsArr = root.optJSONArray("packageItems") ?: JSONArray()
        val restDaysArr = root.optJSONArray("restDays") ?: JSONArray()
        val bodyArr = root.optJSONArray("bodyMeasurements") ?: JSONArray()
        val now = System.currentTimeMillis()

        db.withTransaction {
            // Soft-delete only the active user's local records so other local accounts stay safe
            exerciseDao.getAllOnce(userId).forEach { exerciseDao.softDeleteById(it.id, now) }
            workoutDao.getAllWorkoutsOnce(userId).forEach { workout ->
                workoutDao.getAllRawSetsOnce(userId)
                    .filter { it.workoutId == workout.id }
                    .forEach { workoutDao.softDeleteSetById(it.id, now) }
                workoutDao.updateWorkout(workout.copy(isDeleted = true, updatedAt = now, syncStatus = SyncStatus.PENDING))
            }
            packageDao.getAllPackagesOnce(userId).forEach { pkg ->
                packageDao.softDeleteItemsByPackageId(pkg.id, now)
                packageDao.updatePackage(pkg.copy(isDeleted = true, updatedAt = now, syncStatus = SyncStatus.PENDING))
            }
            restDayDao.getAllRestDaysOnce(userId).forEach { restDayDao.softDeleteByDate(it.date, userId, now) }
            bodyMeasurementDao.getAllOnce(userId).forEach { bodyMeasurementDao.softDeleteById(it.id, now) }

            val exMap = mutableMapOf<Long, Long>()
            for (i in 0 until exercisesArr.length()) {
                val obj = exercisesArr.getJSONObject(i)
                val oldId = obj.getLong("id")
                val exName = obj.getString("name")
                val newId = exerciseDao.insert(
                    ExerciseEntity(
                        name = exName,
                        muscleGroup = obj.getString("muscleGroup"),
                        isCustom = obj.optBoolean("isCustom", false),
                        defaultSets = obj.optInt("defaultSets", 3),
                        defaultReps = obj.optInt("defaultReps", 12),
                        defaultWeightKg = obj.optDouble("defaultWeightKg", 20.0),
                        remoteId = UUID.randomUUID().toString(),
                        userId = userId,
                        updatedAt = now,
                        syncStatus = SyncStatus.PENDING,
                        exerciseId = obj.optString("exerciseId", "").ifBlank { "imported_$oldId" },
                        primaryName = obj.optString("primaryName", "").ifBlank { exName },
                        secondaryMuscleGroups = obj.optString("secondaryMuscleGroups", ""),
                        targetAreas = obj.optString("targetAreas", ""),
                        mediaPath = obj.optString("mediaPath", ""),
                        mediaStatus = obj.optString("mediaStatus", MediaStatus.NOT_AVAILABLE),
                        instructions = obj.optString("instructions", ""),
                    )
                )
                exMap[oldId] = newId
            }

            val workoutMap = mutableMapOf<Long, Long>()
            for (i in 0 until workoutsArr.length()) {
                val obj = workoutsArr.getJSONObject(i)
                val oldId = obj.getLong("id")
                val date = obj.getString("date")
                val existingSameDate = workoutDao.getWorkoutByDateAnyStateOnce(date, userId)
                val newId = if (existingSameDate != null) {
                    workoutDao.updateWorkout(
                        existingSameDate.copy(
                            title = obj.optString("title").takeIf { it.isNotBlank() && it != "null" },
                            notes = obj.optString("notes").takeIf { it.isNotBlank() && it != "null" },
                            isDeleted = false,
                            updatedAt = now,
                            syncStatus = SyncStatus.PENDING,
                        )
                    )
                    existingSameDate.id
                } else {
                    workoutDao.insertWorkout(
                        WorkoutEntity(
                            date = date,
                            title = obj.optString("title").takeIf { it.isNotBlank() && it != "null" },
                            notes = obj.optString("notes").takeIf { it.isNotBlank() && it != "null" },
                            remoteId = UUID.randomUUID().toString(),
                            userId = userId,
                            updatedAt = now,
                            syncStatus = SyncStatus.PENDING,
                        )
                    )
                }
                if (newId != -1L) workoutMap[oldId] = newId
            }

            val setsToInsert = mutableListOf<WorkoutSetEntity>()
            for (i in 0 until setsArr.length()) {
                val obj = setsArr.getJSONObject(i)
                val wId = workoutMap[obj.getLong("workoutId")] ?: continue
                val eId = exMap[obj.getLong("exerciseId")] ?: continue
                setsToInsert.add(
                    WorkoutSetEntity(
                        workoutId = wId,
                        exerciseId = eId,
                        setNumber = obj.getInt("setNumber"),
                        weightKg = obj.getDouble("weightKg"),
                        reps = obj.getInt("reps"),
                        isDone = obj.optBoolean("isDone", false),
                        setType = obj.optString("setType", "normal").ifBlank { "normal" },
                        remoteId = UUID.randomUUID().toString(),
                        userId = userId,
                        updatedAt = now,
                        syncStatus = SyncStatus.PENDING,
                    )
                )
            }
            workoutDao.insertSets(setsToInsert)

            val pkgMap = mutableMapOf<Long, Long>()
            for (i in 0 until packagesArr.length()) {
                val obj = packagesArr.getJSONObject(i)
                val oldId = obj.getLong("id")
                val newId = packageDao.insertPackage(
                    PackageEntity(
                        name = obj.getString("name"),
                        description = obj.optString("description").takeIf { it.isNotBlank() && it != "null" },
                        isPreset = obj.optBoolean("isPreset", false),
                        remoteId = UUID.randomUUID().toString(),
                        userId = userId,
                        updatedAt = now,
                        syncStatus = SyncStatus.PENDING,
                    )
                )
                pkgMap[oldId] = newId
            }

            val itemsToInsert = mutableListOf<PackageItemEntity>()
            for (i in 0 until packageItemsArr.length()) {
                val obj = packageItemsArr.getJSONObject(i)
                val pId = pkgMap[obj.getLong("packageId")] ?: continue
                val eId = exMap[obj.getLong("exerciseId")] ?: continue
                itemsToInsert.add(
                    PackageItemEntity(
                        packageId = pId,
                        exerciseId = eId,
                        sets = obj.getInt("sets"),
                        reps = obj.getInt("reps"),
                        weightKg = obj.getDouble("weightKg"),
                        remoteId = UUID.randomUUID().toString(),
                        userId = userId,
                        updatedAt = now,
                        syncStatus = SyncStatus.PENDING,
                    )
                )
            }
            packageDao.insertPackageItems(itemsToInsert)

            for (i in 0 until restDaysArr.length()) {
                val rdDate = restDaysArr.getString(i)
                val existing = restDayDao.getByUserAndDateOnce(userId, rdDate)
                restDayDao.insert(
                    RestDayEntity(
                        date = rdDate,
                        remoteId = existing?.remoteId ?: UUID.randomUUID().toString(),
                        userId = userId,
                        updatedAt = now,
                        isDeleted = false,
                        syncStatus = SyncStatus.PENDING,
                    )
                )
            }

            val bodyList = mutableListOf<BodyMeasurementEntity>()
            for (i in 0 until bodyArr.length()) {
                val obj = bodyArr.getJSONObject(i)
                fun optNullableDouble(key: String): Double? =
                    if (obj.isNull(key)) null else obj.optDouble(key).takeIf { !it.isNaN() }
                bodyList.add(
                    BodyMeasurementEntity(
                        recordedAtMillis = obj.optLong("recordedAtMillis", now),
                        dateIso = obj.getString("dateIso"),
                        weightKg = obj.getDouble("weightKg"),
                        bodyFatPercent = obj.getDouble("bodyFatPercent"),
                        muscleMassKg = optNullableDouble("muscleMassKg"),
                        heightCm = optNullableDouble("heightCm"),
                        chestCm = optNullableDouble("chestCm"),
                        waistCm = optNullableDouble("waistCm"),
                        armCm = optNullableDouble("armCm"),
                        thighCm = optNullableDouble("thighCm"),
                        notes = obj.optString("notes").takeIf { it.isNotBlank() && it != "null" },
                        remoteId = UUID.randomUUID().toString(),
                        userId = userId,
                        updatedAt = now,
                        syncStatus = SyncStatus.PENDING,
                    )
                )
            }
            if (bodyList.isNotEmpty()) {
                bodyMeasurementDao.insertAll(bodyList)
            }
        }
    }
}
