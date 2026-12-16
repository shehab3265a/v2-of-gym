package com.example.core.utils

import androidx.compose.ui.graphics.Color

enum class WorkoutSetType(
    val storageKey: String,
    val shortCode: String?,
    val arabicShort: String,
    val toastLabel: String,
    val containerColor: Color,
    val borderColor: Color,
    val contentColor: Color,
) {
    NORMAL(
        storageKey = "normal",
        shortCode = null,
        arabicShort = "عادية",
        toastLabel = "مجموعة عادية (Normal)",
        containerColor = Color(0x33A855F7),
        borderColor = Color(0x66A855F7),
        contentColor = Color(0xFFC084FC),
    ),
    WARMUP(
        storageKey = "warmup",
        shortCode = "W",
        arabicShort = "إحماء",
        toastLabel = "إحماء (Warm-up)",
        containerColor = Color(0x33F59E0B),
        borderColor = Color(0x80FBBF24),
        contentColor = Color(0xFFFCD34D),
    ),
    FAILURE(
        storageKey = "failure",
        shortCode = "F",
        arabicShort = "فشل عضلي",
        toastLabel = "فشل عضلي (Failure)",
        containerColor = Color(0x33F43F5E),
        borderColor = Color(0x80FB7185),
        contentColor = Color(0xFFFDA4AF),
    ),
    DROPSET(
        storageKey = "dropset",
        shortCode = "D",
        arabicShort = "دروب سيت",
        toastLabel = "دروب سيت (Drop Set)",
        containerColor = Color(0x3306B6D4),
        borderColor = Color(0x8022D3EE),
        contentColor = Color(0xFF67E8F9),
    );

    fun next(): WorkoutSetType {
        val order = entries
        val idx = order.indexOf(this)
        return order[(idx + 1) % order.size]
    }

    companion object {
        fun fromStorageKey(key: String?): WorkoutSetType {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: NORMAL
        }
    }
}
