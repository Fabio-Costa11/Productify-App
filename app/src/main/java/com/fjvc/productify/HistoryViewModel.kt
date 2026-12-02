package com.fjvc.productify

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject

sealed class HistoryListItem {
    data class DateItem(val header: DayHeader) : HistoryListItem()
    data class TaskItem(val completedTask: CompletedTask) : HistoryListItem()
}

/** Cabeçalho de um dia no histórico; o texto de Today/Yesterday é escolhido pelo HistoryAdapter na língua do telemóvel. */
sealed class DayHeader {
    data object Today : DayHeader()
    data object Yesterday : DayHeader()
    data class Date(val text: String) : DayHeader()
}

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val completedTaskDao: CompletedTaskDao
) : ViewModel() {

    private val _completedTasks = completedTaskDao.getAllCompletedTasks()
    private val _groupedCompletedTasks = MediatorLiveData<List<HistoryListItem>>()
    val groupedCompletedTasks: LiveData<List<HistoryListItem>> get() = _groupedCompletedTasks

    private val _tasksPerDay = MediatorLiveData<Map<String, Int>>()
    val tasksPerDay: LiveData<Map<String, Int>> get() = _tasksPerDay

    init {
        _groupedCompletedTasks.addSource(_completedTasks) { tasks ->
            _groupedCompletedTasks.value = groupTasksByDate(tasks)
            _tasksPerDay.value = calculateTasksPerDay(tasks)
        }
    }

    fun deleteFromHistory(completedTask: CompletedTask) {
        viewModelScope.launch {
            completedTaskDao.delete(completedTask)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            completedTaskDao.clearHistory()
        }
    }

    private fun groupTasksByDate(tasks: List<CompletedTask>): List<HistoryListItem> {
        if (tasks.isEmpty()) {
            return emptyList()
        }

        val groupedItems = mutableListOf<HistoryListItem>()
        val groupedByDate = tasks.sortedByDescending { it.completionDate }
            .groupBy { dayHeader(it.completionDate) }

        groupedByDate.forEach { (header, taskItems) ->
            groupedItems.add(HistoryListItem.DateItem(header))
            groupedItems.addAll(taskItems.map { HistoryListItem.TaskItem(it) })
        }
        return groupedItems
    }

    private fun calculateTasksPerDay(tasks: List<CompletedTask>): Map<String, Int> {
        val dailyCounts = mutableMapOf<String, Int>()
        val calendar = Calendar.getInstance()

        for (i in 6 downTo 0) {
            val day = (calendar.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -i) }
            dailyCounts[SimpleDateFormat("EEE", Locale.getDefault()).format(day.time)] = 0
        }

        // Só contam as tarefas dos últimos 7 dias; sem isto, tarefas de semanas anteriores
        // somavam-se à barra do mesmo dia da semana.
        val today = dayIndex(calendar.timeInMillis)
        val lastSevenDays = (today - 6)..today

        tasks.forEach { task ->
            if (dayIndex(task.completionDate) !in lastSevenDays) return@forEach
            val taskDay = Calendar.getInstance().apply { timeInMillis = task.completionDate }
            val dayKey = SimpleDateFormat("EEE", Locale.getDefault()).format(taskDay.time)
            dailyCounts[dayKey] = (dailyCounts[dayKey] ?: 0) + 1
        }

        return dailyCounts
    }

    private fun dayHeader(timestamp: Long): DayHeader {
        val today = Calendar.getInstance()
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val taskDate = Calendar.getInstance().apply { timeInMillis = timestamp }

        return when {
            isSameDay(today, taskDate) -> DayHeader.Today
            isSameDay(yesterday, taskDate) -> DayHeader.Yesterday
            else -> DayHeader.Date(SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(timestamp))
        }
    }

    private fun isSameDay(cal1: Calendar, cal2: Calendar): Boolean {
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
                cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
    }
}