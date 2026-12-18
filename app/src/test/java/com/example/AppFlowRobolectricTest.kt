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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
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
        composeRule.mainClock.advanceTimeBy(3500L)
        composeRule.waitForIdle()

        // Wait until splash overlay exits completely
        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.mainClock.advanceTimeBy(200L)
            composeRule.onAllNodesWithTag("splash_loading_screen").fetchSemanticsNodes().isEmpty()
        }
        composeRule.waitForIdle()

        val offlineBtnNodes = composeRule.onAllNodesWithTag("continue_offline_button").fetchSemanticsNodes()
        if (offlineBtnNodes.isNotEmpty()) {
            composeRule.onNodeWithTag("auth_tab_signup").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("auth_full_name_input").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("auth_username_input").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("auth_submit_button").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("continue_offline_button").performScrollTo().performClick()
            composeRule.waitForIdle()
        }

        // Wait until main tabs render after continuing offline
        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onAllNodesWithTag("nav_workouts").fetchSemanticsNodes().isNotEmpty()
        }

        // Dismiss welcome dialog if shown
        val skipNodes = composeRule.onAllNodesWithText("تخطي").fetchSemanticsNodes()
        if (skipNodes.isNotEmpty()) {
            composeRule.onNodeWithText("تخطي").performClick()
            composeRule.waitForIdle()
        }

        // Navigate to Workouts tab and check anatomical muscle cards render cleanly
        composeRule.onNodeWithTag("nav_workouts").performClick()
        composeRule.waitForIdle()
        // Wait for seeded exercises to populate and verify single-image cards across main groups
        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onAllNodesWithText("Chest • 9 تمارين").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("workouts_lazy_column").performScrollToNode(hasTestTag("muscle_card_Back"))
        composeRule.onNodeWithTag("muscle_card_Back").assertIsDisplayed()
        composeRule.onNodeWithTag("workouts_lazy_column").performScrollToNode(hasTestTag("muscle_card_Biceps"))
        composeRule.onNodeWithTag("muscle_card_Biceps").assertIsDisplayed()
        composeRule.onNodeWithTag("workouts_lazy_column").performScrollToNode(hasTestTag("muscle_card_Triceps"))
        composeRule.onNodeWithTag("muscle_card_Triceps").assertIsDisplayed()
        composeRule.onNodeWithTag("workouts_lazy_column").performScrollToNode(hasTestTag("muscle_card_Forearms"))
        composeRule.onNodeWithTag("muscle_card_Forearms").assertIsDisplayed()
        composeRule.onNodeWithText("Forearms • 10 تمارين").assertIsDisplayed()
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

        // Adding exercise switches to Timer tab automatically; wait for tab & scroll to set type legend
        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onAllNodesWithTag("timer_lazy_column").fetchSemanticsNodes().isNotEmpty()
        }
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
        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onAllNodesWithTag("stats_lazy_column").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("stats_lazy_column").performScrollToNode(hasTestTag("body_trend_verdict"))
        composeRule.onNodeWithTag("body_trend_verdict").assertIsDisplayed()

        // Navigate to Profile tab
        composeRule.onNodeWithTag("nav_profile").performClick()
        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onAllNodesWithTag("profile_display_username").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("profile_display_username").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_lazy_column").performScrollToNode(hasTestTag("profile_save_button"))
        composeRule.onNodeWithTag("profile_save_button").assertIsDisplayed()

        // Swipe on HorizontalPager from Profile back toward Stats (RTL: swipeLeft moves back to previous tab)
        composeRule.onNodeWithTag("main_horizontal_pager").assertIsDisplayed()
        composeRule.onNodeWithTag("main_horizontal_pager").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stats_lazy_column").assertIsDisplayed()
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
    fun migration3To5PreservesAllDataAndAssignsSyncMetadata() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v3_v5.db"
        context.deleteDatabase(dbName)

        // Create v3 schema manually and insert records across tables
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
                        db.execSQL("INSERT INTO `rest_days` (`date`) VALUES ('2026-12-08')")
                        db.execSQL("INSERT INTO `body_measurements` (`id`, `recordedAtMillis`, `dateIso`, `weightKg`, `bodyFatPercent`) VALUES (1, 1700000000000, '2026-12-09', 80.0, 14.0)")
                    }

                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        helper.writableDatabase.close()
        helper.close()

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_3_4, AppDatabase.MIGRATION_4_5, AppDatabase.MIGRATION_5_6)
            .allowMainThreadQueries()
            .build()
        try {
            val sets = migratedDb.workoutDao().getAllRawSetsOnce("")
            assertEquals(1, sets.size)
            assertEquals("normal", sets.first().setType)
            assertEquals(100.0, sets.first().weightKg, 0.01)
            assertEquals(com.example.core.database.SyncStatus.PENDING, sets.first().syncStatus)
            assertEquals(36, sets.first().remoteId.length)

            val restDays = migratedDb.restDayDao().getAllRestDaysOnce("")
            assertEquals(1, restDays.size)
            assertEquals("2026-12-08", restDays.first().date)
            assertEquals(36, restDays.first().remoteId.length)

            val measurements = migratedDb.bodyMeasurementDao().getAllOnce("")
            assertEquals(1, measurements.size)
            assertEquals(80.0, measurements.first().weightKg, 0.01)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun claimOfflineDataAndMultiUserIsolationPreservesEachUsersData() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = com.example.data.repository.GymRepository(db)
            val exId = repo.createCustomExercise(name = "Offline Curl", muscleGroup = "Biceps", userId = "")
            repo.addExerciseToDate(date = "2026-12-15", exerciseId = exId, userId = "")
            repo.toggleRestDay(date = "2026-12-14", userId = "")

            // Claim offline data for userA
            repo.claimOfflineDataForUser("user-a")
            assertEquals(1, db.exerciseDao().getAllOnce("user-a").size)
            assertEquals(1, db.workoutDao().getAllWorkoutsOnce("user-a").size)
            assertEquals(1, db.restDayDao().getAllRestDaysOnce("user-a").size)
            assertEquals(0, db.workoutDao().getAllWorkoutsOnce("").size)

            // userB logs separate workout on the same date without colliding or corrupting userA
            val exB = repo.createCustomExercise(name = "User B Press", muscleGroup = "Chest", userId = "user-b")
            repo.addExerciseToDate(date = "2026-12-15", exerciseId = exB, userId = "user-b")
            repo.toggleRestDay(date = "2026-12-14", userId = "user-b")

            assertEquals(1, db.exerciseDao().getAllOnce("user-a").size)
            assertEquals(1, db.exerciseDao().getAllOnce("user-b").size)
            assertEquals(1, db.workoutDao().getAllWorkoutsOnce("user-a").size)
            assertEquals(1, db.workoutDao().getAllWorkoutsOnce("user-b").size)
            assertEquals(1, db.restDayDao().getAllRestDaysOnce("user-a").size)
            assertEquals(1, db.restDayDao().getAllRestDaysOnce("user-b").size)
        } finally {
            db.close()
        }
    }
}
