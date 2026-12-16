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
    @Query("SELECT * FROM exercises ORDER BY isCustom ASC, id ASC")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises ORDER BY isCustom ASC, id ASC")
    suspend fun getAllOnce(): List<ExerciseEntity>

    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(exercise: ExerciseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(exercises: List<ExerciseEntity>): List<Long>

    @Update
    suspend fun update(exercise: ExerciseEntity)

    @Query("DELETE FROM exercises WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE exercises SET muscleGroup = 'Triceps' WHERE muscleGroup = 'Arms' AND name LIKE '%تراي%'")
    suspend fun migrateLegacyTriceps()

    @Query("UPDATE exercises SET muscleGroup = 'Biceps' WHERE muscleGroup = 'Arms'")
    suspend fun migrateLegacyBiceps()

    @Query("UPDATE exercises SET muscleGroup = 'Abs' WHERE muscleGroup = 'Core'")
    suspend fun migrateLegacyAbs()
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workouts WHERE date = :date LIMIT 1")
    suspend fun getWorkoutByDateOnce(date: String): WorkoutEntity?

    @Query("SELECT * FROM workouts ORDER BY date DESC")
    suspend fun getAllWorkoutsOnce(): List<WorkoutEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWorkout(workout: WorkoutEntity): Long

    @Query(
        """
        SELECT ws.id, ws.workoutId, w.date AS workoutDate, ws.exerciseId,
               e.name AS exerciseName, e.muscleGroup AS muscleGroup,
               ws.setNumber, ws.weightKg, ws.reps, ws.isDone, ws.setType
        FROM workout_sets ws
        INNER JOIN workouts w ON w.id = ws.workoutId
        INNER JOIN exercises e ON e.id = ws.exerciseId
        WHERE w.date = :date
        ORDER BY ws.id ASC
        """
    )
    fun observeSetsForDate(date: String): Flow<List<FlatWorkoutSetRow>>

    @Query(
        """
        SELECT ws.id, ws.workoutId, w.date AS workoutDate, ws.exerciseId,
               e.name AS exerciseName, e.muscleGroup AS muscleGroup,
               ws.setNumber, ws.weightKg, ws.reps, ws.isDone, ws.setType
        FROM workout_sets ws
        INNER JOIN workouts w ON w.id = ws.workoutId
        INNER JOIN exercises e ON e.id = ws.exerciseId
        ORDER BY w.date DESC, ws.id ASC
        """
    )
    fun observeAllSets(): Flow<List<FlatWorkoutSetRow>>

    @Query("SELECT * FROM workout_sets")
    suspend fun getAllRawSetsOnce(): List<WorkoutSetEntity>

    @Query(
        """
        SELECT ws.* FROM workout_sets ws
        INNER JOIN workouts w ON w.id = ws.workoutId
        WHERE ws.workoutId = :workoutId AND ws.exerciseId = :exerciseId
        ORDER BY ws.setNumber ASC, ws.id ASC
        """
    )
    suspend fun getSetsForWorkoutExerciseOnce(workoutId: Long, exerciseId: Long): List<WorkoutSetEntity>

    @Query(
        """
        SELECT ws.* FROM workout_sets ws
        INNER JOIN workouts w ON w.id = ws.workoutId
        WHERE ws.exerciseId = :exerciseId AND w.date < :beforeDate AND ws.isDone = 1
        ORDER BY w.date DESC, ws.setNumber ASC
        LIMIT 10
        """
    )
    suspend fun getRecentDoneSetsForExercise(exerciseId: Long, beforeDate: String): List<WorkoutSetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSet(set: WorkoutSetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSets(sets: List<WorkoutSetEntity>)

    @Update
    suspend fun updateSet(set: WorkoutSetEntity)

    @Query("UPDATE workout_sets SET weightKg = :weightKg, reps = :reps WHERE id = :setId")
    suspend fun updateSetValues(setId: Long, weightKg: Double, reps: Int)

    @Query("UPDATE workout_sets SET isDone = :isDone WHERE id = :setId")
    suspend fun updateSetDone(setId: Long, isDone: Boolean)

    @Query("UPDATE workout_sets SET setType = :setType WHERE id = :setId")
    suspend fun updateSetType(setId: Long, setType: String)

    @Query("DELETE FROM workout_sets WHERE id = :setId")
    suspend fun deleteSetById(setId: Long)

    @Query("DELETE FROM workout_sets WHERE workoutId = :workoutId AND exerciseId = :exerciseId")
    suspend fun deleteExerciseFromWorkout(workoutId: Long, exerciseId: Long)
}

@Dao
interface PackageDao {
    @Transaction
    @Query("SELECT * FROM packages ORDER BY isPreset DESC, id ASC")
    fun observeAllPackagesWithItems(): Flow<List<PackageWithItems>>

    @Transaction
    @Query("SELECT * FROM packages WHERE id = :packageId LIMIT 1")
    suspend fun getPackageWithItemsOnce(packageId: Long): PackageWithItems?

    @Query("SELECT * FROM packages")
    suspend fun getAllPackagesOnce(): List<PackageEntity>

    @Query("SELECT * FROM package_items")
    suspend fun getAllPackageItemsOnce(): List<PackageItemEntity>

    @Query("SELECT COUNT(*) FROM packages")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPackage(pkg: PackageEntity): Long

    @Update
    suspend fun updatePackage(pkg: PackageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPackageItems(items: List<PackageItemEntity>)

    @Query("DELETE FROM package_items WHERE packageId = :packageId")
    suspend fun deleteItemsByPackageId(packageId: Long)

    @Query("DELETE FROM packages WHERE id = :packageId AND isPreset = 0")
    suspend fun deleteCustomPackage(packageId: Long)
}

@Dao
interface RestDayDao {
    @Query("SELECT date FROM rest_days ORDER BY date DESC")
    fun observeAllRestDates(): Flow<List<String>>

    @Query("SELECT * FROM rest_days ORDER BY date DESC")
    suspend fun getAllRestDaysOnce(): List<RestDayEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM rest_days WHERE date = :date)")
    suspend fun isRestDayOnce(date: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(restDay: RestDayEntity)

    @Query("DELETE FROM rest_days WHERE date = :date")
    suspend fun deleteByDate(date: String)
}

@Dao
interface BodyMeasurementDao {
    @Query("SELECT * FROM body_measurements ORDER BY dateIso DESC, recordedAtMillis DESC, id DESC")
    fun observeAll(): Flow<List<BodyMeasurementEntity>>

    @Query("SELECT * FROM body_measurements ORDER BY dateIso DESC, recordedAtMillis DESC, id DESC")
    suspend fun getAllOnce(): List<BodyMeasurementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(measurement: BodyMeasurementEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(measurements: List<BodyMeasurementEntity>)

    @Query("DELETE FROM body_measurements WHERE id = :id")
    suspend fun deleteById(id: Long)
}
