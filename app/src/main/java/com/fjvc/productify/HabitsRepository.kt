package com.fjvc.productify

import androidx.lifecycle.LiveData
import java.util.Calendar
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
        if (habit.type == HabitType.YES_NO && countCheckInsToday(habit.checkIns) == 0) {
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
            val todayCheckIns = habit.checkIns.filter { isToday(it) }
            if (todayCheckIns.isNotEmpty()) {
                val checkInToRemove = todayCheckIns.maxOrNull()!!
                val updatedCheckIns = habit.checkIns.toMutableList()
                updatedCheckIns.remove(checkInToRemove)
                val updatedHabit = habit.copy(checkIns = updatedCheckIns)
                habitDao.update(updatedHabit)
            }
        }
    }

    private fun countCheckInsToday(checkIns: List<Long>): Int {
        return checkIns.count { isToday(it) }
    }

    private fun isToday(timestamp: Long): Boolean {
        val today = Calendar.getInstance()
        val checkInCal = Calendar.getInstance().apply { timeInMillis = timestamp }
        return isSameDay(today, checkInCal)
    }

    private fun isSameDay(cal1: Calendar, cal2: Calendar): Boolean {
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
                cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
    }
}