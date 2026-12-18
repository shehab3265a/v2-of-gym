package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ExerciseEntity::class,
        ExerciseAliasEntity::class,
        WorkoutEntity::class,
        WorkoutSetEntity::class,
        PackageEntity::class,
        PackageItemEntity::class,
        RestDayEntity::class,
        BodyMeasurementEntity::class,
    ],
    version = 6,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun exerciseAliasDao(): ExerciseAliasDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun packageDao(): PackageDao
    abstract fun restDayDao(): RestDayDao
    abstract fun bodyMeasurementDao(): BodyMeasurementDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private const val SQL_UUID_V4 =
            "lower(hex(randomblob(4)) || '-' || hex(randomblob(2)) || '-4' || substr(hex(randomblob(2)), 2) || '-' || substr('89ab', abs(random()) % 4 + 1, 1) || substr(hex(randomblob(2)), 2) || '-' || hex(randomblob(6)))"

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercises ADD COLUMN defaultSets INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE exercises ADD COLUMN defaultReps INTEGER NOT NULL DEFAULT 12")
                db.execSQL("ALTER TABLE exercises ADD COLUMN defaultWeightKg REAL NOT NULL DEFAULT 20.0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `body_measurements` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `recordedAtMillis` INTEGER NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `weightKg` REAL NOT NULL,
                        `bodyFatPercent` REAL NOT NULL,
                        `muscleMassKg` REAL,
                        `heightCm` REAL,
                        `chestCm` REAL,
                        `waistCm` REAL,
                        `armCm` REAL,
                        `thighCm` REAL,
                        `notes` TEXT
                    )
                    """.trimIndent()
                )
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE workout_sets ADD COLUMN setType TEXT NOT NULL DEFAULT 'normal'")
            }
        }

        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val nowMillis = System.currentTimeMillis()

                fun addSyncColumns(table: String) {
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `remoteId` TEXT NOT NULL DEFAULT ''")
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `userId` TEXT NOT NULL DEFAULT ''")
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT $nowMillis")
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `isDeleted` INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `syncStatus` TEXT NOT NULL DEFAULT 'PENDING'")
                    db.execSQL("UPDATE `$table` SET `remoteId` = $SQL_UUID_V4, `updatedAt` = $nowMillis WHERE `remoteId` = ''")
                }

                // 1. exercises
                addSyncColumns("exercises")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_exercises_remoteId` ON `exercises` (`remoteId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exercises_userId_isDeleted` ON `exercises` (`userId`, `isDeleted`)")

                // 2. workouts (replace unique index on date with unique index on userId + date)
                db.execSQL("DROP INDEX IF EXISTS `index_workouts_date`")
                addSyncColumns("workouts")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_workouts_userId_date` ON `workouts` (`userId`, `date`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_workouts_remoteId` ON `workouts` (`remoteId`)")

                // 3. workout_sets
                addSyncColumns("workout_sets")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_workout_sets_remoteId` ON `workout_sets` (`remoteId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sets_userId_isDeleted` ON `workout_sets` (`userId`, `isDeleted`)")

                // 4. packages
                addSyncColumns("packages")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_packages_remoteId` ON `packages` (`remoteId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_packages_userId_isDeleted` ON `packages` (`userId`, `isDeleted`)")

                // 5. package_items
                addSyncColumns("package_items")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_package_items_remoteId` ON `package_items` (`remoteId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_package_items_userId_isDeleted` ON `package_items` (`userId`, `isDeleted`)")

                // 6. rest_days (rebuild with composite primary key (userId, date) preserving all dates)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rest_days_new` (
                        `date` TEXT NOT NULL,
                        `remoteId` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `isDeleted` INTEGER NOT NULL,
                        `syncStatus` TEXT NOT NULL,
                        PRIMARY KEY(`userId`, `date`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `rest_days_new` (`date`, `remoteId`, `userId`, `updatedAt`, `isDeleted`, `syncStatus`)
                    SELECT `date`, $SQL_UUID_V4, '', $nowMillis, 0, 'PENDING' FROM `rest_days`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `rest_days`")
                db.execSQL("ALTER TABLE `rest_days_new` RENAME TO `rest_days`")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_rest_days_remoteId` ON `rest_days` (`remoteId`)")

                // 7. body_measurements
                addSyncColumns("body_measurements")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_body_measurements_remoteId` ON `body_measurements` (`remoteId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_body_measurements_userId_isDeleted` ON `body_measurements` (`userId`, `isDeleted`)")
            }
        }

        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `exerciseId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `primaryName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `secondaryMuscleGroups` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `targetAreas` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `mediaPath` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `mediaStatus` TEXT NOT NULL DEFAULT 'NOT_AVAILABLE'")
                db.execSQL("ALTER TABLE `exercises` ADD COLUMN `instructions` TEXT NOT NULL DEFAULT ''")

                db.execSQL("UPDATE `exercises` SET `primaryName` = `name` WHERE `primaryName` = ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exercises_userId_exerciseId` ON `exercises` (`userId`, `exerciseId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `exercise_aliases` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `exerciseRowId` INTEGER NOT NULL,
                        `exerciseId` TEXT NOT NULL,
                        `alias` TEXT NOT NULL,
                        `normalizedAlias` TEXT NOT NULL,
                        `language` TEXT NOT NULL,
                        `isUserAdded` INTEGER NOT NULL,
                        `userId` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`exerciseRowId`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exercise_aliases_exerciseRowId` ON `exercise_aliases` (`exerciseRowId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exercise_aliases_exerciseId` ON `exercise_aliases` (`exerciseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exercise_aliases_userId_normalizedAlias` ON `exercise_aliases` (`userId`, `normalizedAlias`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_exercise_aliases_userId_exerciseRowId_normalizedAlias` ON `exercise_aliases` (`userId`, `exerciseRowId`, `normalizedAlias`)")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "gym_tracker.db",
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                    )
                    .addCallback(
                        object : Callback() {
                            override fun onOpen(db: SupportSQLiteDatabase) {
                                super.onOpen(db)
                                db.execSQL("PRAGMA foreign_keys = ON")
                            }
                        }
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
