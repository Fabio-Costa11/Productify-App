package com.fjvc.productify

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HabitViewModel @Inject constructor(
    private val habitsRepository: HabitsRepository
) : ViewModel() {

    val habits: LiveData<List<Habit>> = habitsRepository.habits

    private val _checkInResult = MutableLiveData<Event<Boolean>>()
    val checkInResult: LiveData<Event<Boolean>> get() = _checkInResult

    fun addHabit(habit: Habit) {
        viewModelScope.launch {
            habitsRepository.addHabit(habit)
        }
    }

    fun updateHabit(habit: Habit) {
        viewModelScope.launch {
            habitsRepository.updateHabit(habit)
        }
    }

    fun deleteHabit(habit: Habit) {
        viewModelScope.launch {
            habitsRepository.deleteHabit(habit)
        }
    }

    fun performCheckIn(habitId: String) {
        viewModelScope.launch {
            val success = habitsRepository.performCheckIn(habitId)
            _checkInResult.postValue(Event(success))
        }
    }

    fun incrementHabitProgress(habitId: String) {
        viewModelScope.launch {
            habitsRepository.incrementProgress(habitId)
        }
    }

    fun decrementHabitProgress(habitId: String) {
        viewModelScope.launch {
            habitsRepository.decrementProgress(habitId)
        }
    }
}