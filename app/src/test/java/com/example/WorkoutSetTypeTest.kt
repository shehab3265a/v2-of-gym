package com.example

import com.example.core.utils.WorkoutSetType
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutSetTypeTest {
    @Test
    fun cycleOrderMatchesExpectedSequence() {
        val first = WorkoutSetType.NORMAL
        val second = first.next()
        val third = second.next()
        val fourth = third.next()
        val backToFirst = fourth.next()

        assertEquals(WorkoutSetType.WARMUP, second)
        assertEquals(WorkoutSetType.FAILURE, third)
        assertEquals(WorkoutSetType.DROPSET, fourth)
        assertEquals(WorkoutSetType.NORMAL, backToFirst)
    }

    @Test
    fun fromStorageKeyFallsBackToNormalForUnknownOrNull() {
        assertEquals(WorkoutSetType.WARMUP, WorkoutSetType.fromStorageKey("warmup"))
        assertEquals(WorkoutSetType.FAILURE, WorkoutSetType.fromStorageKey("FAILURE"))
        assertEquals(WorkoutSetType.DROPSET, WorkoutSetType.fromStorageKey("dropset"))
        assertEquals(WorkoutSetType.NORMAL, WorkoutSetType.fromStorageKey(null))
        assertEquals(WorkoutSetType.NORMAL, WorkoutSetType.fromStorageKey("unknown"))
    }
}
