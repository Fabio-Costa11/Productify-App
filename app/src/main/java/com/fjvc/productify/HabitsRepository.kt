package com.fjvc.productify

import androidx.lifecycle.LiveData
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HabitsRepository @Inject constructor(private val habitDao: HabitDao) {

    val habits: LiveData<List<Habit>> = habitDao.getAllHabits()

    suspend fun addHabit(habit: Habit) {
        if (habit.name.isNotBlank()) {
            habitDao.insert(habit)
        }
    }

    suspend fun updateHabit(habit: Habit) {
        habitDao.update(habit)
    }

    suspend fun deleteHabit(habit: Habit) {
        habitDao.delete(habit)
    }

    suspend fun performCheckIn(habitId: String): Boolean {
        val habit = habitDao.getHabitById(habitId) ?: return false
        if (habit.type == HabitType.YES_NO && habit.currentPeriodProgress() == 0) {
            val updatedHabit = habit.copy(checkIns = habit.checkIns + System.currentTimeMillis())
            habitDao.update(updatedHabit)
            return true
        }
        return false
    }

    suspend fun incrementProgress(habitId: String) {
        val habit = habitDao.getHabitById(habitId) ?: return
        if (habit.type == HabitType.QUANTITATIVE) {
            val updatedHabit = habit.copy(checkIns = habit.checkIns + System.currentTimeMillis())
            habitDao.update(updatedHabit)
        }
    }

    suspend fun decrementProgress(habitId: String) {
        val habit = habitDao.getHabitById(habitId) ?: return
        if (habit.type == HabitType.QUANTITATIVE) {
            // Tira o registo mais recente do período atual (hoje nos diários, esta semana nos semanais),
            // o mesmo período cujo progresso o cartão mostra.
            val now = System.currentTimeMillis()
            val currentPeriod = habit.periodIndex(now)
            val periodCheckIns = habit.checkIns.filter { habit.periodIndex(it) == currentPeriod }
            if (periodCheckIns.isNotEmpty()) {
                val checkInToRemove = periodCheckIns.max()
                val updatedCheckIns = habit.checkIns.toMutableList()
                updatedCheckIns.remove(checkInToRemove)
                val updatedHabit = habit.copy(checkIns = updatedCheckIns)
                habitDao.update(updatedHabit)
            }
        }
    }
}