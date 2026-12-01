package com.fjvc.productify

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

enum class HabitType {
    YES_NO,
    QUANTITATIVE
}

enum class HabitFrequency {
    DAILY,
    WEEKLY
}

@Entity(tableName = "habits")
@TypeConverters(Converters::class)
data class Habit(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val checkIns: List<Long> = emptyList(),
    val type: HabitType = HabitType.YES_NO,
    val frequency: HabitFrequency = HabitFrequency.DAILY,
    val goal: Int = 1
) {
    // nowMillis existe para os testes poderem fixar o dia de "hoje"; a app usa o valor por omissão.
    fun getCurrentStreak(nowMillis: Long = System.currentTimeMillis()): Int {
        if (checkIns.isEmpty()) return 0

        val progressByDay = getProgressByDay()
        val completedDays = getCompletedDays(progressByDay)
        if (completedDays.isEmpty()) return 0

        var streak = 0
        var currentDay = dayIndex(nowMillis)
        val yesterday = currentDay - 1

        if (completedDays.first() < yesterday) {
            return 0 // Streak broken if the last completed day was before yesterday
        }

        for (day in completedDays) {
            if (day == currentDay || day == yesterday) {
                streak++
                currentDay = day - 1
            } else {
                break
            }
        }
        return streak
    }

    fun getBestStreak(): Int {
        if (checkIns.isEmpty()) return 0

        val progressByDay = getProgressByDay()
        val completedDays = getCompletedDays(progressByDay)
        if (completedDays.isEmpty()) return 0

        var bestStreak = 0
        var currentStreak = 0
        var expectedDay = -1L

        for (day in completedDays) {
            if (currentStreak == 0) {
                currentStreak = 1
            } else if (day == expectedDay) {
                currentStreak++
            } else {
                bestStreak = maxOf(bestStreak, currentStreak)
                currentStreak = 1
            }
            expectedDay = day - 1
        }
        return maxOf(bestStreak, currentStreak)
    }

    private fun getProgressByDay(): Map<Long, Int> {
        return checkIns.groupBy { dayIndex(it) }.mapValues { it.value.size }
    }
    
    private fun getCompletedDays(progressByDay: Map<Long, Int>): List<Long> {
        return progressByDay.filter { it.value >= goal }.keys.sortedDescending()
    }
}

/**
 * Número do dia (dias desde 1970-01-01) no fuso horário do telemóvel.
 * Dias seguidos diferem sempre em 1, também na viragem de um ano bissexto,
 * ao contrário da fórmula antiga ano * 365 + dia do ano (31/12/2024 e 01/01/2025 davam o mesmo número).
 */
internal fun dayIndex(timestamp: Long): Long =
    Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()