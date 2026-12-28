package com.fjvc.productify.widget

import com.fjvc.productify.Priority
import com.fjvc.productify.Task
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Tests for TodayTasksSelector: what the "Today" home screen widget shows and in which order (Lisbon time). */
class TodayTasksSelectorTest {

    private val lisbon = ZoneId.of("Europe/Lisbon")

    private fun at(text: String, zone: ZoneId = lisbon): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private val now = at("2026-03-10T15:00:00")

    private fun task(
        id: String,
        priority: Priority = Priority.MEDIUM,
        due: String? = null,
        created: Long = 0L
    ) = Task(id = id, title = id, priority = priority, creationDate = created, dueDate = due?.let { at(it) })

    private fun TodaySelection.ids() = items.map { it.task.id }

    @Test
    fun todayAndOverdueTasksComeFirst_thenTasksWithoutDueDate_futureTasksAreLeftOut() {
        val tasks = listOf(
            task("no-date"),
            task("tomorrow", due = "2026-03-11T09:00:00"),
            task("today", due = "2026-03-10T09:00:00"),
            task("overdue", due = "2026-03-02T09:00:00")
        )

        val selection = TodayTasksSelector.select(tasks, now, lisbon)

        assertThat(selection.ids()).containsExactly("overdue", "today", "no-date").inOrder()
        assertThat(selection.items.map { it.status })
            .containsExactly(DueStatus.OVERDUE, DueStatus.TODAY, DueStatus.NO_DUE_DATE).inOrder()
        assertThat(selection.totalCount).isEqualTo(3)
    }

    @Test
    fun taskDueLaterToday_isTodayNotOverdue() {
        val selection = TodayTasksSelector.select(listOf(task("tonight", due = "2026-03-10T23:30:00")), now, lisbon)

        assertThat(selection.items.single().status).isEqualTo(DueStatus.TODAY)
    }

    @Test
    fun withinEachGroup_higherPriorityComesFirst() {
        val tasks = listOf(
            task("low-today", Priority.LOW, due = "2026-03-10T08:00:00"),
            task("high-overdue", Priority.HIGH, due = "2026-03-09T08:00:00"),
            task("medium-today", Priority.MEDIUM, due = "2026-03-10T08:00:00"),
            task("high-no-date", Priority.HIGH),
            task("low-no-date", Priority.LOW),
            task("medium-no-date", Priority.MEDIUM)
        )

        val selection = TodayTasksSelector.select(tasks, now, lisbon)

        assertThat(selection.ids()).containsExactly(
            "high-overdue", "medium-today", "low-today",
            "high-no-date", "medium-no-date", "low-no-date"
        ).inOrder()
    }

    @Test
    fun samePriority_olderDueDateFirst_thenNewestCreated() {
        val tasks = listOf(
            task("today-old", due = "2026-03-10T08:00:00", created = 1),
            task("today-new", due = "2026-03-10T08:00:00", created = 2),
            task("overdue", due = "2026-03-01T08:00:00", created = 3),
            task("no-date-old", created = 1),
            task("no-date-new", created = 2)
        )

        val selection = TodayTasksSelector.select(tasks, now, lisbon)

        assertThat(selection.ids())
            .containsExactly("overdue", "today-new", "today-old", "no-date-new", "no-date-old").inOrder()
    }

    @Test
    fun completedTasksAreLeftOut() {
        val tasks = listOf(task("done", due = "2026-03-10T08:00:00"), task("pending", due = "2026-03-10T08:00:00"))

        val selection = TodayTasksSelector.select(tasks, now, lisbon, completedIds = setOf("done"))

        assertThat(selection.ids()).containsExactly("pending")
        assertThat(selection.totalCount).isEqualTo(1)
    }

    @Test
    fun atMostTenItems_butTheCountIncludesAll() {
        val tasks = (1..15).map { task("t$it", created = it.toLong()) }

        val selection = TodayTasksSelector.select(tasks, now, lisbon)

        assertThat(selection.items).hasSize(TodayTasksSelector.MAX_ITEMS)
        assertThat(selection.totalCount).isEqualTo(15)
        assertThat(selection.ids().first()).isEqualTo("t15") // newest first within the same priority
    }

