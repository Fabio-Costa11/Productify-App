package com.fjvc.productify

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Observer
import com.google.common.collect.Range
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.util.TimeZone

/**
 * Tests for TaskViewModel with in-memory fake DAOs and a TaskReminders that talks to a fake
 * AlarmManager (fixed Lisbon time zone):
 * - the task list combines tasks and categories, then filters and sorts them;
 * - adding, editing and completing a task saves the right data and schedules or cancels the right alarm.
 */
class TaskViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    // ---------- Fakes ----------

    /** Behaves like Room for what the ViewModel uses: the observable list changes after every write. */
    private class FakeTaskDao(initial: List<Task> = emptyList()) : TaskDao {
        private val stored = LinkedHashMap<String, Task>().apply { initial.forEach { put(it.id, it) } }
        private val live = MutableLiveData(stored.values.toList())

        val tasks: List<Task> get() = stored.values.toList()

        private fun publish() {
            live.value = stored.values.toList()
        }

        override suspend fun insert(task: Task) {
            stored[task.id] = task
            publish()
        }

        override suspend fun update(task: Task): Int {
            if (task.id !in stored) return 0
            stored[task.id] = task
            publish()
            return 1
        }

        override suspend fun delete(task: Task) {
            stored.remove(task.id)
            publish()
        }

        override fun getAllTasks(): LiveData<List<Task>> = live

        override fun getTaskById(taskId: String): LiveData<Task> =
            MutableLiveData<Task>().apply { stored[taskId]?.let { value = it } }

        override suspend fun getTasksWithReminder(): List<Task> =
            stored.values.filter { it.hasReminder && it.dueDate != null }

        override suspend fun getPendingTasks(): List<Task> = stored.values.toList()

        override suspend fun findTaskById(taskId: String): Task? = stored[taskId]

        override fun observeAllTasks(): Flow<List<Task>> = flowOf(stored.values.toList())
    }

    /** [initial] null means the list has not loaded yet, like a Room LiveData before its first query. */
    private class FakeCategoryDao(initial: List<Category>?) : CategoryDao {
        private val stored = initial.orEmpty().toMutableList()
        private val live = MutableLiveData<List<Category>>().apply { initial?.let { value = it } }

        private fun publish() {
            live.value = stored.toList()
        }

        override suspend fun insert(category: Category) {
            stored += category
            publish()
        }

        override suspend fun update(category: Category) {
            stored.replaceAll { if (it.id == category.id) category else it }
            publish()
        }

        override suspend fun delete(category: Category) {
            stored.removeAll { it.id == category.id }
            publish()
        }

        override fun getAllCategories(): LiveData<List<Category>> = live
    }

    /** Shares the task list with [taskDao], like the real tables: completing a task removes it from there. */
    private class FakeCompletedTaskDao(private val taskDao: FakeTaskDao) : CompletedTaskDao {
        val completed = mutableListOf<CompletedTask>()

        override suspend fun insert(completedTask: CompletedTask) {
            completed.removeAll { it.id == completedTask.id }
            completed += completedTask
        }

        override suspend fun delete(completedTask: CompletedTask) {
            completed.removeAll { it.id == completedTask.id }
        }

        override suspend fun clearHistory() {
            completed.clear()
        }

        override fun getAllCompletedTasks(): LiveData<List<CompletedTask>> = MutableLiveData(completed.toList())

        override suspend fun deleteTask(task: Task) {
            taskDao.delete(task)
        }
    }

    private data class Scheduled(val requestCode: Int, val title: String, val content: String, val time: Long)
    private data class Cancelled(val requestCode: Int)

    /** Records the calls instead of talking to the AlarmManager. */
    private class FakeAlarms : ReminderAlarms {
        val events = mutableListOf<Any>()

        override fun scheduleNotification(taskId: Int, title: String, content: String, timeInMillis: Long) {
            events += Scheduled(taskId, title, content, timeInMillis)
        }

        override fun cancelNotification(taskId: Int) {
            events += Cancelled(taskId)
        }
    }

    // ---------- Data ----------

    private val work = Category(id = "c1", name = "Trabalho")
    private val home = Category(id = "c2", name = "Casa")

    private val reportHigh = Task(
        id = "t1", title = "Relatório", priority = Priority.HIGH, categoryId = work.id,
        creationDate = 1_000, dueDate = millis("2026-03-20T12:00:00Z")
    )
    private val shoppingLow = Task(
        id = "t2", title = "Compras", priority = Priority.LOW, categoryId = home.id,
        creationDate = 3_000, dueDate = millis("2026-03-16T12:00:00Z")
    )
    private val emailMedium = Task(
        id = "t3", title = "Emails", priority = Priority.MEDIUM, categoryId = null,
        creationDate = 2_000, dueDate = null
    )
    private val meetingHigh = Task(
        id = "t4", title = "Reunião", priority = Priority.HIGH, categoryId = work.id,
        creationDate = 4_000, dueDate = millis("2026-03-18T12:00:00Z")
    )

    private lateinit var taskDao: FakeTaskDao
    private lateinit var categoryDao: FakeCategoryDao
    private lateinit var completedTaskDao: FakeCompletedTaskDao
    private lateinit var alarms: FakeAlarms

    @Before
    fun setUp() {
        taskDao = FakeTaskDao(listOf(reportHigh, shoppingLow, emailMedium, meetingHigh))
        categoryDao = FakeCategoryDao(listOf(work, home))
        completedTaskDao = FakeCompletedTaskDao(taskDao)
        alarms = FakeAlarms()
    }

    /** Creates the ViewModel and observes the list, as TasksFragment does (the MediatorLiveData only works while observed). */
    private fun createViewModel(): TaskViewModel {
        val reminders = TaskReminders(alarms, reminderTitle = { "Lembrete" }, timeZone = { LISBON })
        return TaskViewModel(taskDao, categoryDao, completedTaskDao, reminders)
            .also { it.filteredTasksWithCategory.observeForever(Observer { }) }
    }

    private fun TaskViewModel.shownIds(): List<String> = filteredTasksWithCategory.value!!.map { it.task.id }

    // ---------- Task list: combine, filter and sort ----------

    @Test
    fun newViewModel_hasNoFilterAndSortsByPriority() {
        val viewModel = createViewModel()

        assertThat(viewModel.currentFilter.value).isNull()
        assertThat(viewModel.currentSortOrder.value).isEqualTo(SortOrder.BY_PRIORITY)
        // high first (newest first within the same priority), then medium, then low
        assertThat(viewModel.shownIds()).containsExactly("t4", "t1", "t3", "t2").inOrder()
    }

    @Test
    fun taskList_showsCategoryNameOrNullWithoutCategory() {
        val viewModel = createViewModel()

        val names = viewModel.filteredTasksWithCategory.value!!.associate { it.task.id to it.categoryName }

        assertThat(names).containsExactly("t1", "Trabalho", "t2", "Casa", "t3", null, "t4", "Trabalho")
    }

    @Test
    fun taskList_waitsUntilCategoriesHaveLoaded() {
        categoryDao = FakeCategoryDao(initial = null)
        val viewModel = createViewModel()

        assertThat(viewModel.filteredTasksWithCategory.value).isNull()

        runBlocking { categoryDao.insert(work) }

        assertThat(viewModel.shownIds()).containsExactly("t4", "t1", "t3", "t2").inOrder()
    }

    @Test
    fun setFilter_showsOnlyTasksWithThatPriority() {
        val viewModel = createViewModel()

        viewModel.setFilter(Priority.HIGH)

        assertThat(viewModel.currentFilter.value).isEqualTo(Priority.HIGH)
        assertThat(viewModel.shownIds()).containsExactly("t4", "t1").inOrder()
    }

    @Test
    fun setFilterNull_showsAllTasksAgain() {
        val viewModel = createViewModel()
        viewModel.setFilter(Priority.LOW)

        viewModel.setFilter(null)

        assertThat(viewModel.shownIds()).hasSize(4)
    }

    @Test
    fun setSortOrderByDueDate_putsNearestDueDateFirstAndNoDueDateLast() {
        val viewModel = createViewModel()

        viewModel.setSortOrder(SortOrder.BY_DUE_DATE)

        assertThat(viewModel.currentSortOrder.value).isEqualTo(SortOrder.BY_DUE_DATE)
        assertThat(viewModel.shownIds()).containsExactly("t2", "t4", "t1", "t3").inOrder()
    }

    @Test
    fun filterAndSortOrder_workTogether() {
        val viewModel = createViewModel()

        viewModel.setSortOrder(SortOrder.BY_CREATION_DATE)
        viewModel.setFilter(Priority.HIGH)

        assertThat(viewModel.shownIds()).containsExactly("t4", "t1").inOrder()
    }

    @Test
    fun deletedCategory_leavesTaskWithoutCategoryName() {
        val viewModel = createViewModel()

        runBlocking { categoryDao.delete(home) }

        val shopping = viewModel.filteredTasksWithCategory.value!!.single { it.task.id == "t2" }
        assertThat(shopping.categoryName).isNull()
    }

    // ---------- Add ----------

    @Test
    fun addTask_savesTaskWithGivenFieldsAndShowsIt() {
        taskDao = FakeTaskDao()
        val viewModel = createViewModel()
        val due = millis("2026-03-15T17:42:13.456Z")

        viewModel.addTask("Enviar fatura", Priority.HIGH, work.id, due, hasReminder = true)

        val saved = taskDao.tasks.single()
        assertThat(saved.title).isEqualTo("Enviar fatura")
        assertThat(saved.priority).isEqualTo(Priority.HIGH)
        assertThat(saved.categoryId).isEqualTo(work.id)
        assertThat(saved.dueDate).isEqualTo(due)
        assertThat(saved.hasReminder).isTrue()
        assertThat(viewModel.shownIds()).containsExactly(saved.id)
    }

    @Test
    fun addTask_withReminder_schedulesAlarmAtNineOnDueDate() {
        taskDao = FakeTaskDao()
        val viewModel = createViewModel()

        viewModel.addTask("Enviar fatura", Priority.HIGH, null, millis("2026-03-15T17:42:13.456Z"), hasReminder = true)

        val saved = taskDao.tasks.single()
        // 15 March is winter time in Lisbon (UTC+0): 09:00 local is 09:00 UTC
        assertThat(alarms.events).containsExactly(
            Scheduled(TaskReminders.requestCode(saved), "Lembrete", "Enviar fatura", millis("2026-03-15T09:00:00Z"))
        )
    }

    @Test
    fun addTask_withoutReminder_schedulesNothing() {
        val viewModel = createViewModel()

        viewModel.addTask("Ler", Priority.LOW, null, millis("2026-03-15T12:00:00Z"), hasReminder = false)

        assertThat(alarms.events).isEmpty()
    }

    @Test
    fun addTask_reminderWithoutDueDate_schedulesNothing() {
        val viewModel = createViewModel()

        viewModel.addTask("Ler", Priority.LOW, null, dueDate = null, hasReminder = true)

        assertThat(alarms.events).isEmpty()
    }

    // ---------- Edit ----------

    @Test
    fun updateTask_savesChangesAndUpdatesList() {
        val viewModel = createViewModel()
        val edited = shoppingLow.copy(title = "Compras da semana", priority = Priority.HIGH)

        viewModel.updateTask(edited)

        assertThat(taskDao.tasks.single { it.id == "t2" }).isEqualTo(edited)
        // now high priority: among the high ones it sits between t4 (newer) and t1 (older)
        assertThat(viewModel.shownIds()).containsExactly("t4", "t2", "t1", "t3").inOrder()
    }

    @Test
    fun updateTask_withReminder_cancelsOldAlarmThenSchedulesNewTime() {
        val viewModel = createViewModel()
        val edited = reportHigh.copy(hasReminder = true, dueDate = millis("2026-07-10T20:15:00Z"))

        viewModel.updateTask(edited)

        val code = TaskReminders.requestCode(reportHigh)
        // 10 July is summer time in Lisbon (UTC+1): 09:00 local is 08:00 UTC
        assertThat(alarms.events).containsExactly(
            Cancelled(code),
            Scheduled(code, "Lembrete", "Relatório", millis("2026-07-10T08:00:00Z"))
        ).inOrder()
    }

    @Test
    fun updateTask_reminderTurnedOff_onlyCancelsAlarm() {
        val viewModel = createViewModel()

        viewModel.updateTask(reportHigh.copy(hasReminder = false))

        assertThat(alarms.events).containsExactly(Cancelled(TaskReminders.requestCode(reportHigh)))
    }

    @Test
    fun updateTask_taskNoLongerExists_savesNothingAndLeavesAlarmsAlone() {
        val viewModel = createViewModel()
        val gone = Task(
            id = "gone", title = "Já concluída", priority = Priority.HIGH,
            dueDate = millis("2026-07-10T20:15:00Z"), hasReminder = true
        )

        viewModel.updateTask(gone)

        assertThat(taskDao.tasks.map { it.id }).doesNotContain("gone")
        assertThat(alarms.events).isEmpty()
    }

    // ---------- Complete ----------

    @Test
    fun completeTask_movesTaskToHistoryAndRemovesItFromList() {
        val viewModel = createViewModel()
        val before = System.currentTimeMillis()

        viewModel.completeTask(reportHigh)

        val after = System.currentTimeMillis()
        assertThat(taskDao.tasks.map { it.id }).doesNotContain("t1")
        assertThat(viewModel.shownIds()).doesNotContain("t1")
        val done = completedTaskDao.completed.single()
        assertThat(done.id).isEqualTo("t1")
        assertThat(done.title).isEqualTo("Relatório")
        assertThat(done.completionDate).isIn(Range.closed(before, after))
    }

    @Test
    fun completeTask_cancelsItsReminder() {
        val viewModel = createViewModel()

        viewModel.completeTask(reportHigh.copy(hasReminder = true))

        assertThat(alarms.events).containsExactly(Cancelled(TaskReminders.requestCode(reportHigh)))
    }

    @Test
    fun completeTask_leavesOtherTasksAndAlarmsAlone() {
        val viewModel = createViewModel()

        viewModel.completeTask(emailMedium)

        assertThat(viewModel.shownIds()).containsExactly("t4", "t1", "t2").inOrder()
        assertThat(alarms.events).containsExactly(Cancelled(TaskReminders.requestCode(emailMedium)))
    }

    private companion object {
        val LISBON: TimeZone = TimeZone.getTimeZone("Europe/Lisbon")

        fun millis(instant: String): Long = Instant.parse(instant).toEpochMilli()
    }
}
