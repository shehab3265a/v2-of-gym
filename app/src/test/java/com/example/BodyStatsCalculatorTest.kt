package com.example

import com.example.core.database.BodyMeasurementEntity
import com.example.core.utils.BodyStatsCalculator
import com.example.core.utils.BodyTrendType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class BodyStatsCalculatorTest {

    @Test
    fun buildUiState_detectsLeanGain_andComputesDeltas() {
        val measurements = listOf(
            BodyMeasurementEntity(
                id = 2L,
                recordedAtMillis = 2000L,
                dateIso = "2026-12-10",
                weightKg = 82.0,
                bodyFatPercent = 12.5,
                heightCm = 180.0,
                waistCm = 82.0,
            ),
            BodyMeasurementEntity(
                id = 1L,
                recordedAtMillis = 1000L,
                dateIso = "2026-12-01",
                weightKg = 80.0,
                bodyFatPercent = 13.5,
                heightCm = 180.0,
                waistCm = 84.0,
            ),
        )

        val state = BodyStatsCalculator.buildUiState(
            measurements = measurements,
            fallbackWeightKg = 79.5,
            fallbackFatPercent = 13.2,
        )

        assertEquals(BodyTrendType.LEAN_GAIN, state.trendType)
        assertEquals(2.0, state.weightDeltaPrev!!, 0.01)
        assertEquals(-1.0, state.fatDeltaPrev!!, 0.01)
        assertEquals(-2.0, state.waistDeltaPrev!!, 0.01)
        assertNotNull(state.bmi)
        assertEquals("زيادة", BodyStatsCalculator.formatSignedDelta(2.0, "كجم").contains("+2").let { if (it) "زيادة" else "خطأ" })
    }

    @Test
    fun buildUiState_detectsCutting_whenWeightAndFatDecrease() {
        val measurements = listOf(
            BodyMeasurementEntity(
                id = 2L,
                recordedAtMillis = 2000L,
                dateIso = "2026-12-10",
                weightKg = 76.0,
                bodyFatPercent = 11.0,
            ),
            BodyMeasurementEntity(
                id = 1L,
                recordedAtMillis = 1000L,
                dateIso = "2026-12-01",
                weightKg = 78.5,
                bodyFatPercent = 13.0,
            ),
        )

        val state = BodyStatsCalculator.buildUiState(
            measurements = measurements,
            fallbackWeightKg = 79.5,
            fallbackFatPercent = 13.2,
        )

        assertEquals(BodyTrendType.CUTTING, state.trendType)
        assertEquals(-2.5, state.weightDeltaPrev!!, 0.01)
        assertEquals(-2.0, state.fatDeltaPrev!!, 0.01)
    }
}
