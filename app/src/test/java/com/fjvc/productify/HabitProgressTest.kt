package com.fjvc.productify

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Tests for the habit card progress (HabitProgress.kt): the goal of a daily habit is per day,
 * the goal of a weekly habit is per week (Monday to Sunday). Fixed zone and "now", so the result
 * does not depend on the machine or the day.
 */
class HabitProgressTest {

    private val zone = ZoneId.of("Europe/Lisbon")

    // Wednesday 10 June 2026, at noon; the week runs from Monday 8 to Sunday 14 June.
    private val now = at(2026, 6, 10)

    private fun at(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        LocalDateTime.of(year, month, day, hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun quantitative(frequency: HabitFrequency, goal: Int, vararg checkIns: Long) =
        Habit(name = "Água", type = HabitType.QUANTITATIVE, frequency = frequency, goal = goal, checkIns = checkIns.toList())

    private fun yesNo(frequency: HabitFrequency, vararg checkIns: Long) =
        Habit(name = "Ler", type = HabitType.YES_NO, frequency = frequency, checkIns = checkIns.toList())

    // ---------- Current period progress ----------

    @Test
    fun weeklyQuantitative_progressSumsTheWholeWeek() {
        val habit = quantitative(
            HabitFrequency.WEEKLY, goal = 3,
            at(2026, 6, 8), at(2026, 6, 9), at(2026, 6, 10),
            at(2026, 6, 7) // Sunday of the previous week: does not count
        )

        assertThat(habit.currentPeriodProgress(now, zone)).isEqualTo(3)
        assertThat(habit.isCurrentPeriodDone(now, zone)).isTrue()
    }

    @Test
    fun weeklyQuantitative_belowGoal_isNotDone() {
        val habit = quantitative(HabitFrequency.WEEKLY, goal = 3, at(2026, 6, 8), at(2026, 6, 9))

        assertThat(habit.currentPeriodProgress(now, zone)).isEqualTo(2)
        assertThat(habit.isCurrentPeriodDone(now, zone)).isFalse()
    }

    @Test
    fun weeklyQuantitative_sundayLateBelongsToTheSameWeek() {
        val sundayNight = at(2026, 6, 14, hour = 23)
        val habit = quantitative(HabitFrequency.WEEKLY, goal = 2, at(2026, 6, 8), sundayNight)

        assertThat(habit.currentPeriodProgress(sundayNight, zone)).isEqualTo(2)
        // Monday 15 June starts a new week
        assertThat(habit.currentPeriodProgress(at(2026, 6, 15), zone)).isEqualTo(0)
    }

    @Test
    fun dailyQuantitative_progressCountsOnlyToday() {
        val habit = quantitative(HabitFrequency.DAILY, goal = 2, at(2026, 6, 9), at(2026, 6, 10), at(2026, 6, 10, hour = 18))

        assertThat(habit.currentPeriodProgress(now, zone)).isEqualTo(2)
        assertThat(habit.isCurrentPeriodDone(now, zone)).isTrue()
    }

    @Test
    fun weeklyYesNo_checkInEarlierThisWeek_isDone() {
        val habit = yesNo(HabitFrequency.WEEKLY, at(2026, 6, 8))

        assertThat(habit.isCurrentPeriodDone(now, zone)).isTrue()
    }

    @Test
    fun dailyYesNo_checkInYesterday_isNotDoneToday() {
        val habit = yesNo(HabitFrequency.DAILY, at(2026, 6, 9))

        assertThat(habit.isCurrentPeriodDone(now, zone)).isFalse()
    }

    // ---------- Week strip ----------

    @Test
    fun weekStrip_runsFromMondayToSunday() {
        val days = yesNo(HabitFrequency.DAILY).weekStrip(now, zone).map { it.date }

        assertThat(days).containsExactlyElementsIn(
            (8..14).map { LocalDate.of(2026, 6, it) }
        ).inOrder()
        assertThat(days.first().dayOfWeek).isEqualTo(DayOfWeek.MONDAY)
        assertThat(days.last().dayOfWeek).isEqualTo(DayOfWeek.SUNDAY)
    }

    @Test
    fun weekStrip_onSunday_stillShowsTheWeekThatEnds() {
        val days = yesNo(HabitFrequency.DAILY).weekStrip(at(2026, 6, 14), zone).map { it.date }

        assertThat(days.first()).isEqualTo(LocalDate.of(2026, 6, 8))
        assertThat(days.last()).isEqualTo(LocalDate.of(2026, 6, 14))
    }

    @Test
    fun weekStrip_weeklyQuantitative_marksEveryDayWithAnEntry() {
        val habit = quantitative(HabitFrequency.WEEKLY, goal = 5, at(2026, 6, 8), at(2026, 6, 10))

        val marked = habit.weekStrip(now, zone).filter { it.marked }.map { it.date.dayOfMonth }

        assertThat(marked).containsExactly(8, 10).inOrder()
    }

    @Test
    fun weekStrip_dailyQuantitative_marksOnlyDaysThatReachedTheGoal() {
        val habit = quantitative(
            HabitFrequency.DAILY, goal = 2,
            at(2026, 6, 8), at(2026, 6, 8, hour = 18), // goal reached
            at(2026, 6, 9) // below goal
        )

        val marked = habit.weekStrip(now, zone).filter { it.marked }.map { it.date.dayOfMonth }

        assertThat(marked).containsExactly(8)
    }

    @Test
    fun weekStrip_dailyYesNo_marksDaysWithACheckIn() {
        val habit = yesNo(HabitFrequency.DAILY, at(2026, 6, 9), at(2026, 6, 1))

        val marked = habit.weekStrip(now, zone).filter { it.marked }.map { it.date.dayOfMonth }

        assertThat(marked).containsExactly(9)
    }
}
