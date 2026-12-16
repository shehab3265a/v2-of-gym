package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AppDatabase
import com.example.core.database.ExerciseEntity
import com.example.core.database.WorkoutEntity
import com.example.core.database.WorkoutSetEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppFlowRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appLaunchesNavigatesAllTabsAndCyclesSetTypes() {
        composeRule.mainClock.advanceTimeBy(2500L)
        composeRule.waitForIdle()

        // Dismiss welcome dialog if shown
        val skipNodes = composeRule.onAllNodesWithTag("welcome_skip_button").fetchSemanticsNodes()
        if (skipNodes.isNotEmpty()) {
            composeRule.onNodeWithTag("welcome_skip_button").performClick()
            composeRule.waitForIdle()
        }

        // Navigate to Workouts tab and check anatomical muscle cards render cleanly
        composeRule.onNodeWithTag("nav_workouts").performClick()
        composeRule.waitForIdle()
        // Wait for seeded exercises to populate and verify single-image cards across main groups
        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onAllNodesWithText("Chest • 3 تمارين").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("workouts_lazy_column").performScrollToNode(hasTestTag("muscle_card_Back"))
        composeRule.onNodeWithTag("muscle_card_Back").assertIsDisplayed()
        composeRule.onNodeWithTag("workouts_lazy_column").performScrollToNode(hasTestTag("muscle_card_Biceps"))
        composeRule.onNodeWithTag("muscle_card_Biceps").assertIsDisplayed()
        composeRule.onNodeWithTag("workouts_lazy_column").performScrollToNode(hasTestTag("muscle_card_Triceps"))
        composeRule.onNodeWithTag("muscle_card_Triceps").assertIsDisplayed()
        composeRule.onNodeWithTag("workouts_lazy_column").performScrollToNode(hasTestTag("muscle_card_Abs"))
        composeRule.onNodeWithTag("muscle_card_Abs").assertIsDisplayed()

        composeRule.onNodeWithTag("workouts_lazy_column").performScrollToNode(hasTestTag("muscle_card_Chest"))
        composeRule.onNodeWithTag("muscle_card_Chest").assertIsDisplayed()
        composeRule.onNodeWithTag("muscle_card_Chest").performClick()
        composeRule.waitForIdle()

        // Wait until seeded exercises load in the sheet and add the first exercise to today
        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onAllNodesWithText("+ لليوم").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("+ لليوم")[0].performClick()
        composeRule.waitForIdle()

        // Adding exercise switches to Timer tab automatically; scroll to set type legend & cycle set type
        composeRule.onNodeWithTag("timer_lazy_column").performScrollToNode(hasTestTag("set_type_legend"))
        composeRule.onNodeWithTag("set_type_legend").assertIsDisplayed()

        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onAllNodesWithText("#1").fetchSemanticsNodes().isNotEmpty()
        }
        val initialWNodes = composeRule.onAllNodesWithText("W").fetchSemanticsNodes().size
        composeRule.onNodeWithText("#1").performClick()
        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onAllNodesWithText("W").fetchSemanticsNodes().size > initialWNodes
        }
        composeRule.onAllNodesWithText("W")[0].assertIsDisplayed()

        // Navigate to Stats tab
        composeRule.onNodeWithTag("nav_stats").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stats_lazy_column").performScrollToNode(hasTestTag("body_trend_verdict"))
        composeRule.onNodeWithTag("body_trend_verdict").assertIsDisplayed()
    }

    @Test
    fun roomInMemoryInsertsAndUpdatesWorkoutSetType() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val exId = db.exerciseDao().insert(
                ExerciseEntity(
                    name = "Bench Press",
                    muscleGroup = "Chest",
                )
            )
            val wId = db.workoutDao().insertWorkout(
                WorkoutEntity(date = "2026-12-10")
            )
            val setId = db.workoutDao().insertSet(
                WorkoutSetEntity(
                    workoutId = wId,
                    exerciseId = exId,
                    setNumber = 1,
                    weightKg = 80.0,
                    reps = 10,
                    isDone = false,
                    setType = "normal",
                )
            )
            db.workoutDao().updateSetType(setId, "warmup")
            val sets = db.workoutDao().getSetsForWorkoutExerciseOnce(wId, exId)
            assertEquals(1, sets.size)
            assertEquals("warmup", sets.first().setType)
        } finally {
            db.close()
        }
    }

    @Test
    fun migration3To4PreservesSetsAndDefaultsSetTypeToNormal() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v3_v4.db"
        context.deleteDatabase(dbName)

        // Create v3 schema manually and insert a workout_sets row without setType
        val factory = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS `exercises` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `muscleGroup` TEXT NOT NULL, `isCustom` INTEGER NOT NULL, `defaultSets` INTEGER NOT NULL, `defaultReps` INTEGER NOT NULL, `defaultWeightKg` REAL NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `workouts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `date` TEXT NOT NULL, `title` TEXT, `notes` TEXT)")
                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_workouts_date` ON `workouts` (`date`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `workout_sets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `workoutId` INTEGER NOT NULL, `exerciseId` INTEGER NOT NULL, `setNumber` INTEGER NOT NULL, `weightKg` REAL NOT NULL, `reps` INTEGER NOT NULL, `isDone` INTEGER NOT NULL, FOREIGN KEY(`workoutId`) REFERENCES `workouts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sets_workoutId` ON `workout_sets` (`workoutId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sets_exerciseId` ON `workout_sets` (`exerciseId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `packages` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `description` TEXT, `isPreset` INTEGER NOT NULL)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `package_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `packageId` INTEGER NOT NULL, `exerciseId` INTEGER NOT NULL, `sets` INTEGER NOT NULL, `reps` INTEGER NOT NULL, `weightKg` REAL NOT NULL, FOREIGN KEY(`packageId`) REFERENCES `packages`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_package_items_packageId` ON `package_items` (`packageId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_package_items_exerciseId` ON `package_items` (`exerciseId`)")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `rest_days` (`date` TEXT NOT NULL, PRIMARY KEY(`date`))")
                        db.execSQL("CREATE TABLE IF NOT EXISTS `body_measurements` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `recordedAtMillis` INTEGER NOT NULL, `dateIso` TEXT NOT NULL, `weightKg` REAL NOT NULL, `bodyFatPercent` REAL NOT NULL, `muscleMassKg` REAL, `heightCm` REAL, `chestCm` REAL, `waistCm` REAL, `armCm` REAL, `thighCm` REAL, `notes` TEXT)")
                        db.execSQL("INSERT INTO `exercises` (`id`, `name`, `muscleGroup`, `isCustom`, `defaultSets`, `defaultReps`, `defaultWeightKg`) VALUES (1, 'Squat', 'Legs', 0, 3, 10, 100.0)")
                        db.execSQL("INSERT INTO `workouts` (`id`, `date`) VALUES (1, '2026-12-09')")
                        db.execSQL("INSERT INTO `workout_sets` (`id`, `workoutId`, `exerciseId`, `setNumber`, `weightKg`, `reps`, `isDone`) VALUES (1, 1, 1, 1, 100.0, 10, 1)")
                    }

                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()
        try {
            val sets = migratedDb.workoutDao().getAllRawSetsOnce()
            assertEquals(1, sets.size)
            assertEquals("normal", sets.first().setType)
            assertEquals(100.0, sets.first().weightKg, 0.01)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }
}
