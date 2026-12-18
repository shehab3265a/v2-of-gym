package com.example.core.database

import androidx.compose.runtime.Immutable
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.util.UUID

object SyncStatus {
    const val PENDING = "PENDING"
    const val SYNCED = "SYNCED"
}

@Immutable
@Entity(
    tableName = "exercises",
    indices = [
        Index(value = ["remoteId"], unique = true),
        Index(value = ["userId", "isDeleted"]),
    ],
)
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val muscleGroup: String,
    val isCustom: Boolean = false,
    val defaultSets: Int = 3,
    val defaultReps: Int = 12,
    val defaultWeightKg: Double = 20.0,
    val remoteId: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncStatus: String = SyncStatus.PENDING,
)

@Entity(
    tableName = "workouts",
    indices = [
        Index(value = ["userId", "date"], unique = true),
        Index(value = ["remoteId"], unique = true),
    ],
)
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val title: String? = null,
    val notes: String? = null,
    val remoteId: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncStatus: String = SyncStatus.PENDING,
)

@Entity(
    tableName = "workout_sets",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workoutId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("workoutId"),
        Index("exerciseId"),
        Index(value = ["remoteId"], unique = true),
        Index(value = ["userId", "isDeleted"]),
    ],
)
data class WorkoutSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val exerciseId: Long,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val isDone: Boolean = false,
    val setType: String = "normal",
    val remoteId: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncStatus: String = SyncStatus.PENDING,
)

@Immutable
@Entity(
    tableName = "packages",
    indices = [
        Index(value = ["remoteId"], unique = true),
        Index(value = ["userId", "isDeleted"]),
    ],
)
data class PackageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String? = null,
    val isPreset: Boolean = false,
    val remoteId: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncStatus: String = SyncStatus.PENDING,
)

@Entity(
    tableName = "package_items",
    foreignKeys = [
        ForeignKey(
            entity = PackageEntity::class,
            parentColumns = ["id"],
            childColumns = ["packageId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("packageId"),
        Index("exerciseId"),
        Index(value = ["remoteId"], unique = true),
        Index(value = ["userId", "isDeleted"]),
    ],
)
@Immutable
data class PackageItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageId: Long,
    val exerciseId: Long,
    val sets: Int,
    val reps: Int,
    val weightKg: Double,
    val remoteId: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncStatus: String = SyncStatus.PENDING,
)

@Entity(
    tableName = "rest_days",
    primaryKeys = ["userId", "date"],
    indices = [
        Index(value = ["remoteId"], unique = true),
    ],
)
data class RestDayEntity(
    val date: String,
    val remoteId: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncStatus: String = SyncStatus.PENDING,
)

@Immutable
@Entity(
    tableName = "body_measurements",
    indices = [
        Index(value = ["remoteId"], unique = true),
        Index(value = ["userId", "isDeleted"]),
    ],
)
data class BodyMeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordedAtMillis: Long = System.currentTimeMillis(),
    val dateIso: String,
    val weightKg: Double,
    val bodyFatPercent: Double,
    val muscleMassKg: Double? = null,
    val heightCm: Double? = null,
    val chestCm: Double? = null,
    val waistCm: Double? = null,
    val armCm: Double? = null,
    val thighCm: Double? = null,
    val notes: String? = null,
    val remoteId: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncStatus: String = SyncStatus.PENDING,
)

data class WorkoutSetWithExercise(
    @Embedded val set: WorkoutSetEntity,
    @Relation(
        parentColumn = "exerciseId",
        entityColumn = "id",
    )
    val exercise: ExerciseEntity,
    val workoutDate: String = "",
)

@Immutable
data class FlatWorkoutSetRow(
    val id: Long,
    val workoutId: Long,
    val workoutDate: String,
    val exerciseId: Long,
    val exerciseName: String,
    val muscleGroup: String,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val isDone: Boolean,
    val setType: String = "normal",
)

@Immutable
data class PackageItemWithExercise(
    @Embedded val item: PackageItemEntity,
    @Relation(
        parentColumn = "exerciseId",
        entityColumn = "id",
    )
    val exercise: ExerciseEntity,
)

@Immutable
data class PackageWithItems(
    @Embedded val pkg: PackageEntity,
    @Relation(
        entity = PackageItemEntity::class,
        parentColumn = "id",
        entityColumn = "packageId",
    )
    val items: List<PackageItemWithExercise>,
)
