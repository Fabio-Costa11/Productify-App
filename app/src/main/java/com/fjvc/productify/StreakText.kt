package com.fjvc.productify

import android.content.Context

/** "5 dias" para hábitos diários, "3 semanas" para semanais: a unidade em que [Habit.getCurrentStreak] conta. */
fun Context.streakText(habit: Habit, count: Int): String {
    val plural = when (habit.frequency) {
        HabitFrequency.DAILY -> R.plurals.habit_streak_days
        HabitFrequency.WEEKLY -> R.plurals.habit_streak_weeks
    }
    return resources.getQuantityString(plural, count, count)
}
