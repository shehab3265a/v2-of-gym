package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.database.AppDatabase
import com.example.core.database.BodyMeasurementEntity
import com.example.core.database.ExerciseEntity
import com.example.core.database.FlatWorkoutSetRow
import com.example.core.database.PackageEntity
import com.example.core.database.PackageItemEntity
import com.example.core.database.PackageWithItems
import com.example.core.database.RestDayEntity
import com.example.core.database.WorkoutEntity
import com.example.core.database.WorkoutSetEntity
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

data class PackageItemDraft(
    val exerciseId: Long,
    val sets: Int,
    val reps: Int,
    val weightKg: Double,
)

class GymRepository(private val db: AppDatabase) {
    private val exerciseDao = db.exerciseDao()
    private val workoutDao = db.workoutDao()
    private val packageDao = db.packageDao()
    private val restDayDao = db.restDayDao()
    private val bodyMeasurementDao = db.bodyMeasurementDao()

    fun observeExercises(): Flow<List<ExerciseEntity>> = exerciseDao.observeAll()

    fun observeSetsForDate(date: String): Flow<List<FlatWorkoutSetRow>> = workoutDao.observeSetsForDate(date)

    fun observeAllSets(): Flow<List<FlatWorkoutSetRow>> = workoutDao.observeAllSets()

    fun observeAllRestDates(): Flow<List<String>> = restDayDao.observeAllRestDates()

    fun observeAllPackages(): Flow<List<PackageWithItems>> = packageDao.observeAllPackagesWithItems()

    fun observeBodyMeasurements(): Flow<List<BodyMeasurementEntity>> = bodyMeasurementDao.observeAll()

    suspend fun addBodyMeasurement(measurement: BodyMeasurementEntity): Long {
        return bodyMeasurementDao.insert(measurement)
    }

    suspend fun deleteBodyMeasurement(id: Long) {
        bodyMeasurementDao.deleteById(id)
    }

