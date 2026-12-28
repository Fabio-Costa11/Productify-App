package com.fjvc.productify

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Observer
import com.fjvc.productify.HistoryListItem.DateItem
import com.fjvc.productify.HistoryListItem.TaskItem
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Tests for HistoryViewModel with a fake CompletedTaskDao:
 * - groupedCompletedTasks: list on the History screen, with Today, Yesterday or date headers;
 * - tasksPerDay: values of the bar chart for the last 7 days (key = abbreviated weekday).
 *
 * The ViewModel uses the real clock; the tests fix the locale (pt-PT) and the time zone (Europe/Lisbon)
 * and build the dates from today.
 */
class HistoryViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    /** In-memory DAO that behaves like Room: the observable list comes sorted from newest to oldest. */
    private class FakeCompletedTaskDao(initial: List<CompletedTask> = emptyList()) : CompletedTaskDao {
        private val stored = initial.toMutableList()
        private val live = MutableLiveData<List<CompletedTask>>()
        val deleted = mutableListOf<CompletedTask>()
        var clearHistoryCalls = 0

        init {
            publish()
        }

        private fun publish() {
            live.value = stored.sortedByDescending { it.completionDate }
        }

        fun emit(tasks: List<CompletedTask>) {
            stored.clear()
            stored.addAll(tasks)
            publish()
        }

        override suspend fun insert(completedTask: CompletedTask) {
            stored.removeAll { it.id == completedTask.id }
            stored.add(completedTask)
            publish()
        }

        override suspend fun delete(completedTask: CompletedTask) {
            deleted += completedTask
            stored.removeAll { it.id == completedTask.id }
            publish()
        }

        override suspend fun clearHistory() {
            clearHistoryCalls++
            stored.clear()
            publish()
        }

        override fun getAllCompletedTasks(): LiveData<List<CompletedTask>> = live

        override suspend fun deleteTask(task: Task) = Unit
    }

    private lateinit var originalLocale: Locale
    private lateinit var originalTimeZone: TimeZone

    @Before
    fun fixLocaleAndTimeZone() {
        originalLocale = Locale.getDefault()
        originalTimeZone = TimeZone.getDefault()
        Locale.setDefault(Locale.forLanguageTag("pt-PT"))
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Lisbon"))
    }

    @After
    fun restoreLocaleAndTimeZone() {
        Locale.setDefault(originalLocale)
        TimeZone.setDefault(originalTimeZone)
    }

    // ---------- Helpers ----------

    /** Today (or [daysAgo] days ago) at the given hour; fixed hours avoid depending on when the test runs. */
    private fun daysAgoAt(daysAgo: Int, hour: Int): Long =
        Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysAgo)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun dateAt(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month, day, 12, 0, 0)
        }.timeInMillis

    private fun completed(id: String, at: Long) = CompletedTask(id = id, title = "Tarefa $id", completionDate = at)

    /** Chart label for [daysAgo] days ago, in the same format TaskHistoryActivity looks up in the map. */
    private fun weekdayLabel(daysAgo: Int): String =
        SimpleDateFormat("EEE", Locale.getDefault()).format(daysAgoAt(daysAgo, 12))

    /** Creates the ViewModel and observes the list, as TaskHistoryActivity does (without an observer, the MediatorLiveData does not compute). */
    private fun createViewModel(dao: FakeCompletedTaskDao): HistoryViewModel =
        HistoryViewModel(dao).also { it.groupedCompletedTasks.observeForever(Observer { }) }

    private fun HistoryViewModel.items(): List<HistoryListItem> = groupedCompletedTasks.value!!

    private fun HistoryViewModel.chart(): Map<String, Int> = tasksPerDay.value!!

    // ---------- List grouped by day ----------

    @Test
    fun emptyHistory_hasNoHeadersOrTasks() {
        val viewModel = createViewModel(FakeCompletedTaskDao())

        assertThat(viewModel.items()).isEmpty()
    }

    @Test
    fun todaysTasks_appearUnderTodayHeader() {
        val task = completed("a", daysAgoAt(0, 9))

        val viewModel = createViewModel(FakeCompletedTaskDao(listOf(task)))

        assertThat(viewModel.items()).containsExactly(DateItem(DayHeader.Today), TaskItem(task)).inOrder()
    }

    @Test
    fun yesterdaysTasks_appearUnderYesterdayHeader() {
        val task = completed("a", daysAgoAt(1, 23))

        val viewModel = createViewModel(FakeCompletedTaskDao(listOf(task)))

        assertThat(viewModel.items()).containsExactly(DateItem(DayHeader.Yesterday), TaskItem(task)).inOrder()
    }

    @Test
    fun olderTasks_haveSpelledOutDateAsHeader() {
        val task = completed("a", dateAt(2026, Calendar.MARCH, 15))

        val viewModel = createViewModel(FakeCompletedTaskDao(listOf(task)))

        assertThat(viewModel.items()).containsExactly(DateItem(DayHeader.Date("15 março 2026")), TaskItem(task)).inOrder()
    }

    @Test
    fun history_groupsByDayFromNewestToOldestTask() {
        val todayMorning = completed("hoje-manha", daysAgoAt(0, 9))
        val todayEvening = completed("hoje-noite", daysAgoAt(0, 18))
        val yesterday = completed("ontem", daysAgoAt(1, 12))
        val march = completed("marco", dateAt(2026, Calendar.MARCH, 15))
        val dao = FakeCompletedTaskDao(listOf(march, todayMorning, yesterday, todayEvening))

        val viewModel = createViewModel(dao)

        assertThat(viewModel.items()).containsExactly(
            DateItem(DayHeader.Today), TaskItem(todayEvening), TaskItem(todayMorning),
            DateItem(DayHeader.Yesterday), TaskItem(yesterday),
            DateItem(DayHeader.Date("15 março 2026")), TaskItem(march)
        ).inOrder()
    }

    @Test
    fun differentDaysWithSameDayOfMonth_haveDifferentHeaders() {
        val march = completed("marco", dateAt(2026, Calendar.MARCH, 15))
        val april = completed("abril", dateAt(2026, Calendar.APRIL, 15))

        val viewModel = createViewModel(FakeCompletedTaskDao(listOf(march, april)))

        assertThat(viewModel.items().filterIsInstance<DateItem>().map { it.header })
            .containsExactly(DayHeader.Date("15 abril 2026"), DayHeader.Date("15 março 2026")).inOrder()
    }

    // ---------- Chart: tasks per day (last 7 days) ----------

    @Test
    fun chartWithoutTasks_hasLast7DaysAtZero() {
        val viewModel = createViewModel(FakeCompletedTaskDao())

        val chart = viewModel.chart()

        assertThat(chart.keys).containsExactlyElementsIn((6 downTo 0).map { weekdayLabel(it) }).inOrder()
        assertThat(chart.values.toSet()).containsExactly(0)
    }

    @Test
    fun chart_countsTasksForEachOfLast7Days() {
        val dao = FakeCompletedTaskDao(
            listOf(
                completed("a", daysAgoAt(0, 9)),
                completed("b", daysAgoAt(0, 18)),
                completed("c", daysAgoAt(3, 12)),
                completed("d", daysAgoAt(6, 12))
            )
        )

        val chart = createViewModel(dao).chart()

        assertThat(chart[weekdayLabel(0)]).isEqualTo(2)
        assertThat(chart[weekdayLabel(3)]).isEqualTo(1)
        assertThat(chart[weekdayLabel(6)]).isEqualTo(1)
        assertThat(chart.values.sum()).isEqualTo(4)
    }

    @Test
    fun tasksOlderThan7Days_doNotCountInChart() {
        // 7 and 14 days ago were the same weekday as today, but outside the chart window
        val dao = FakeCompletedTaskDao(
            listOf(
                completed("hoje", daysAgoAt(0, 12)),
                completed("ha-7-dias", daysAgoAt(7, 12)),
                completed("ha-14-dias", daysAgoAt(14, 12))
            )
        )

        val chart = createViewModel(dao).chart()

        assertThat(chart[weekdayLabel(0)]).isEqualTo(1)
        assertThat(chart.values.sum()).isEqualTo(1)
    }

    // ---------- Actions and updates ----------

    @Test
    fun listAndChart_updateWhenDaoEmitsNewTasks() {
        val dao = FakeCompletedTaskDao()
        val viewModel = createViewModel(dao)
        assertThat(viewModel.items()).isEmpty()

        val task = completed("a", daysAgoAt(0, 10))
        dao.emit(listOf(task))

        assertThat(viewModel.items()).containsExactly(DateItem(DayHeader.Today), TaskItem(task)).inOrder()
        assertThat(viewModel.chart()[weekdayLabel(0)]).isEqualTo(1)
    }

    @Test
    fun deleteFromHistory_deletesThatTaskInDaoAndUpdatesList() = runTest {
        val keep = completed("fica", daysAgoAt(0, 9))
        val remove = completed("sai", daysAgoAt(0, 18))
        val dao = FakeCompletedTaskDao(listOf(keep, remove))
        val viewModel = createViewModel(dao)

        viewModel.deleteFromHistory(remove)

        assertThat(dao.deleted).containsExactly(remove)
        assertThat(viewModel.items()).containsExactly(DateItem(DayHeader.Today), TaskItem(keep)).inOrder()
    }

    @Test
    fun lastTaskOfDayDeleted_alsoRemovesHeader() = runTest {
        val today = completed("hoje", daysAgoAt(0, 9))
        val yesterday = completed("ontem", daysAgoAt(1, 9))
        val dao = FakeCompletedTaskDao(listOf(today, yesterday))
        val viewModel = createViewModel(dao)

        viewModel.deleteFromHistory(yesterday)

        assertThat(viewModel.items()).containsExactly(DateItem(DayHeader.Today), TaskItem(today)).inOrder()
    }

    @Test
    fun clearHistory_emptiesListAndResetsChartToZero() = runTest {
        val dao = FakeCompletedTaskDao(listOf(completed("a", daysAgoAt(0, 9)), completed("b", daysAgoAt(2, 9))))
        val viewModel = createViewModel(dao)

        viewModel.clearHistory()

        assertThat(dao.clearHistoryCalls).isEqualTo(1)
        assertThat(viewModel.items()).isEmpty()
        assertThat(viewModel.chart().values.toSet()).containsExactly(0)
    }
}
