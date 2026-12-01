package com.fjvc.productify

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompletedTaskDaoTest : DatabaseTest() {

    private lateinit var completedTaskDao: CompletedTaskDao

    private val older = CompletedTask(id = "d1", title = "Pagar renda", completionDate = 1_767_225_600_000L)
    private val newer = CompletedTask(id = "d2", title = "Ligar ao médico", completionDate = 1_767_312_000_000L)
    private val newest = CompletedTask(id = "d3", title = "Enviar relatório", completionDate = 1_767_398_400_000L)

    @Before
    fun setUp() {
        completedTaskDao = db.completedTaskDao()
    }

    @Test
    fun insertedCompletedTask_isReadBackWithAllFields() = runTest {
        completedTaskDao.insert(older)

        assertThat(completedTaskDao.getAllCompletedTasks().getOrAwaitValue()).containsExactly(older)
    }

    @Test
    fun history_isOrderedFromNewestToOldest() = runTest {
        completedTaskDao.insert(newer)
        completedTaskDao.insert(older)
        completedTaskDao.insert(newest)

        val ids = completedTaskDao.getAllCompletedTasks().getOrAwaitValue().map { it.id }

        assertThat(ids).containsExactly("d3", "d2", "d1").inOrder()
    }

    @Test
    fun deleteTaskFromHistory_removesOnlyThatOne() = runTest {
        listOf(older, newer, newest).forEach { completedTaskDao.insert(it) }

        completedTaskDao.delete(newer)

        assertThat(completedTaskDao.getAllCompletedTasks().getOrAwaitValue()).containsExactly(newest, older).inOrder()
    }

    @Test
    fun clearHistory_deletesAllCompletedTasks() = runTest {
        listOf(older, newer, newest).forEach { completedTaskDao.insert(it) }

        completedTaskDao.clearHistory()

        assertThat(completedTaskDao.getAllCompletedTasks().getOrAwaitValue()).isEmpty()
    }

    @Test
    fun clearHistory_leavesToDoTasksUntouched() = runTest {
        val pending = Task(id = "t1", title = "Por fazer", priority = Priority.MEDIUM)
        db.taskDao().insert(pending)
        completedTaskDao.insert(older)

        completedTaskDao.clearHistory()

        assertThat(db.taskDao().getAllTasks().getOrAwaitValue()).containsExactly(pending)
    }

    @Test
    fun completeTaskAsInViewModel_movesItFromBoardToHistory() = runTest {
        // Same sequence as TaskViewModel.completeTask(): saves to history and deletes the task
        val task = Task(id = "t1", title = "Enviar fatura", priority = Priority.HIGH)
        db.taskDao().insert(task)

        completedTaskDao.insert(CompletedTask(id = task.id, title = task.title, completionDate = 1_767_398_400_000L))
        db.taskDao().delete(task)

        assertThat(db.taskDao().getAllTasks().getOrAwaitValue()).isEmpty()
        val history = completedTaskDao.getAllCompletedTasks().getOrAwaitValue()
        assertThat(history.map { it.id to it.title }).containsExactly("t1" to "Enviar fatura")
    }
}
