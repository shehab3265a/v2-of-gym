package com.example.core.utils

import androidx.compose.runtime.Immutable
import com.example.core.database.BodyMeasurementEntity
import java.util.Locale

enum class BodyTrendType {
    LEAN_GAIN,
    CUTTING,
    WEIGHT_GAIN,
    WEIGHT_LOSS,
    STABLE,
    NEEDS_MORE_DATA,
}

@Immutable
data class BodyMeasurementEntryUi(
    val id: Long,
    val dateIso: String,
    val arabicDate: String,
    val weightKg: Double,
    val bodyFatPercent: Double,
    val muscleMassKg: Double,
    val isMeasuredMuscle: Boolean,
    val heightCm: Double?,
    val chestCm: Double?,
    val waistCm: Double?,
    val armCm: Double?,
    val thighCm: Double?,
    val notes: String?,
    val weightDeltaPrev: Double?,
    val fatDeltaPrev: Double?,
    val muscleDeltaPrev: Double?,
)

@Immutable
data class BodyStatsUiState(
    val currentWeightKg: Double = 79.5,
    val currentFatPercent: Double = 13.2,
    val currentMuscleMassKg: Double = 69.0,
    val isMeasuredMuscle: Boolean = false,
    val currentFatMassKg: Double = 10.5,
    val currentHeightCm: Double? = null,
    val bmi: Double? = null,
    val bmiLabel: String? = null,
    val chestCm: Double? = null,
    val waistCm: Double? = null,
    val armCm: Double? = null,
    val thighCm: Double? = null,
    val chestDeltaPrev: Double? = null,
    val waistDeltaPrev: Double? = null,
    val armDeltaPrev: Double? = null,
    val thighDeltaPrev: Double? = null,
    val weightDeltaPrev: Double? = null,
    val fatDeltaPrev: Double? = null,
    val muscleDeltaPrev: Double? = null,
    val weightDeltaTotal: Double? = null,
    val fatDeltaTotal: Double? = null,
    val muscleDeltaTotal: Double? = null,
    val trendType: BodyTrendType = BodyTrendType.NEEDS_MORE_DATA,
    val trendTitle: String = "بانتظار القياس الثاني",
    val trendDescription: String = "سجّل قياسًا جديدًا للمقارنة وتحديد الزيادة والنقصان تلقائيًا",
    val entriesCount: Int = 0,
    val history: List<BodyMeasurementEntryUi> = emptyList(),
)

