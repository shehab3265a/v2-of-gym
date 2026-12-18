package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises WHERE userId = :userId AND isDeleted = 0 ORDER BY isCustom ASC, id ASC")
    fun observeAll(userId: String = ""): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE userId = :userId AND isDeleted = 0 ORDER BY isCustom ASC, id ASC")
    suspend fun getAllOnce(userId: String = ""): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE userId = :userId")
    suspend fun getAllIncludingDeletedOnce(userId: String): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE id = :id LIMIT 1")
    suspend fun getByIdOnce(id: Long): ExerciseEntity?

    @Query("SELECT * FROM exercises WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteIdOnce(remoteId: String): ExerciseEntity?

    @Query("SELECT * FROM exercises WHERE userId = :userId AND syncStatus = 'PENDING'")
    suspend fun getPendingSyncOnce(userId: String): List<ExerciseEntity>

    @Query("SELECT COUNT(*) FROM exercises WHERE userId = :userId AND isDeleted = 0")
    suspend fun count(userId: String = ""): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(exercise: ExerciseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(exercises: List<ExerciseEntity>): List<Long>

    @Update
    suspend fun update(exercise: ExerciseEntity)

    @Query("UPDATE exercises SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun softDeleteById(id: Long, updatedAt: Long)

    @Query("DELETE FROM exercises WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE exercises SET syncStatus = 'SYNCED' WHERE remoteId = :remoteId AND updatedAt <= :syncedAt")
    suspend fun markSyncedByRemoteId(remoteId: String, syncedAt: Long)

    @Query("UPDATE exercises SET userId = :targetUserId, updatedAt = :now, syncStatus = 'PENDING' WHERE userId = ''")
    suspend fun claimOfflineRows(targetUserId: String, now: Long)

    @Query("SELECT * FROM exercises WHERE userId = :userId AND exerciseId = :exerciseId LIMIT 1")
    suspend fun getByExerciseIdOnce(exerciseId: String, userId: String = ""): ExerciseEntity?

    @Query("SELECT * FROM exercises WHERE userId = :userId AND name = :name LIMIT 1")
    suspend fun getByNameOnce(name: String, userId: String = ""): ExerciseEntity?

    @Query("UPDATE exercises SET muscleGroup = 'Triceps', updatedAt = :now, syncStatus = 'PENDING' WHERE userId = :userId AND muscleGroup = 'Arms' AND name LIKE '%تراي%'")
    suspend fun migrateLegacyTriceps(userId: String = "", now: Long = System.currentTimeMillis())

    @Query("UPDATE exercises SET muscleGroup = 'Biceps', updatedAt = :now, syncStatus = 'PENDING' WHERE userId = :userId AND muscleGroup = 'Arms'")
    suspend fun migrateLegacyBiceps(userId: String = "", now: Long = System.currentTimeMillis())

    @Query("UPDATE exercises SET muscleGroup = 'Abs', updatedAt = :now, syncStatus = 'PENDING' WHERE userId = :userId AND muscleGroup = 'Core'")
    suspend fun migrateLegacyAbs(userId: String = "", now: Long = System.currentTimeMillis())
}

@Dao
interface ExerciseAliasDao {
    @Query("SELECT * FROM exercise_aliases WHERE userId = :userId ORDER BY isUserAdded DESC, id ASC")
    fun observeAll(userId: String = ""): Flow<List<ExerciseAliasEntity>>

    @Query("SELECT * FROM exercise_aliases WHERE userId = :userId ORDER BY isUserAdded DESC, id ASC")
    suspend fun getAllOnce(userId: String = ""): List<ExerciseAliasEntity>

    @Query("SELECT * FROM exercise_aliases WHERE exerciseRowId = :exerciseRowId ORDER BY isUserAdded DESC, id ASC")
    suspend fun getForExerciseRowOnce(exerciseRowId: Long): List<ExerciseAliasEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(alias: ExerciseAliasEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(aliases: List<ExerciseAliasEntity>): List<Long>

    @Query("UPDATE exercise_aliases SET userId = :targetUserId WHERE userId = ''")
    suspend fun claimOfflineAliases(targetUserId: String)

    @Query("DELETE FROM exercise_aliases WHERE exerciseRowId = :exerciseRowId")
    suspend fun deleteByExerciseRowId(exerciseRowId: Long)
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workouts WHERE userId = :userId AND date = :date AND isDeleted = 0 LIMIT 1")
    suspend fun getWorkoutByDateOnce(date: String, userId: String = ""): WorkoutEntity?

    @Query("SELECT * FROM workouts WHERE userId = :userId AND date = :date LIMIT 1")
    suspend fun getWorkoutByDateAnyStateOnce(date: String, userId: String): WorkoutEntity?

    @Query("SELECT * FROM workouts WHERE id = :id LIMIT 1")
    suspend fun getWorkoutByIdOnce(id: Long): WorkoutEntity?

    @Query("SELECT * FROM workouts WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getWorkoutByRemoteIdOnce(remoteId: String): WorkoutEntity?

    @Query("SELECT * FROM workouts WHERE userId = :userId AND isDeleted = 0 ORDER BY date DESC")
    suspend fun getAllWorkoutsOnce(userId: String = ""): List<WorkoutEntity>

    @Query("SELECT * FROM workouts WHERE userId = :userId")
    suspend fun getAllWorkoutsIncludingDeletedOnce(userId: String): List<WorkoutEntity>

    @Query("SELECT * FROM workouts WHERE userId = :userId AND syncStatus = 'PENDING'")
    suspend fun getPendingWorkoutsSyncOnce(userId: String): List<WorkoutEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWorkout(workout: WorkoutEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkout(workout: WorkoutEntity): Long

    @Update
    suspend fun updateWorkout(workout: WorkoutEntity)

    @Query("UPDATE workouts SET syncStatus = 'SYNCED' WHERE remoteId = :remoteId AND updatedAt <= :syncedAt")
    suspend fun markWorkoutSyncedByRemoteId(remoteId: String, syncedAt: Long)

    @Query(
        """
        SELECT ws.id, ws.workoutId, w.date AS workoutDate, ws.exerciseId,
               e.name AS exerciseName, e.muscleGroup AS muscleGroup,
               ws.setNumber, ws.weightKg, ws.reps, ws.isDone, ws.setType
        FROM workout_sets ws
        INNER JOIN workouts w ON w.id = ws.workoutId
        INNER JOIN exercises e ON e.id = ws.exerciseId
        WHERE w.userId = :userId AND w.date = :date
          AND ws.isDeleted = 0 AND w.isDeleted = 0 AND e.isDeleted = 0
        ORDER BY ws.id ASC
        """
    )
    fun observeSetsForDate(date: String, userId: String = ""): Flow<List<FlatWorkoutSetRow>>

    @Query(
        """
        SELECT ws.id, ws.workoutId, w.date AS workoutDate, ws.exerciseId,
               e.name AS exerciseName, e.muscleGroup AS muscleGroup,
               ws.setNumber, ws.weightKg, ws.reps, ws.isDone, ws.setType
        FROM workout_sets ws
        INNER JOIN workouts w ON w.id = ws.workoutId
        INNER JOIN exercises e ON e.id = ws.exerciseId
        WHERE w.userId = :userId
          AND ws.isDeleted = 0 AND w.isDeleted = 0 AND e.isDeleted = 0
        ORDER BY w.date DESC, ws.id ASC
        """
    )
    fun observeAllSets(userId: String = ""): Flow<List<FlatWorkoutSetRow>>

    @Query("SELECT * FROM workout_sets WHERE userId = :userId AND isDeleted = 0")
    suspend fun getAllRawSetsOnce(userId: String = ""): List<WorkoutSetEntity>

    @Query("SELECT * FROM workout_sets WHERE userId = :userId AND syncStatus = 'PENDING'")
    suspend fun getPendingSetsSyncOnce(userId: String): List<WorkoutSetEntity>

    @Query("SELECT * FROM workout_sets WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getSetByRemoteIdOnce(remoteId: String): WorkoutSetEntity?

    @Query(
        """
        SELECT ws.* FROM workout_sets ws
        INNER JOIN workouts w ON w.id = ws.workoutId
        WHERE ws.workoutId = :workoutId AND ws.exerciseId = :exerciseId AND ws.isDeleted = 0
        ORDER BY ws.setNumber ASC, ws.id ASC
        """
    )
    suspend fun getSetsForWorkoutExerciseOnce(workoutId: Long, exerciseId: Long): List<WorkoutSetEntity>

    @Query(
        """
        SELECT ws.* FROM workout_sets ws
        INNER JOIN workouts w ON w.id = ws.workoutId
        WHERE w.userId = :userId AND ws.exerciseId = :exerciseId AND w.date < :beforeDate
          AND ws.isDone = 1 AND ws.isDeleted = 0 AND w.isDeleted = 0
        ORDER BY w.date DESC, ws.setNumber ASC
        LIMIT 10
        """
    )
    suspend fun getRecentDoneSetsForExercise(exerciseId: Long, beforeDate: String, userId: String = ""): List<WorkoutSetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSet(set: WorkoutSetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSets(sets: List<WorkoutSetEntity>)

    @Update
    suspend fun updateSet(set: WorkoutSetEntity)

    @Query("UPDATE workout_sets SET weightKg = :weightKg, reps = :reps, updatedAt = :updatedAt, syncStatus = 'PENDING' WHERE id = :setId")
    suspend fun updateSetValues(setId: Long, weightKg: Double, reps: Int, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE workout_sets SET isDone = :isDone, updatedAt = :updatedAt, syncStatus = 'PENDING' WHERE id = :setId")
    suspend fun updateSetDone(setId: Long, isDone: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE workout_sets SET setType = :setType, updatedAt = :updatedAt, syncStatus = 'PENDING' WHERE id = :setId")
    suspend fun updateSetType(setId: Long, setType: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE workout_sets SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = 'PENDING' WHERE id = :setId")
    suspend fun softDeleteSetById(setId: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE workout_sets SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = 'PENDING' WHERE workoutId = :workoutId AND exerciseId = :exerciseId")
    suspend fun softDeleteExerciseFromWorkout(workoutId: Long, exerciseId: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE workout_sets SET syncStatus = 'SYNCED' WHERE remoteId = :remoteId AND updatedAt <= :syncedAt")
    suspend fun markSetSyncedByRemoteId(remoteId: String, syncedAt: Long)

    @Query("UPDATE workout_sets SET workoutId = :targetWorkoutId, userId = :targetUserId, updatedAt = :now, syncStatus = 'PENDING' WHERE workoutId = :sourceWorkoutId")
    suspend fun moveSetsToWorkout(sourceWorkoutId: Long, targetWorkoutId: Long, targetUserId: String, now: Long)

    @Query("UPDATE workout_sets SET userId = :targetUserId, updatedAt = :now, syncStatus = 'PENDING' WHERE userId = ''")
    suspend fun claimOfflineSets(targetUserId: String, now: Long)

    @Query("DELETE FROM workout_sets WHERE id = :setId")
    suspend fun deleteSetById(setId: Long)

    @Query("DELETE FROM workout_sets WHERE workoutId = :workoutId AND exerciseId = :exerciseId")
    suspend fun deleteExerciseFromWorkout(workoutId: Long, exerciseId: Long)

    @Query("DELETE FROM workouts WHERE id = :workoutId")
    suspend fun deleteWorkoutById(workoutId: Long)
}

@Dao
interface PackageDao {
    @Transaction
    @Query("SELECT * FROM packages WHERE userId = :userId AND isDeleted = 0 ORDER BY isPreset DESC, id ASC")
    fun observeAllPackagesWithItems(userId: String = ""): Flow<List<PackageWithItems>>

    @Transaction
    @Query("SELECT * FROM packages WHERE id = :packageId AND isDeleted = 0 LIMIT 1")
    suspend fun getPackageWithItemsOnce(packageId: Long): PackageWithItems?

    @Query("SELECT * FROM packages WHERE userId = :userId AND isDeleted = 0")
    suspend fun getAllPackagesOnce(userId: String = ""): List<PackageEntity>

    @Query("SELECT * FROM packages WHERE id = :id LIMIT 1")
    suspend fun getPackageByIdOnce(id: Long): PackageEntity?

    @Query("SELECT * FROM packages WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getPackageByRemoteIdOnce(remoteId: String): PackageEntity?

    @Query("SELECT * FROM packages WHERE userId = :userId AND syncStatus = 'PENDING'")
    suspend fun getPendingPackagesSyncOnce(userId: String): List<PackageEntity>

    @Query("SELECT * FROM package_items WHERE userId = :userId AND isDeleted = 0")
    suspend fun getAllPackageItemsOnce(userId: String = ""): List<PackageItemEntity>

    @Query("SELECT * FROM package_items WHERE userId = :userId AND syncStatus = 'PENDING'")
    suspend fun getPendingPackageItemsSyncOnce(userId: String): List<PackageItemEntity>

    @Query("SELECT * FROM package_items WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getPackageItemByRemoteIdOnce(remoteId: String): PackageItemEntity?

    @Query("SELECT COUNT(*) FROM packages WHERE userId = :userId AND isDeleted = 0")
    suspend fun count(userId: String = ""): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPackage(pkg: PackageEntity): Long

    @Update
    suspend fun updatePackage(pkg: PackageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPackageItems(items: List<PackageItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPackageItem(item: PackageItemEntity): Long

    @Query("UPDATE package_items SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = 'PENDING' WHERE packageId = :packageId AND isDeleted = 0")
    suspend fun softDeleteItemsByPackageId(packageId: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE packages SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = 'PENDING' WHERE id = :packageId AND isPreset = 0")
    suspend fun softDeleteCustomPackage(packageId: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE packages SET syncStatus = 'SYNCED' WHERE remoteId = :remoteId AND updatedAt <= :syncedAt")
    suspend fun markPackageSyncedByRemoteId(remoteId: String, syncedAt: Long)

    @Query("UPDATE package_items SET syncStatus = 'SYNCED' WHERE remoteId = :remoteId AND updatedAt <= :syncedAt")
    suspend fun markPackageItemSyncedByRemoteId(remoteId: String, syncedAt: Long)

    @Query("UPDATE packages SET userId = :targetUserId, updatedAt = :now, syncStatus = 'PENDING' WHERE userId = ''")
    suspend fun claimOfflinePackages(targetUserId: String, now: Long)

    @Query("UPDATE package_items SET userId = :targetUserId, updatedAt = :now, syncStatus = 'PENDING' WHERE userId = ''")
    suspend fun claimOfflinePackageItems(targetUserId: String, now: Long)

    @Query("DELETE FROM package_items WHERE packageId = :packageId")
    suspend fun deleteItemsByPackageId(packageId: Long)

    @Query("DELETE FROM packages WHERE id = :packageId AND isPreset = 0")
    suspend fun deleteCustomPackage(packageId: Long)
}

@Dao
interface RestDayDao {
    @Query("SELECT date FROM rest_days WHERE userId = :userId AND isDeleted = 0 ORDER BY date DESC")
    fun observeAllRestDates(userId: String = ""): Flow<List<String>>

    @Query("SELECT * FROM rest_days WHERE userId = :userId AND isDeleted = 0 ORDER BY date DESC")
    suspend fun getAllRestDaysOnce(userId: String = ""): List<RestDayEntity>

    @Query("SELECT * FROM rest_days WHERE userId = :userId AND syncStatus = 'PENDING'")
    suspend fun getPendingSyncOnce(userId: String): List<RestDayEntity>

    @Query("SELECT * FROM rest_days WHERE userId = :userId AND date = :date LIMIT 1")
    suspend fun getByUserAndDateOnce(userId: String, date: String): RestDayEntity?

    @Query("SELECT * FROM rest_days WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteIdOnce(remoteId: String): RestDayEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM rest_days WHERE userId = :userId AND date = :date AND isDeleted = 0)")
    suspend fun isRestDayOnce(date: String, userId: String = ""): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(restDay: RestDayEntity)

    @Query("UPDATE rest_days SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = 'PENDING' WHERE userId = :userId AND date = :date AND isDeleted = 0")
    suspend fun softDeleteByDate(date: String, userId: String = "", updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE rest_days SET syncStatus = 'SYNCED' WHERE remoteId = :remoteId AND updatedAt <= :syncedAt")
    suspend fun markSyncedByRemoteId(remoteId: String, syncedAt: Long)

    @Query("DELETE FROM rest_days WHERE userId = :userId AND date = :date")
    suspend fun deleteByDate(date: String, userId: String = "")
}

@Dao
interface BodyMeasurementDao {
    @Query("SELECT * FROM body_measurements WHERE userId = :userId AND isDeleted = 0 ORDER BY dateIso DESC, recordedAtMillis DESC, id DESC")
    fun observeAll(userId: String = ""): Flow<List<BodyMeasurementEntity>>

    @Query("SELECT * FROM body_measurements WHERE userId = :userId AND isDeleted = 0 ORDER BY dateIso DESC, recordedAtMillis DESC, id DESC")
    suspend fun getAllOnce(userId: String = ""): List<BodyMeasurementEntity>

    @Query("SELECT * FROM body_measurements WHERE userId = :userId AND syncStatus = 'PENDING'")
    suspend fun getPendingSyncOnce(userId: String): List<BodyMeasurementEntity>

    @Query("SELECT * FROM body_measurements WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getByRemoteIdOnce(remoteId: String): BodyMeasurementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(measurement: BodyMeasurementEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(measurements: List<BodyMeasurementEntity>)

    @Query("UPDATE body_measurements SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = 'PENDING' WHERE id = :id")
    suspend fun softDeleteById(id: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE body_measurements SET syncStatus = 'SYNCED' WHERE remoteId = :remoteId AND updatedAt <= :syncedAt")
    suspend fun markSyncedByRemoteId(remoteId: String, syncedAt: Long)

    @Query("UPDATE body_measurements SET userId = :targetUserId, updatedAt = :now, syncStatus = 'PENDING' WHERE userId = ''")
    suspend fun claimOfflineRows(targetUserId: String, now: Long)

    @Query("DELETE FROM body_measurements WHERE id = :id")
    suspend fun deleteById(id: Long)
}
