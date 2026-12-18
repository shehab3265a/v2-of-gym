package com.example.core.catalog

import com.example.core.database.ExerciseAliasEntity
import com.example.core.database.ExerciseEntity
import com.example.core.utils.MuscleGroups
import kotlin.math.max
import kotlin.math.min

data class ExerciseMatchCandidate(
    val exercise: ExerciseEntity,
    val matchedText: String,
    val score: Double,
    val isExactAliasMatch: Boolean,
)

/**
 * Purely local deterministic Arabic + English normalizer and fuzzy matcher (NO AI).
 * Handles Arabic letter normalization (أ/إ/آ -> ا, ة -> ه, ى -> ي), diacritics stripping,
 * token overlap, Levenshtein edit distance, and muscleGroup / targetAreas weighting.
 */
object ExerciseMatcher {

    fun normalizeText(raw: String): String {
        if (raw.isBlank()) return ""
        val sb = StringBuilder(raw.length)
        var lastWasSpace = true
        for (ch in raw.trim()) {
            val code = ch.code
            // Strip Arabic tashkeel / harakat and tatweel
            if (code in 0x064B..0x065F || code == 0x0670 || code in 0x06D6..0x06ED || code == 0x0640) {
                continue
            }
            val mapped = when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ة' -> 'ه'
                'ى' -> 'ي'
                'ؤ' -> 'و'
                'ئ' -> 'ي'
                '٠' -> '0'
                '١' -> '1'
                '٢' -> '2'
                '٣' -> '3'
                '٤' -> '4'
                '٥' -> '5'
                '٦' -> '6'
                '٧' -> '7'
                '٨' -> '8'
                '٩' -> '9'
                '-', '_', '/', '\\', ',', '،', ';', '؛', '(', ')', '[', ']', '.', '+', ':' -> ' '
                else -> ch.lowercaseChar()
            }
            if (mapped.isWhitespace()) {
                if (!lastWasSpace) {
                    sb.append(' ')
                    lastWasSpace = true
                }
            } else {
                sb.append(mapped)
                lastWasSpace = false
            }
        }
        return sb.toString().trim()
    }

    fun tokenize(normalized: String): Set<String> = normalized
        .split(' ')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()

    fun levenshteinDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)

        for (i in 1..a.length) {
            curr[0] = i
            val ca = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (ca == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost,
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }

    fun similarity(normalizedA: String, normalizedB: String): Double {
        if (normalizedA.isEmpty() || normalizedB.isEmpty()) return 0.0
        if (normalizedA == normalizedB) return 1.0
        val maxLen = max(normalizedA.length, normalizedB.length)
        val dist = levenshteinDistance(normalizedA, normalizedB)
        return (1.0 - dist.toDouble() / maxLen.toDouble()).coerceIn(0.0, 1.0)
    }

    private fun tokenOverlapScore(tokensA: Set<String>, tokensB: Set<String>): Double {
        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0
        var matched = 0.0
        for (ta in tokensA) {
            var bestTokenSim = 0.0
            for (tb in tokensB) {
                val sim = when {
                    ta == tb -> 1.0
                    ta.length >= 3 && tb.length >= 3 && (tb.contains(ta) || ta.contains(tb)) -> 0.86
                    else -> similarity(ta, tb)
                }
                if (sim > bestTokenSim) bestTokenSim = sim
            }
            if (bestTokenSim >= 0.72) {
                matched += bestTokenSim
            }
        }
        val denom = max(tokensA.size, tokensB.size).toDouble()
        return (matched / denom).coerceIn(0.0, 1.0)
    }

    fun matchesSearchQuery(
        exercise: ExerciseEntity,
        aliases: List<ExerciseAliasEntity>,
        rawQuery: String,
    ): Boolean {
        val q = normalizeText(rawQuery)
        if (q.isEmpty()) return true

        val candidates = buildList {
            add(normalizeText(exercise.name))
            if (exercise.primaryName.isNotBlank()) add(normalizeText(exercise.primaryName))
            if (exercise.targetAreas.isNotBlank()) add(normalizeText(exercise.targetAreas))
            add(normalizeText(MuscleGroups.toArabic(exercise.muscleGroup)))
            add(normalizeText(exercise.muscleGroup))
            exercise.secondaryMuscleGroupsList().forEach { sec ->
                add(normalizeText(sec))
                add(normalizeText(MuscleGroups.toArabic(sec)))
            }
            aliases.forEach { alias ->
                add(alias.normalizedAlias.ifBlank { normalizeText(alias.alias) })
            }
        }.filter { it.isNotEmpty() }

        if (candidates.any { it.contains(q) }) return true

        val qTokens = tokenize(q)
        if (qTokens.size >= 2 && candidates.any { cand ->
                val cTokens = tokenize(cand)
                qTokens.all { qt -> cTokens.any { ct -> ct.contains(qt) || similarity(qt, ct) >= 0.78 } }
            }
        ) {
            return true
        }

        if (q.length >= 4) {
            return candidates.any { cand -> similarity(q, cand) >= 0.72 }
        }
        return false
    }

    fun findStrongMatches(
        rawQuery: String,
        selectedMuscleGroup: String?,
        selectedTargetAreas: String?,
        exercises: List<ExerciseEntity>,
        aliasesByExerciseRowId: Map<Long, List<ExerciseAliasEntity>>,
        limit: Int = 3,
    ): List<ExerciseMatchCandidate> {
        val normQuery = normalizeText(rawQuery)
        if (normQuery.length < 2) return emptyList()

        val queryTokens = tokenize(normQuery)
        val normSelectedMuscle = selectedMuscleGroup?.takeIf { it.isNotBlank() }?.let { MuscleGroups.normalize(it) }
        val normSelectedTargets = tokenize(normalizeText(selectedTargetAreas.orEmpty()))

        val scored = mutableListOf<ExerciseMatchCandidate>()

        for (ex in exercises) {
            val aliasList = aliasesByExerciseRowId[ex.id].orEmpty()
            val textPool = linkedMapOf<String, String>()
            textPool[normalizeText(ex.name)] = ex.name
            if (ex.primaryName.isNotBlank()) {
                textPool.putIfAbsent(normalizeText(ex.primaryName), ex.primaryName)
            }
            for (alias in aliasList) {
                val n = alias.normalizedAlias.ifBlank { normalizeText(alias.alias) }
                if (n.isNotEmpty()) textPool.putIfAbsent(n, alias.alias)
            }

            var bestTextScore = 0.0
            var bestMatchedLabel = ex.name
            var isExact = false

            for ((normCandidate, rawLabel) in textPool) {
                if (normCandidate.isEmpty()) continue
                val candidateScore = when {
                    normCandidate == normQuery -> {
                        isExact = true
                        1.0
                    }
                    normCandidate.contains(normQuery) || (normCandidate.length >= 4 && normQuery.contains(normCandidate)) -> {
                        val lenRatio = min(normCandidate.length, normQuery.length).toDouble() /
                            max(normCandidate.length, normQuery.length).toDouble()
                        (0.80 + 0.16 * lenRatio).coerceAtMost(0.96)
                    }
                    else -> {
                        val lev = similarity(normQuery, normCandidate)
                        val tok = tokenOverlapScore(queryTokens, tokenize(normCandidate))
                        max(lev, tok * 0.94)
                    }
                }
                if (candidateScore > bestTextScore) {
                    bestTextScore = candidateScore
                    bestMatchedLabel = rawLabel
                }
            }

            if (bestTextScore < 0.62) continue

            var adjustedScore = bestTextScore
            if (normSelectedMuscle != null) {
                val primaryMatches = MuscleGroups.normalize(ex.muscleGroup) == normSelectedMuscle
                val belongs = primaryMatches || ex.secondaryMuscleGroupsList().any {
                    MuscleGroups.normalize(it) == normSelectedMuscle
                }
                adjustedScore += when {
                    belongs -> 0.08
                    isExact -> -0.02
                    else -> -0.14
                }
            }

            if (normSelectedTargets.isNotEmpty() && ex.targetAreas.isNotBlank()) {
                val exTargetTokens = tokenize(normalizeText(ex.targetAreas))
                val targetOverlap = tokenOverlapScore(normSelectedTargets, exTargetTokens)
                adjustedScore += targetOverlap * 0.08
            }

            val finalScore = adjustedScore.coerceIn(0.0, 1.0)
            if (isExact || finalScore >= 0.74) {
                scored.add(
                    ExerciseMatchCandidate(
                        exercise = ex,
                        matchedText = bestMatchedLabel,
                        score = finalScore,
                        isExactAliasMatch = isExact,
                    )
                )
            }
        }

        return scored
            .sortedWith(
                compareByDescending<ExerciseMatchCandidate> { it.isExactAliasMatch }
                    .thenByDescending { it.score }
            )
            .take(limit)
    }
}
