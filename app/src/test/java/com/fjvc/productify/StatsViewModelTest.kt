package com.fjvc.productify

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Observer
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

/**
 * Tests for StatsViewModel with fake DAOs: it waits for both lists and recalculates when either changes.
 * The calculations themselves are covered by StatsCalculatorTest.
 */
class StatsViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private class FakeCompletedTaskDao : CompletedTaskDao {
        val live = MutableLiveData<List<CompletedTask>>()
        override suspend fun insert(completedTask: CompletedTask) = Unit
        override suspend fun delete(completedTask: CompletedTask) = Unit
        override suspend fun clearHistory() = Unit
        override suspend fun deleteTask(task: Task) = Unit
        override fun getAllCompletedTasks(): LiveData<List<CompletedTask>> = live
    }

    private class FakeHabitDao : HabitDao {
        val live = MutableLiveData<List<Habit>>()
        override suspend fun insert(habit: Habit) = Unit
        override suspend fun update(habit: Habit) = Unit
        override suspend fun delete(habit: Habit) = Unit
        override fun getAllHabits(): LiveData<List<Habit>> = live
        override suspend fun getHabitById(habitId: String): Habit? = null
    }

    private val taskDao = FakeCompletedTaskDao()
    private val habitDao = FakeHabitDao()
    private val viewModel = StatsViewModel(taskDao, HabitsRepository(habitDao))

    private val emitted = mutableListOf<StatsSnapshot>()
    private val observer = Observer<StatsSnapshot> { emitted += it }

    @Test
    fun waitsForBothLists_thenRecalculatesOnEachChange() {
        viewModel.stats.observeForever(observer)
        try {
            taskDao.live.value = listOf(CompletedTask(title = "a"))
            assertThat(emitted).isEmpty()

            habitDao.live.value = emptyList()
            assertThat(emitted).hasSize(1)
            assertThat(emitted.last().tasksCompletedToday).isEqualTo(1)
            assertThat(emitted.last().habitsTotal).isEqualTo(0)

            val now = System.currentTimeMillis()
            habitDao.live.value = listOf(Habit(name = "Ler", checkIns = listOf(now)), Habit(name = "Correr"))
            assertThat(emitted.last().habitsDoneToday).isEqualTo(1)
            assertThat(emitted.last().habitsTotal).isEqualTo(2)

            viewModel.refresh()
            assertThat(emitted).hasSize(3)
        } finally {
            viewModel.stats.removeObserver(observer)
        }
    }
}