object BodyStatsCalculator {
    fun buildUiState(
        measurements: List<BodyMeasurementEntity>,
        fallbackWeightKg: Double,
        fallbackFatPercent: Double,
    ): BodyStatsUiState {
        if (measurements.isEmpty()) {
            val lean = fallbackWeightKg * (1.0 - fallbackFatPercent / 100.0)
            val fatMass = fallbackWeightKg * (fallbackFatPercent / 100.0)
            return BodyStatsUiState(
                currentWeightKg = fallbackWeightKg,
                currentFatPercent = fallbackFatPercent,
                currentMuscleMassKg = lean,
                isMeasuredMuscle = false,
                currentFatMassKg = fatMass,
            )
        }

        val sorted = measurements.sortedWith(
            compareByDescending<BodyMeasurementEntity> { it.dateIso }
                .thenByDescending { it.recordedAtMillis }
                .thenByDescending { it.id }
        )

        val latest = sorted.first()
        val prev = sorted.getOrNull(1)
        val oldest = sorted.lastOrNull()?.takeIf { sorted.size >= 2 }

        fun effectiveMuscle(e: BodyMeasurementEntity): Double =
            e.muscleMassKg ?: (e.weightKg * (1.0 - e.bodyFatPercent / 100.0))

        val latestMuscle = effectiveMuscle(latest)
        val prevMuscle = prev?.let(::effectiveMuscle)
        val oldestMuscle = oldest?.let(::effectiveMuscle)

        val wDeltaPrev = prev?.let { latest.weightKg - it.weightKg }
        val fDeltaPrev = prev?.let { latest.bodyFatPercent - it.bodyFatPercent }
        val mDeltaPrev = prevMuscle?.let { latestMuscle - it }

        val wDeltaTotal = oldest?.let { latest.weightKg - it.weightKg }
        val fDeltaTotal = oldest?.let { latest.bodyFatPercent - it.bodyFatPercent }
        val mDeltaTotal = oldestMuscle?.let { latestMuscle - it }

        val effectiveHeight = sorted.firstNotNullOfOrNull { it.heightCm }
        val bmiValue = effectiveHeight?.takeIf { it > 80.0 }?.let { h ->
            val hm = h / 100.0
            latest.weightKg / (hm * hm)
        }
        val bmiCategory = bmiValue?.let { b ->
            when {
                b < 18.5 -> "نحافة"
                b < 25.0 -> "وزن مثالي"
                b < 30.0 -> "زيادة وزن"
                else -> "سمنة"
            }
        }

        val (trendType, trendTitle, trendDescription) = if (prev == null || wDeltaPrev == null || fDeltaPrev == null) {
            Triple(
                BodyTrendType.NEEDS_MORE_DATA,
                "أول قياس مسجل بنجاح",
                "سجّل قياسًا آخر لاحقًا لمقارنة الزيادة والنقصان وتقييم تطور اللاعب",
            )
        } else {
            val eps = 0.15
            when {
                wDeltaPrev > eps && fDeltaPrev <= eps -> Triple(
                    BodyTrendType.LEAN_GAIN,
                    "تضخيم عضلي نظيف ▲",
                    "الوزن زاد مع ثبات أو نزول نسبة الدهون — تطور ممتاز في الكتلة الصافية",
                )
                wDeltaPrev > eps && fDeltaPrev > eps -> Triple(
                    BodyTrendType.WEIGHT_GAIN,
                    "زيادة في الوزن والدهون ▲",
                    "يوجد زيادة في الوزن الكلي ونسبة الدهون مقارنة بالقياس السابق",
                )
                wDeltaPrev < -eps && fDeltaPrev < -eps -> Triple(
                    BodyTrendType.CUTTING,
                    "تنشيف ناجح ▼",
                    "نزول في الوزن ونسبة الدهون معًا مقارنة بالقياس السابق",
                )
                wDeltaPrev < -eps && fDeltaPrev > eps -> Triple(
                    BodyTrendType.WEIGHT_LOSS,
                    "نقصان وزن مع ارتفاع دهون ▼",
                    "انخفض الوزن لكن ارتفعت نسبة الدهون — ركّز على البروتين وتمارين المقاومة",
                )
                wDeltaPrev < -eps -> Triple(
                    BodyTrendType.WEIGHT_LOSS,
                    "نقصان في الوزن الكلي ▼",
                    "انخفاض الوزن مقارنة بالقياس السابق مع ثبات نسبة الدهون",
                )
                fDeltaPrev < -eps -> Triple(
                    BodyTrendType.CUTTING,
                    "إعادة تشكيل جسم ممتازة 🔥",
                    "الوزن ثابت تقريبًا مع انخفاض نسبة الدهون وزيادة الكتلة الصافية",
                )
                fDeltaPrev > eps -> Triple(
                    BodyTrendType.WEIGHT_GAIN,
                    "ارتفاع في نسبة الدهون",
                    "ثبات في الوزن مع زيادة طفيفة في نسبة الدهون مقارنة بالسابق",
                )
                else -> Triple(
                    BodyTrendType.STABLE,
                    "ثبات في القياسات •",
                    "الوزن ونسبة الدهون مستقران مقارنة بالقياس السابق",
                )
            }
        }

        val historyUi = sorted.mapIndexed { idx, entry ->
            val olderEntry = sorted.getOrNull(idx + 1)
            val entryMuscle = effectiveMuscle(entry)
            val olderMuscle = olderEntry?.let(::effectiveMuscle)
            BodyMeasurementEntryUi(
                id = entry.id,
                dateIso = entry.dateIso,
                arabicDate = DateStreakUtils.arabicDateFull(entry.dateIso),
                weightKg = entry.weightKg,
                bodyFatPercent = entry.bodyFatPercent,
                muscleMassKg = entryMuscle,
                isMeasuredMuscle = entry.muscleMassKg != null,
                heightCm = entry.heightCm,
                chestCm = entry.chestCm,
                waistCm = entry.waistCm,
                armCm = entry.armCm,
                thighCm = entry.thighCm,
                notes = entry.notes,
                weightDeltaPrev = olderEntry?.let { entry.weightKg - it.weightKg },
                fatDeltaPrev = olderEntry?.let { entry.bodyFatPercent - it.bodyFatPercent },
                muscleDeltaPrev = olderMuscle?.let { entryMuscle - it },
            )
        }

        return BodyStatsUiState(
            currentWeightKg = latest.weightKg,
            currentFatPercent = latest.bodyFatPercent,
            currentMuscleMassKg = latestMuscle,
            isMeasuredMuscle = latest.muscleMassKg != null,
            currentFatMassKg = latest.weightKg * (latest.bodyFatPercent / 100.0),
            currentHeightCm = effectiveHeight,
            bmi = bmiValue,
            bmiLabel = bmiCategory,
            chestCm = latest.chestCm,
            waistCm = latest.waistCm,
            armCm = latest.armCm,
            thighCm = latest.thighCm,
            chestDeltaPrev = if (latest.chestCm != null && prev?.chestCm != null) latest.chestCm - prev.chestCm else null,
            waistDeltaPrev = if (latest.waistCm != null && prev?.waistCm != null) latest.waistCm - prev.waistCm else null,
            armDeltaPrev = if (latest.armCm != null && prev?.armCm != null) latest.armCm - prev.armCm else null,
            thighDeltaPrev = if (latest.thighCm != null && prev?.thighCm != null) latest.thighCm - prev.thighCm else null,
            weightDeltaPrev = wDeltaPrev,
            fatDeltaPrev = fDeltaPrev,
            muscleDeltaPrev = mDeltaPrev,
            weightDeltaTotal = wDeltaTotal,
            fatDeltaTotal = fDeltaTotal,
            muscleDeltaTotal = mDeltaTotal,
            trendType = trendType,
            trendTitle = trendTitle,
            trendDescription = trendDescription,
            entriesCount = sorted.size,
            history = historyUi,
        )
    }

    fun formatSignedDelta(delta: Double, unit: String): String {
        val absVal = kotlin.math.abs(delta)
        val formatted = String.format(Locale.US, "%.1f", absVal).trimEnd('0').trimEnd('.')
        return when {
            delta > 0.05 -> "▲ +$formatted $unit"
            delta < -0.05 -> "▼ -$formatted $unit"
            else -> "• ثابت"
        }
    }
}
