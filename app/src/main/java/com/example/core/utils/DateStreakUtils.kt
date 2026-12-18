package com.example.core.utils

import androidx.compose.ui.graphics.Color
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale

object DateStreakUtils {
    private val usSymbols = DecimalFormatSymbols(Locale.US)
    private val weightFormatter = ThreadLocal.withInitial { DecimalFormat("#.##", usSymbols) }
    private val volumeFormatter = ThreadLocal.withInitial { DecimalFormat("#,##0.#", usSymbols) }

    private val arabicShortDays = arrayOf("سبت", "أحد", "إثنين", "ثلاثاء", "أربعاء", "خميس", "جمعة")
    private val arabicFullDays = arrayOf("السبت", "الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة")
    private val arabicMonths = arrayOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )

    // Howard Hinnant civil-to-days (1970-01-01 == 0, Thursday)
    private fun daysFromCivil(year: Int, month: Int, day: Int): Long {
        val y = if (month <= 2) year - 1 else year
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val doy = (153 * (month + (if (month > 2) -3 else 9)) + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097L + doe - 719468L
    }

    private fun civilFromDays(epochDay: Long): Triple<Int, Int, Int> {
        val z = epochDay + 719468L
        val era = (if (z >= 0) z else z - 146096L) / 146097L
        val doe = (z - era * 146097L).toInt()
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val y = yoe + era.toInt() * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = mp + (if (mp < 10) 3 else -9)
        val year = y + (if (m <= 2) 1 else 0)
        return Triple(year, m, d)
    }

    private fun formatCivil(year: Int, month: Int, day: Int): String {
        val sb = StringBuilder(10)
        sb.append(year).append('-')
        if (month < 10) sb.append('0')
        sb.append(month).append('-')
        if (day < 10) sb.append('0')
        sb.append(day)
        return sb.toString()
    }

    private fun formatEpochDay(epochDay: Long): String {
        val (y, m, d) = civilFromDays(epochDay)
        return formatCivil(y, m, d)
    }

    private fun parseYmdOrToday(iso: String): Triple<Int, Int, Int> {
        if (iso.length == 10 && iso[4] == '-' && iso[7] == '-') {
            val y = iso.substring(0, 4).toIntOrNull()
            val m = iso.substring(5, 7).toIntOrNull()
            val d = iso.substring(8, 10).toIntOrNull()
            if (y != null && m != null && d != null && m in 1..12 && d in 1..31) {
                return Triple(y, m, d)
            }
        }
        val cal = Calendar.getInstance()
        return Triple(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    private fun parseEpochDay(iso: String): Long {
        val (y, m, d) = parseYmdOrToday(iso)
        return daysFromCivil(y, m, d)
    }

    /** 0 = Saturday .. 6 = Friday */
    private fun saturdayBasedDayIndex(epochDay: Long): Int {
        return (((epochDay + 5L) % 7L) + 7L).toInt() % 7
    }

    fun todayIso(): String {
        val cal = Calendar.getInstance()
        return formatCivil(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun isoDaysOffset(daysOffset: Int, fromIso: String = todayIso()): String {
        return formatEpochDay(parseEpochDay(fromIso) + daysOffset.toLong())
    }

    fun currentWeekSaturdayToFriday(todayIso: String = todayIso()): List<String> {
        val todayEpoch = parseEpochDay(todayIso)
        val daysSinceSaturday = saturdayBasedDayIndex(todayEpoch)
        val saturdayEpoch = todayEpoch - daysSinceSaturday
        return List(7) { offset -> formatEpochDay(saturdayEpoch + offset) }
    }

    /**
     * Returns 6 week windows ending with the current week (Saturday-to-Friday),
     * each Pair<Label, Set<IsoDates>>.
     */
    fun lastSixWeeks(todayIso: String = todayIso()): List<Pair<String, Set<String>>> {
        val todayEpoch = parseEpochDay(todayIso)
        val thisWeekStart = todayEpoch - saturdayBasedDayIndex(todayEpoch)
        return List(6) { index ->
            val weeksBack = 5 - index
            val weekStart = thisWeekStart - weeksBack * 7L
            val dates = HashSet<String>(10)
            for (d in 0 until 7) {
                dates.add(formatEpochDay(weekStart + d))
            }
            val label = if (weeksBack == 0) "الحالي" else "أ${index + 1}"
            label to dates
        }
    }

    fun lastNDays(days: Int = 30, todayIso: String = todayIso()): List<String> {
        val todayEpoch = parseEpochDay(todayIso)
        return List(days) { i ->
            formatEpochDay(todayEpoch - (days - 1 - i).toLong())
        }
    }

    fun calculateStreak(
        workoutDates: Set<String>,
        restDates: Set<String>,
        todayIso: String = todayIso(),
    ): Int {
        if (workoutDates.isEmpty() && restDates.isEmpty()) return 0
        var streak = 0
        if (todayIso in workoutDates) {
            streak += 1
        }
        var dayEpoch = parseEpochDay(todayIso) - 1L
        var checked = 0
        while (checked < 3650) {
            val day = formatEpochDay(dayEpoch)
            when {
                day in workoutDates -> streak += 1
                day in restDates -> Unit
                else -> break
            }
            dayEpoch -= 1L
            checked += 1
        }
        return streak
    }

    fun arabicDayShort(iso: String): String {
        val idx = saturdayBasedDayIndex(parseEpochDay(iso))
        return arabicShortDays[idx]
    }

    fun arabicDayFull(iso: String): String {
        val idx = saturdayBasedDayIndex(parseEpochDay(iso))
        return arabicFullDays[idx]
    }

    fun dayNumber(iso: String): String {
        return parseYmdOrToday(iso).third.toString()
    }

    fun shortSlashDate(iso: String): String {
        val (_, month, day) = parseYmdOrToday(iso)
        return "$day/$month"
    }

    fun arabicDateFull(iso: String): String {
        val (y, m, d) = parseYmdOrToday(iso)
        val dayName = arabicFullDays[saturdayBasedDayIndex(daysFromCivil(y, m, d))]
        val monthName = arabicMonths.getOrElse(m - 1) { "" }
        return "$dayName، $d $monthName"
    }

    fun formatWeight(weight: Double): String {
        return weightFormatter.get()?.format(weight) ?: weight.toString()
    }

    fun formatVolume(volume: Double): String {
        return volumeFormatter.get()?.format(volume) ?: volume.toString()
    }

    fun formatTimer(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        val mStr = if (mins < 10) "0$mins" else mins.toString()
        val sStr = if (secs < 10) "0$secs" else secs.toString()
        return "$mStr:$sStr"
    }
}

@androidx.compose.runtime.Immutable
data class MuscleGroupMeta(
    val id: String,
    val arTitle: String,
    val arShort: String,
    val enTitle: String,
    val category: String,
    val badgeColor: Color,
)

object MuscleGroups {
    val groups: List<MuscleGroupMeta> = listOf(
        MuscleGroupMeta("Chest", "عضلات الصدر", "الصدر", "Chest", "upper", Color(0xFFEC4899)),
        MuscleGroupMeta("Back", "عضلات الظهر", "الظهر", "Back", "upper", Color(0xFFC084FC)),
        MuscleGroupMeta("Legs", "عضلات الأرجل", "الأرجل", "Legs", "lower", Color(0xFFA855F7)),
        MuscleGroupMeta("Shoulders", "عضلات الأكتاف", "الأكتاف", "Shoulders", "upper", Color(0xFFF472B6)),
        MuscleGroupMeta("Biceps", "عضلة البايسبس", "البايسبس", "Biceps", "arms", Color(0xFF9333EA)),
        MuscleGroupMeta("Triceps", "عضلة الترايسبس", "الترايسبس", "Triceps", "arms", Color(0xFFA855F7)),
        MuscleGroupMeta("Forearms", "عضلات الساعد", "الساعد", "Forearms", "arms", Color(0xFF8B5CF6)),
        MuscleGroupMeta("Abs", "عضلات البطن", "البطن", "Abs", "core", Color(0xFF38BDF8)),
    )

    val allEnglish: List<String> = groups.map { it.id }

    fun normalize(muscleGroup: String): String = when (muscleGroup.trim().lowercase()) {
        "chest", "chest_upper", "chest_middle", "chest_lower" -> "Chest"
        "back", "traps", "trapezius", "lower back", "lower_back",
        "back_lats", "back_traps", "back_lower" -> "Back"
        "legs", "quads", "quadriceps", "hamstrings", "glutes", "calves",
        "inner thighs", "inner_thighs", "adductors",
        "legs_quads", "legs_hamstrings", "legs_glutes", "legs_calves" -> "Legs"
        "shoulders", "delt_front", "delt_side", "delt_rear" -> "Shoulders"
        "biceps", "arms", "biceps_short", "biceps_long" -> "Biceps"
        "triceps", "triceps_long", "triceps_lateral", "triceps_medial" -> "Triceps"
        "forearms", "forearm", "wrists", "wrist", "grip" -> "Forearms"
        "abs", "core", "obliques", "abductors", "abs_upper", "abs_lower", "abs_obliques" -> "Abs"
        else -> muscleGroup
    }

    fun metaFor(muscleGroup: String): MuscleGroupMeta {
        val norm = normalize(muscleGroup)
        return groups.firstOrNull { it.id == norm } ?: groups.first()
    }

    fun toArabic(muscleGroup: String): String = metaFor(muscleGroup).arShort

    fun badgeColor(muscleGroup: String): Color = metaFor(muscleGroup).badgeColor
}
