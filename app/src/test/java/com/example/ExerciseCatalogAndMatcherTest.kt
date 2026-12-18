package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.catalog.ExerciseCatalog
import com.example.core.catalog.ExerciseMatcher
import com.example.core.database.AppDatabase
import com.example.core.database.ExerciseEntity
import com.example.core.database.MediaStatus
import com.example.core.database.SyncStatus
import com.example.data.repository.GymRepository
import com.example.ui.components.MissingVideoFallbackCard
import com.example.ui.components.hasBundledExerciseAsset
import com.example.ui.theme.GymTrackerTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExerciseCatalogAndMatcherTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun catalogContains75ExercisesAndAll74BundledMp4AssetsExist() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val catalog = ExerciseCatalog.allCatalogExercises
        assertEquals(75, catalog.size)

        val uniqueIds = catalog.map { it.exerciseId }.toSet()
        assertEquals(75, uniqueIds.size)

        val bundled = catalog.filter { it.mediaStatus == MediaStatus.BUNDLED }
        assertEquals(74, bundled.size)
        bundled.forEach { spec ->
            assertTrue(
                "Missing bundled asset for ${spec.exerciseId}: exercises/${spec.mediaPath}",
                hasBundledExerciseAsset(context, spec.mediaPath),
            )
        }

        val missingPlatePinch = catalog.firstOrNull { it.exerciseId == "forearms_plate_pinch" }
        assertNotNull(missingPlatePinch)
        assertEquals(MediaStatus.NOT_AVAILABLE, missingPlatePinch!!.mediaStatus)
        assertTrue(missingPlatePinch.instructions.isNotBlank())
        assertFalse(hasBundledExerciseAsset(context, missingPlatePinch.mediaPath))
    }

    @Test
    fun sharedBicepsAndForearmsExercisesLinkWithoutDuplicatingRows() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = GymRepository(db)
            repo.ensureSeeded(userId = "")

            val allExercises = db.exerciseDao().getAllOnce("")
            assertEquals(ExerciseCatalog.allSeedExercises.size, allExercises.size)

            val bicepsList = allExercises.filter { it.belongsToMuscleGroup("Biceps") }
            val forearmsList = allExercises.filter { it.belongsToMuscleGroup("Forearms") }
            assertEquals(12, bicepsList.size)
            assertEquals(10, forearmsList.size)

            val hammerCount = allExercises.count { it.exerciseId == "biceps_hammer_curl" }
            val reverseCount = allExercises.count { it.exerciseId == "biceps_reverse_barbell_curl" }
            assertEquals(1, hammerCount)
            assertEquals(1, reverseCount)

            val hammer = allExercises.first { it.exerciseId == "biceps_hammer_curl" }
            assertEquals("Biceps", hammer.muscleGroup)
            assertTrue(hammer.belongsToMuscleGroup("Forearms"))
            assertEquals("biceps/hammer_curl.mp4", hammer.mediaPath)
        } finally {
            db.close()
        }
    }

    @Test
    fun arabicNormalizationAndEgyptianAliasesAndFuzzyMatcherWorkWithoutAi() = runBlocking {
        assertEquals("رفرفه امامي", ExerciseMatcher.normalizeText("رَفْرَفَةٌ أَمَامِيّ"))
        assertEquals("بار عالي", ExerciseMatcher.normalizeText("بار عالى"))
        assertEquals("فرنساوى", ExerciseMatcher.normalizeText("فرنساوي").replace('ي', 'ى'))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = GymRepository(db)
            repo.ensureSeeded(userId = "")
            val exercises = db.exerciseDao().getAllOnce("")
            val aliasesByRowId = db.exerciseAliasDao().getAllOnce("").groupBy { it.exerciseRowId }

            // Exact Egyptian alias lookup with Arabic normalization differences (أ -> ا, ة -> ه, ى -> ي)
            val sawMatch = ExerciseMatcher.findStrongMatches(
                rawQuery = "منشار دمبل",
                selectedMuscleGroup = "Back",
                selectedTargetAreas = "Lats",
                exercises = exercises,
                aliasesByExerciseRowId = aliasesByRowId,
            )
            assertTrue(sawMatch.isNotEmpty())
            assertEquals("back_one_arm_dumbbell_row", sawMatch.first().exercise.exerciseId)

            // English typo fuzzy matching + muscleGroup match weighting
            val typoMatch = ExerciseMatcher.findStrongMatches(
                rawQuery = "Barbel Bench Pres",
                selectedMuscleGroup = "Chest",
                selectedTargetAreas = "Middle Chest",
                exercises = exercises,
                aliasesByExerciseRowId = aliasesByRowId,
            )
            assertTrue(typoMatch.isNotEmpty())
            assertEquals("chest_barbell_bench_press", typoMatch.first().exercise.exerciseId)

            // Confirming a match links a new alias rather than duplicating the exercise row
            val existingRow = typoMatch.first().exercise
            val initialExerciseCount = db.exerciseDao().getAllOnce("").size
            repo.addAliasToExercise(existingRow, "صدر بار مستوي مصري", "")
            assertEquals(initialExerciseCount, db.exerciseDao().getAllOnce("").size)

            val updatedAliases = db.exerciseAliasDao().getAllOnce("").groupBy { it.exerciseRowId }
            assertTrue(
                ExerciseMatcher.matchesSearchQuery(
                    existingRow,
                    updatedAliases[existingRow.id].orEmpty(),
                    "صدر بار مستوى مصرى",
                )
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun migration5To6PreservesExistingUserRecordsAndEnrichesCatalog() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v5_v6.db"
        context.deleteDatabase(dbName)

        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `exercises` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `muscleGroup` TEXT NOT NULL, `isCustom` INTEGER NOT NULL, `defaultSets` INTEGER NOT NULL, `defaultReps` INTEGER NOT NULL, `defaultWeightKg` REAL NOT NULL, `remoteId` TEXT NOT NULL, `userId` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_exercises_remoteId` ON `exercises` (`remoteId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_exercises_userId_isDeleted` ON `exercises` (`userId`, `isDeleted`)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS `workouts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `date` TEXT NOT NULL, `title` TEXT, `notes` TEXT, `remoteId` TEXT NOT NULL, `userId` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_workouts_userId_date` ON `workouts` (`userId`, `date`)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_workouts_remoteId` ON `workouts` (`remoteId`)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS `workout_sets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `workoutId` INTEGER NOT NULL, `exerciseId` INTEGER NOT NULL, `setNumber` INTEGER NOT NULL, `weightKg` REAL NOT NULL, `reps` INTEGER NOT NULL, `isDone` INTEGER NOT NULL, `setType` TEXT NOT NULL, `remoteId` TEXT NOT NULL, `userId` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`workoutId`) REFERENCES `workouts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sets_workoutId` ON `workout_sets` (`workoutId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sets_exerciseId` ON `workout_sets` (`exerciseId`)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_workout_sets_remoteId` ON `workout_sets` (`remoteId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sets_userId_isDeleted` ON `workout_sets` (`userId`, `isDeleted`)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS `packages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `description` TEXT, `isPreset` INTEGER NOT NULL, `remoteId` TEXT NOT NULL, `userId` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_packages_remoteId` ON `packages` (`remoteId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_packages_userId_isDeleted` ON `packages` (`userId`, `isDeleted`)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS `package_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `packageId` INTEGER NOT NULL, `exerciseId` INTEGER NOT NULL, `sets` INTEGER NOT NULL, `reps` INTEGER NOT NULL, `weightKg` REAL NOT NULL, `remoteId` TEXT NOT NULL, `userId` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, FOREIGN KEY(`packageId`) REFERENCES `packages`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_package_items_packageId` ON `package_items` (`packageId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_package_items_exerciseId` ON `package_items` (`exerciseId`)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_package_items_remoteId` ON `package_items` (`remoteId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_package_items_userId_isDeleted` ON `package_items` (`userId`, `isDeleted`)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS `rest_days` (`date` TEXT NOT NULL, `remoteId` TEXT NOT NULL, `userId` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL, PRIMARY KEY(`userId`, `date`))")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_rest_days_remoteId` ON `rest_days` (`remoteId`)")

                        db.execSQL("CREATE TABLE IF NOT EXISTS `body_measurements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `recordedAtMillis` INTEGER NOT NULL, `dateIso` TEXT NOT NULL, `weightKg` REAL NOT NULL, `bodyFatPercent` REAL NOT NULL, `muscleMassKg` REAL, `heightCm` REAL, `chestCm` REAL, `waistCm` REAL, `armCm` REAL, `thighCm` REAL, `notes` TEXT, `remoteId` TEXT NOT NULL, `userId` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL, `syncStatus` TEXT NOT NULL)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_body_measurements_remoteId` ON `body_measurements` (`remoteId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_body_measurements_userId_isDeleted` ON `body_measurements` (`userId`, `isDeleted`)")

                        db.execSQL("INSERT INTO `exercises` (`id`, `name`, `muscleGroup`, `isCustom`, `defaultSets`, `defaultReps`, `defaultWeightKg`, `remoteId`, `userId`, `updatedAt`, `isDeleted`, `syncStatus`) VALUES (1, 'بنش برس بالبار مستوي', 'Chest', 0, 4, 10, 80.0, 'rem-ex-1', 'u1', 1000, 0, '${SyncStatus.SYNCED}')")
                        db.execSQL("INSERT INTO `workouts` (`id`, `date`, `remoteId`, `userId`, `updatedAt`, `isDeleted`, `syncStatus`) VALUES (1, '2026-12-10', 'rem-w-1', 'u1', 1000, 0, '${SyncStatus.SYNCED}')")
                        db.execSQL("INSERT INTO `workout_sets` (`id`, `workoutId`, `exerciseId`, `setNumber`, `weightKg`, `reps`, `isDone`, `setType`, `remoteId`, `userId`, `updatedAt`, `isDeleted`, `syncStatus`) VALUES (1, 1, 1, 1, 85.0, 8, 1, 'normal', 'rem-s-1', 'u1', 1000, 0, '${SyncStatus.SYNCED}')")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = GymRepository(migratedDb)
            repo.ensureSeeded("u1")

            val legacyBench = migratedDb.exerciseDao().getByIdOnce(1L)
            assertNotNull(legacyBench)
            assertEquals("chest_barbell_bench_press", legacyBench!!.exerciseId)
            assertEquals("Barbell Bench Press", legacyBench.primaryName)
            assertEquals("chest/barbell_bench_press.mp4", legacyBench.mediaPath)
            assertEquals(MediaStatus.BUNDLED, legacyBench.mediaStatus)

            val sets = migratedDb.workoutDao().getAllRawSetsOnce("u1")
            assertEquals(1, sets.size)
            assertEquals(85.0, sets.first().weightKg, 0.01)
            assertEquals(1L, sets.first().exerciseId)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun missingVideoFallbackRendersGracefullyForPlatePinch() {
        val platePinch = ExerciseCatalog.allCatalogExercises.first {
            it.exerciseId == "forearms_plate_pinch"
        }
        val entity = ExerciseEntity(
            id = 999L,
            exerciseId = platePinch.exerciseId,
            primaryName = platePinch.primaryName,
            name = platePinch.displayNameAr,
            muscleGroup = platePinch.muscleGroup,
            targetAreas = platePinch.targetAreas,
            mediaPath = platePinch.mediaPath,
            mediaStatus = platePinch.mediaStatus,
            instructions = platePinch.instructions,
        )

        composeRule.setContent {
            GymTrackerTheme {
                MissingVideoFallbackCard(exercise = entity)
            }
        }

        composeRule.onNodeWithText(platePinch.displayNameAr).assertIsDisplayed()
        composeRule.onNodeWithText("Plate Pinch").assertIsDisplayed()
        composeRule.onNodeWithText("الاستهداف: ${platePinch.targetAreas}").assertIsDisplayed()
    }
}