    @Test
    fun customLimit_isRespected() {
        val tasks = (1..5).map { task("t$it") }

        assertThat(TodayTasksSelector.select(tasks, now, lisbon, limit = 2).items).hasSize(2)
        assertThat(TodayTasksSelector.select(tasks, now, lisbon, limit = 0).items).isEmpty()
    }

    @Test
    fun noTasks_givesAnEmptySelection() {
        val selection = TodayTasksSelector.select(emptyList(), now, lisbon)

        assertThat(selection.items).isEmpty()
        assertThat(selection.totalCount).isEqualTo(0)
    }

    @Test
    fun midnightBoundary_lastMillisecondOfTodayIsIn_midnightIsTomorrow() {
        val lastMoment = Task(id = "last", title = "last", priority = Priority.MEDIUM, dueDate = at("2026-03-11T00:00:00") - 1)
        val midnight = Task(id = "midnight", title = "midnight", priority = Priority.MEDIUM, dueDate = at("2026-03-11T00:00:00"))

        val selection = TodayTasksSelector.select(listOf(lastMoment, midnight), now, lisbon)

        assertThat(selection.ids()).containsExactly("last")
    }

    @Test
    fun afterMidnight_todayTaskBecomesOverdue_andTomorrowTaskBecomesToday() {
        val tasks = listOf(task("today", due = "2026-03-10T12:00:00"), task("tomorrow", due = "2026-03-11T12:00:00"))

        val before = TodayTasksSelector.select(tasks, at("2026-03-10T23:59:59"), lisbon)
        val after = TodayTasksSelector.select(tasks, at("2026-03-11T00:00:00"), lisbon)

        assertThat(before.items.map { it.task.id to it.status }).containsExactly("today" to DueStatus.TODAY)
        assertThat(after.items.map { it.task.id to it.status })
            .containsExactly("today" to DueStatus.OVERDUE, "tomorrow" to DueStatus.TODAY).inOrder()
    }

    @Test
    fun theDayDependsOnTheTimeZone() {
        // 23:30 in Lisbon on 10 March is already 11 March in Tokyo.
        val tasks = listOf(task("tomorrow-in-lisbon", due = "2026-03-11T12:00:00"))
        val lateEvening = at("2026-03-10T23:30:00")

        assertThat(TodayTasksSelector.select(tasks, lateEvening, lisbon).items).isEmpty()
        assertThat(TodayTasksSelector.select(tasks, lateEvening, ZoneId.of("Asia/Tokyo")).items).isNotEmpty()
    }

    @Test
    fun nextMidnight_isTheStartOfTheNextDay() {
        assertThat(TodayTasksSelector.nextMidnightMillis(now, lisbon)).isEqualTo(at("2026-03-11T00:00:00"))
        assertThat(TodayTasksSelector.nextMidnightMillis(at("2026-03-10T00:00:00"), lisbon)).isEqualTo(at("2026-03-11T00:00:00"))
        assertThat(TodayTasksSelector.nextMidnightMillis(at("2026-12-31T23:59:59"), lisbon)).isEqualTo(at("2027-01-01T00:00:00"))
    }

    @Test
    fun nextMidnight_onTheDayClocksGoForward_isStill24HoursLaterInLocalTime() {
        // Lisbon switches to summer time on 29 March 2026 at 01:00 -> 02:00: that day has 23 hours.
        val start = at("2026-03-29T00:00:00")
        val next = TodayTasksSelector.nextMidnightMillis(start, lisbon)

        assertThat(next).isEqualTo(at("2026-03-30T00:00:00"))
        assertThat(next - start).isEqualTo(23 * 60 * 60 * 1000L)
    }

    @Test
    fun nextMidnight_whenMidnightDoesNotExist_isTheFirstMomentOfThatDay() {
        // São Paulo moved its clocks from 00:00 to 01:00 on 4 November 2018.
        val saoPaulo = ZoneId.of("America/Sao_Paulo")
        val next = TodayTasksSelector.nextMidnightMillis(at("2018-11-03T20:00:00", saoPaulo), saoPaulo)

        assertThat(next).isEqualTo(ZonedDateTime.of(2018, 11, 4, 1, 0, 0, 0, saoPaulo).toInstant().toEpochMilli())
    }
}