    suspend fun ensureSeeded() {
        db.withTransaction {
            if (exerciseDao.count() > 0) {
                exerciseDao.migrateLegacyTriceps()
                exerciseDao.migrateLegacyBiceps()
                exerciseDao.migrateLegacyAbs()
                return@withTransaction
            }

            val defaultExercises = listOf(
                ExerciseEntity(name = "بنش برس بالبار مستوي", muscleGroup = "Chest", isCustom = false, defaultSets = 4, defaultReps = 10, defaultWeightKg = 80.0),
                ExerciseEntity(name = "بنش مائل بالدمبل", muscleGroup = "Chest", isCustom = false, defaultSets = 3, defaultReps = 12, defaultWeightKg = 30.0),
                ExerciseEntity(name = "تفتيح كابل عالي", muscleGroup = "Chest", isCustom = false, defaultSets = 3, defaultReps = 15, defaultWeightKg = 20.0),
                ExerciseEntity(name = "سحب عالي أمامي واسع", muscleGroup = "Back", isCustom = false, defaultSets = 4, defaultReps = 12, defaultWeightKg = 65.0),
                ExerciseEntity(name = "تجديف بالبار منحني", muscleGroup = "Back", isCustom = false, defaultSets = 4, defaultReps = 10, defaultWeightKg = 70.0),
                ExerciseEntity(name = "سحب أرضي ضيق", muscleGroup = "Back", isCustom = false, defaultSets = 3, defaultReps = 12, defaultWeightKg = 60.0),
                ExerciseEntity(name = "سكوات حر بالبار", muscleGroup = "Legs", isCustom = false, defaultSets = 4, defaultReps = 8, defaultWeightKg = 110.0),
                ExerciseEntity(name = "دفع أرجل جهاز (Leg Press)", muscleGroup = "Legs", isCustom = false, defaultSets = 4, defaultReps = 12, defaultWeightKg = 180.0),
                ExerciseEntity(name = "رفرفة أمامي وخلفي", muscleGroup = "Legs", isCustom = false, defaultSets = 3, defaultReps = 15, defaultWeightKg = 45.0),
                ExerciseEntity(name = "ضغط كتف بالدمبل جالس", muscleGroup = "Shoulders", isCustom = false, defaultSets = 4, defaultReps = 10, defaultWeightKg = 26.0),
                ExerciseEntity(name = "رفرفة جانبي بالدمبل", muscleGroup = "Shoulders", isCustom = false, defaultSets = 4, defaultReps = 15, defaultWeightKg = 12.0),
                ExerciseEntity(name = "تبادل بايسبس بالدمبل", muscleGroup = "Biceps", isCustom = false, defaultSets = 3, defaultReps = 12, defaultWeightKg = 16.0),
                ExerciseEntity(name = "دفع ترايسبس بالحبل", muscleGroup = "Triceps", isCustom = false, defaultSets = 3, defaultReps = 15, defaultWeightKg = 25.0),
                ExerciseEntity(name = "كرانش بالكابل", muscleGroup = "Abs", isCustom = false, defaultSets = 3, defaultReps = 15, defaultWeightKg = 30.0),
                ExerciseEntity(name = "رفع أرجل معلق", muscleGroup = "Abs", isCustom = false, defaultSets = 3, defaultReps = 12, defaultWeightKg = 0.0),
            )
            val ids = exerciseDao.insertAll(defaultExercises)
            val idByName = defaultExercises.mapIndexed { idx, ex -> ex.name to ids[idx] }.toMap()

            fun exId(name: String): Long = idByName[name] ?: ids.first()

            if (packageDao.count() == 0) {
                val chestTriId = packageDao.insertPackage(
                    PackageEntity(
                        name = "تمرين الصدر والتراي",
                        description = "Chest & Triceps Hypertrophy",
                        isPreset = true,
                    )
                )
                packageDao.insertPackageItems(
                    listOf(
                        PackageItemEntity(packageId = chestTriId, exerciseId = exId("بنش برس بالبار مستوي"), sets = 4, reps = 10, weightKg = 80.0),
                        PackageItemEntity(packageId = chestTriId, exerciseId = exId("بنش مائل بالدمبل"), sets = 3, reps = 12, weightKg = 30.0),
                        PackageItemEntity(packageId = chestTriId, exerciseId = exId("دفع ترايسبس بالحبل"), sets = 3, reps = 15, weightKg = 25.0),
                    )
                )

                val backBiId = packageDao.insertPackage(
                    PackageEntity(
                        name = "الظهر والبايسبس",
                        description = "Back & Biceps Pull Day",
                        isPreset = true,
                    )
                )
                packageDao.insertPackageItems(
                    listOf(
                        PackageItemEntity(packageId = backBiId, exerciseId = exId("سحب عالي أمامي واسع"), sets = 4, reps = 12, weightKg = 65.0),
                        PackageItemEntity(packageId = backBiId, exerciseId = exId("تجديف بالبار منحني"), sets = 4, reps = 10, weightKg = 70.0),
                        PackageItemEntity(packageId = backBiId, exerciseId = exId("تبادل بايسبس بالدمبل"), sets = 3, reps = 12, weightKg = 16.0),
                    )
                )

                val legDayId = packageDao.insertPackage(
                    PackageEntity(
                        name = "الأرجل والأكتاف",
                        description = "Lower Body & Shoulders",
                        isPreset = true,
                    )
                )
                packageDao.insertPackageItems(
                    listOf(
                        PackageItemEntity(packageId = legDayId, exerciseId = exId("سكوات حر بالبار"), sets = 4, reps = 8, weightKg = 110.0),
                        PackageItemEntity(packageId = legDayId, exerciseId = exId("دفع أرجل جهاز (Leg Press)"), sets = 4, reps = 12, weightKg = 180.0),
                        PackageItemEntity(packageId = legDayId, exerciseId = exId("ضغط كتف بالدمبل جالس"), sets = 4, reps = 10, weightKg = 26.0),
                    )
                )
            }
        }
    }

    private suspend fun getOrCreateWorkoutId(date: String): Long {
        val existing = workoutDao.getWorkoutByDateOnce(date)
        if (existing != null) return existing.id
        val insertedId = workoutDao.insertWorkout(WorkoutEntity(date = date))
        if (insertedId != -1L) return insertedId
        return workoutDao.getWorkoutByDateOnce(date)!!.id
    }

    suspend fun createCustomExercise(
        name: String,
        muscleGroup: String,
        sets: Int = 3,
        reps: Int = 12,
        weightKg: Double = 20.0,
    ): Long {
        return exerciseDao.insert(
            ExerciseEntity(
                name = name.trim(),
                muscleGroup = muscleGroup,
                isCustom = true,
                defaultSets = sets.coerceIn(1, 20),
                defaultReps = reps.coerceIn(1, 200),
                defaultWeightKg = weightKg.coerceAtLeast(0.0),
            )
        )
    }

    suspend fun updateExercise(exercise: ExerciseEntity) {
        exerciseDao.update(exercise)
    }

