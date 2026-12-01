package com.fjvc.productify

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import java.util.Calendar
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
        val today = Calendar.getInstance().apply { timeInMillis = nowMillis }
        var currentDayOfYear = today.get(Calendar.YEAR) * 365 + today.get(Calendar.DAY_OF_YEAR)

        val yesterday = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayDayOfYear = yesterday.get(Calendar.YEAR) * 365 + yesterday.get(Calendar.DAY_OF_YEAR)

        if (completedDays.first() < yesterdayDayOfYear) {
            return 0 // Streak broken if the last completed day was before yesterday
        }

        for (day in completedDays) {
            if (day == currentDayOfYear || day == yesterdayDayOfYear) {
                streak++
                currentDayOfYear = day - 1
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
        var expectedDay = -1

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

    private fun getProgressByDay(): Map<Int, Int> {
        return checkIns.groupBy {
            val cal = Calendar.getInstance().apply { timeInMillis = it }
            cal.get(Calendar.YEAR) * 365 + cal.get(Calendar.DAY_OF_YEAR)
        }.mapValues { it.value.size }
    }
    
    private fun getCompletedDays(progressByDay: Map<Int, Int>): List<Int> {
        return progressByDay.filter { it.value >= goal }.keys.sortedDescending()
    }
}