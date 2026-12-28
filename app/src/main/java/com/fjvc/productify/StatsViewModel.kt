package com.fjvc.productify

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Junta as tarefas concluídas e os hábitos e recalcula as estatísticas sempre que um dos dois muda. */
@HiltViewModel
class StatsViewModel @Inject constructor(
    completedTaskDao: CompletedTaskDao,
    habitsRepository: HabitsRepository
) : ViewModel() {

    private val calculator = StatsCalculator()
    private val completedTasks = completedTaskDao.getAllCompletedTasks()
    private val habits = habitsRepository.habits

    private val _stats = MediatorLiveData<StatsSnapshot>()
    val stats: LiveData<StatsSnapshot> get() = _stats

    init {
        _stats.addSource(completedTasks) { recalculate() }
        _stats.addSource(habits) { recalculate() }
    }

    /** Volta a calcular com a hora atual (por exemplo, ao regressar ao ecrã depois da meia-noite). */
    fun refresh() = recalculate()

    private fun recalculate() {
        // Espera pelas duas listas, para não mostrar por instantes um ecrã vazio.
        val tasks = completedTasks.value ?: return
        val habitList = habits.value ?: return
        _stats.value = calculator.snapshot(tasks, habitList, System.currentTimeMillis())
    }
}