    suspend fun deleteExercise(exerciseId: Long) {
        exerciseDao.deleteById(exerciseId)
    }

    suspend fun addExerciseToDate(date: String, exerciseId: Long) {
        db.withTransaction {
            val workoutId = getOrCreateWorkoutId(date)
            val existingForToday = workoutDao.getSetsForWorkoutExerciseOnce(workoutId, exerciseId)
            val nextStartNumber = (existingForToday.maxOfOrNull { it.setNumber } ?: 0) + 1

            val exercise = exerciseDao.getAllOnce().firstOrNull { it.id == exerciseId }
            val lastPlayed = workoutDao.getRecentDoneSetsForExercise(exerciseId, date)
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
                )
            }
            workoutDao.insertSets(setsToInsert)
            restDayDao.deleteByDate(date)
        }
    }

    suspend fun addSetToExercise(workoutId: Long, exerciseId: Long) {
        db.withTransaction {
            val existing = workoutDao.getSetsForWorkoutExerciseOnce(workoutId, exerciseId)
            val last = existing.lastOrNull()
            val nextSetNumber = (existing.maxOfOrNull { it.setNumber } ?: 0) + 1
            workoutDao.insertSet(
                WorkoutSetEntity(
                    workoutId = workoutId,
                    exerciseId = exerciseId,
                    setNumber = nextSetNumber,
                    weightKg = last?.weightKg ?: 20.0,
                    reps = last?.reps ?: 10,
                    isDone = false,
                )
            )
        }
    }

    suspend fun updateSet(setId: Long, weightKg: Double, reps: Int) {
        workoutDao.updateSetValues(
            setId = setId,
            weightKg = weightKg.coerceAtLeast(0.0),
            reps = reps.coerceAtLeast(0),
        )
    }

    suspend fun toggleSetDone(row: FlatWorkoutSetRow): Boolean {
        val newDone = !row.isDone
        workoutDao.updateSetDone(setId = row.id, isDone = newDone)
        if (newDone) {
            restDayDao.deleteByDate(row.workoutDate)
        }
        return newDone
    }

    suspend fun updateSetType(setId: Long, setType: String) {
        workoutDao.updateSetType(setId = setId, setType = setType)
    }

    suspend fun deleteSet(setId: Long) {
        workoutDao.deleteSetById(setId)
    }

    suspend fun removeExerciseFromWorkout(workoutId: Long, exerciseId: Long) {
        workoutDao.deleteExerciseFromWorkout(workoutId, exerciseId)
    }

    suspend fun toggleRestDay(date: String) {
        db.withTransaction {
            if (restDayDao.isRestDayOnce(date)) {
                restDayDao.deleteByDate(date)
            } else {
                restDayDao.insert(RestDayEntity(date = date))
            }
        }
    }

    suspend fun savePackage(
        packageId: Long?,
        name: String,
        description: String?,
        items: List<PackageItemDraft>,
    ) {
        db.withTransaction {
            val targetId = if (packageId == null || packageId == 0L) {
                packageDao.insertPackage(
                    PackageEntity(
                        name = name.trim(),
                        description = description?.trim()?.takeIf { it.isNotEmpty() },
                        isPreset = false,
                    )
                )
            } else {
                val existing = packageDao.getPackageWithItemsOnce(packageId)?.pkg
                if (existing != null) {
                    packageDao.updatePackage(
                        existing.copy(
                            name = name.trim(),
                            description = description?.trim()?.takeIf { it.isNotEmpty() },
                        )
                    )
                    packageDao.deleteItemsByPackageId(packageId)
                    packageId
                } else {
                    packageDao.insertPackage(
                        PackageEntity(
                            name = name.trim(),
                            description = description?.trim()?.takeIf { it.isNotEmpty() },
                            isPreset = false,
                        )
                    )
                }
            }
            val entities = items.map { draft ->
                PackageItemEntity(
                    packageId = targetId,
                    exerciseId = draft.exerciseId,
                    sets = draft.sets.coerceIn(1, 20),
                    reps = draft.reps.coerceIn(1, 200),
                    weightKg = draft.weightKg.coerceAtLeast(0.0),
                )
            }
            packageDao.insertPackageItems(entities)
        }
    }

    suspend fun deleteCustomPackage(packageId: Long) {
        packageDao.deleteCustomPackage(packageId)
    }

    suspend fun addPackageToDate(packageId: Long, date: String) {
        db.withTransaction {
            val pkg = packageDao.getPackageWithItemsOnce(packageId) ?: return@withTransaction
            val workoutId = getOrCreateWorkoutId(date)
            val toInsert = mutableListOf<WorkoutSetEntity>()
            for (itemWithExercise in pkg.items) {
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
                        )
                    )
                }
            }
            if (toInsert.isNotEmpty()) {
                workoutDao.insertSets(toInsert)
                restDayDao.deleteByDate(date)
            }
        }
    }

    suspend fun exportBackupJson(): String {
        val exercises = exerciseDao.getAllOnce()
        val workouts = workoutDao.getAllWorkoutsOnce()
        val sets = workoutDao.getAllRawSetsOnce()
        val packages = packageDao.getAllPackagesOnce()
        val packageItems = packageDao.getAllPackageItemsOnce()
        val restDays = restDayDao.getAllRestDaysOnce()
        val bodyMeasurements = bodyMeasurementDao.getAllOnce()

        val root = JSONObject()
        root.put("version", 4)
        root.put("exportedAt", System.currentTimeMillis())

        root.put("exercises", JSONArray().apply {
            exercises.forEach { ex ->
                put(JSONObject().apply {
                    put("id", ex.id)
                    put("name", ex.name)
                    put("muscleGroup", ex.muscleGroup)
                    put("isCustom", ex.isCustom)
                    put("defaultSets", ex.defaultSets)
                    put("defaultReps", ex.defaultReps)
                    put("defaultWeightKg", ex.defaultWeightKg)
                })
            }
        })
        root.put("workouts", JSONArray().apply {
            workouts.forEach { w ->
                put(JSONObject().apply {
                    put("id", w.id)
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

    suspend fun importBackupJson(rawJson: String): Result<Unit> = runCatching {
        val root = JSONObject(rawJson)
        val exercisesArr = root.getJSONArray("exercises")
        val workoutsArr = root.getJSONArray("workouts")
        val setsArr = root.getJSONArray("workoutSets")
        val packagesArr = root.optJSONArray("packages") ?: JSONArray()
        val packageItemsArr = root.optJSONArray("packageItems") ?: JSONArray()
        val restDaysArr = root.optJSONArray("restDays") ?: JSONArray()
        val bodyArr = root.optJSONArray("bodyMeasurements") ?: JSONArray()

        db.withTransaction {
            db.clearAllTables()

            val exMap = mutableMapOf<Long, Long>()
            for (i in 0 until exercisesArr.length()) {
                val obj = exercisesArr.getJSONObject(i)
                val oldId = obj.getLong("id")
                val newId = exerciseDao.insert(
                    ExerciseEntity(
                        name = obj.getString("name"),
                        muscleGroup = obj.getString("muscleGroup"),
                        isCustom = obj.optBoolean("isCustom", false),
                        defaultSets = obj.optInt("defaultSets", 3),
                        defaultReps = obj.optInt("defaultReps", 12),
                        defaultWeightKg = obj.optDouble("defaultWeightKg", 20.0),
                    )
                )
                exMap[oldId] = newId
            }

            val workoutMap = mutableMapOf<Long, Long>()
            for (i in 0 until workoutsArr.length()) {
                val obj = workoutsArr.getJSONObject(i)
                val oldId = obj.getLong("id")
                val newId = workoutDao.insertWorkout(
                    WorkoutEntity(
                        date = obj.getString("date"),
                        title = obj.optString("title").takeIf { it.isNotBlank() && it != "null" },
                        notes = obj.optString("notes").takeIf { it.isNotBlank() && it != "null" },
                    )
                )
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
                    )
                )
            }
            packageDao.insertPackageItems(itemsToInsert)

            for (i in 0 until restDaysArr.length()) {
                restDayDao.insert(RestDayEntity(date = restDaysArr.getString(i)))
            }

            val bodyList = mutableListOf<BodyMeasurementEntity>()
            for (i in 0 until bodyArr.length()) {
                val obj = bodyArr.getJSONObject(i)
                fun optNullableDouble(key: String): Double? =
                    if (obj.isNull(key)) null else obj.optDouble(key).takeIf { !it.isNaN() }
                bodyList.add(
                    BodyMeasurementEntity(
                        recordedAtMillis = obj.optLong("recordedAtMillis", System.currentTimeMillis()),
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
                    )
                )
            }
            if (bodyList.isNotEmpty()) {
                bodyMeasurementDao.insertAll(bodyList)
            }
        }
    }
}
