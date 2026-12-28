package com.fjvc.productify

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaskDaoTest : DatabaseTest() {

    private lateinit var taskDao: TaskDao

    private val report = Task(
        id = "t1", title = "Relatório", priority = Priority.HIGH,
        creationDate = 1_767_225_600_000L, dueDate = 1_767_830_400_000L
    )
    private val shopping = Task(id = "t2", title = "Compras", priority = Priority.LOW, creationDate = 1_767_312_000_000L)

    @Before
    fun setUp() {
        taskDao = db.taskDao()
    }

    @Test
    fun newDatabase_hasNoTasks() {
        assertThat(taskDao.getAllTasks().getOrAwaitValue()).isEmpty()
    }

    @Test
    fun insertedTasks_areAllReadBack() = runTest {
        taskDao.insert(report)
        taskDao.insert(shopping)

        assertThat(taskDao.getAllTasks().getOrAwaitValue()).containsExactly(report, shopping)
    }

    @Test
    fun readTaskById_returnsAllFields() = runTest {
        taskDao.insert(report)
        taskDao.insert(shopping)

        val read = taskDao.getTaskById("t1").getOrAwaitValue()

        // data class: compares id, title, priority (via Converters), category, creation date and due date
        assertThat(read).isEqualTo(report)
    }

    @Test
    fun taskWithoutDueDateOrCategory_storesNulls() = runTest {
        taskDao.insert(shopping)

        val read = taskDao.getTaskById("t2").getOrAwaitValue()

        assertThat(read.dueDate).isNull()
        assertThat(read.categoryId).isNull()
    }

    @Test
    fun nonexistentTaskById_emitsNull() {
        // The Kotlin type is LiveData<Task>, but Room emits null; EditTaskActivity already handles that case.
        val read: Task? = taskDao.getTaskById("nao-existe").getOrAwaitValue()

        assertThat(read).isNull()
    }

    @Test
    fun updateTask_changesFields() = runTest {
        taskDao.insert(report)
        val edited = report.copy(title = "Relatório final", priority = Priority.MEDIUM, dueDate = null)

        val changed = taskDao.update(edited)

        assertThat(changed).isEqualTo(1)
        assertThat(taskDao.getTaskById("t1").getOrAwaitValue()).isEqualTo(edited)
        assertThat(taskDao.getAllTasks().getOrAwaitValue()).hasSize(1)
    }

    @Test
    fun updateNonexistentTask_doesNotCreateIt() = runTest {
        val changed = taskDao.update(report)

        assertThat(changed).isEqualTo(0)
        assertThat(taskDao.getAllTasks().getOrAwaitValue()).isEmpty()
    }

    @Test
    fun deleteTask_removesOnlyThatOne() = runTest {
        taskDao.insert(report)
        taskDao.insert(shopping)

        taskDao.delete(report)

        assertThat(taskDao.getAllTasks().getOrAwaitValue()).containsExactly(shopping)
    }

    @Test
    fun insertWithSameId_replacesTask() = runTest {
        taskDao.insert(report)

        taskDao.insert(report.copy(title = "Substituída"))

        val all = taskDao.getAllTasks().getOrAwaitValue()
        assertThat(all).hasSize(1)
        assertThat(all.single().title).isEqualTo("Substituída")
    }

    @Test
    fun observedTaskList_updatesAfterInsert() = runTest {
        val liveTasks = taskDao.getAllTasks()
        assertThat(liveTasks.getOrAwaitValue()).isEmpty()

        taskDao.insert(report)

        assertThat(liveTasks.awaitValue { it.isNotEmpty() }).containsExactly(report)
    }

    @Test
    fun allPriorities_roundTripThroughDatabase() = runTest {
        Priority.entries.forEachIndexed { i, priority ->
            taskDao.insert(Task(id = "p$i", title = priority.name, priority = priority))
        }

        val read = taskDao.getAllTasks().getOrAwaitValue().associate { it.title to it.priority }

        assertThat(read).containsExactly("HIGH", Priority.HIGH, "MEDIUM", Priority.MEDIUM, "LOW", Priority.LOW)
    }

    @Test
    fun reminderFlag_roundTripsThroughDatabase() = runTest {
        taskDao.insert(report.copy(hasReminder = true))
        taskDao.insert(shopping)

        val read = taskDao.getAllTasks().getOrAwaitValue().associate { it.id to it.hasReminder }

        assertThat(read).containsExactly("t1", true, "t2", false)
    }

    @Test
    fun tasksWithReminder_onlyIncludesTasksWithReminderAndDueDate() = runTest {
        taskDao.insert(report.copy(hasReminder = true))                        // reminder and due date
        taskDao.insert(shopping.copy(hasReminder = true))                      // reminder but no due date
        taskDao.insert(report.copy(id = "t3", hasReminder = false))            // due date but no reminder

        assertThat(taskDao.getTasksWithReminder()).containsExactly(report.copy(hasReminder = true))
    }

    @Test
    fun pendingTasks_leaveOutTasksAlreadyInTheHistory() = runTest {
        taskDao.insert(report)
        taskDao.insert(shopping)
        db.completedTaskDao().insert(CompletedTask(id = shopping.id, title = shopping.title))

        assertThat(taskDao.getPendingTasks()).containsExactly(report)
    }

    @Test
    fun findTaskById_returnsTheTaskOrNull() = runTest {
        taskDao.insert(report)

        assertThat(taskDao.findTaskById("t1")).isEqualTo(report)
        assertThat(taskDao.findTaskById("nao-existe")).isNull()
    }

    @Test
    fun observeAllTasks_emitsTheCurrentList() = runTest {
        taskDao.insert(report)

        assertThat(taskDao.observeAllTasks().first()).containsExactly(report)
    }
}
