package com.fjvc.productify

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Tests for StatsCalculator and for the frequency-aware streaks in Habit.
 *
 * Time zone and "now" are passed explicitly (Europe/Lisbon), so the results do not depend
 * on the machine or on the day the tests run. Check-ins are at noon unless the test is about midnight.
 */
class StatsCalculatorTest {

    private val zone: ZoneId = ZoneId.of("Europe/Lisbon")
    private val calculator = StatsCalculator(zone)

    // Wednesday 10 June 2026
    private val todayDate: LocalDate = LocalDate.of(2026, 6, 10)
    private val now = at(todayDate, 18, 0)

    private fun at(date: LocalDate, hour: Int = 12, minute: Int = 0, second: Int = 0): Long =
        LocalDateTime.of(date, LocalTime.of(hour, minute, second)).atZone(zone).toInstant().toEpochMilli()

    private fun daysAgo(days: Long, hour: Int = 12): Long = at(todayDate.minusDays(days), hour)

    private fun yesNo(vararg checkIns: Long, frequency: HabitFrequency = HabitFrequency.DAILY) =
        Habit(name = "Ler", checkIns = checkIns.toList(), type = HabitType.YES_NO, frequency = frequency)

    private fun quantitative(goal: Int, vararg checkIns: Long, frequency: HabitFrequency = HabitFrequency.DAILY) =
        Habit(name = "Água", checkIns = checkIns.toList(), type = HabitType.QUANTITATIVE, goal = goal, frequency = frequency)

    /** [times] check-ins on the day [days] days ago, one second apart. */
    private fun repeated(days: Long, times: Int): LongArray = LongArray(times) { daysAgo(days) + it * 1_000L }

    private fun task(time: Long) = CompletedTask(title = "t", completionDate = time)

    // ---------- Daily streaks ----------

    @Test
    fun daily_notDoneTodayYet_currentStreakCountsUntilYesterday() {
        val habit = yesNo(daysAgo(3), daysAgo(2), daysAgo(1))

        assertThat(habit.getCurrentStreak(now, zone)).isEqualTo(3)
        assertThat(habit.getBestStreak(zone)).isEqualTo(3)
    }

    @Test
    fun daily_bestStreakIsKeptAfterBreak() {
        val habit = yesNo(daysAgo(10), daysAgo(9), daysAgo(8), daysAgo(7), daysAgo(1), daysAgo(0))

        assertThat(habit.getCurrentStreak(now, zone)).isEqualTo(2)
        assertThat(habit.getBestStreak(zone)).isEqualTo(4)
    }

    @Test
    fun daily_quantitative_belowGoalDoesNotCount_aboveGoalCounts() {
        val habit = quantitative(
            3,
            *repeated(3, 3),   // exactly the goal
            *repeated(2, 5),   // above the goal
            *repeated(1, 2),   // below the goal: breaks the run
            *repeated(0, 4)
        )

        assertThat(habit.getCurrentStreak(now, zone)).isEqualTo(1)
        assertThat(habit.getBestStreak(zone)).isEqualTo(2)
    }

    @Test
    fun checkInsJustBeforeAndAfterMidnight_countForDifferentDays() {
        val habit = quantitative(
            2,
            at(todayDate.minusDays(1), 23, 59, 59),
            at(todayDate, 0, 0, 0)
        )

        // 1 + 1 on two different days: no day reaches the goal of 2
        assertThat(habit.getCurrentStreak(now, zone)).isEqualTo(0)
        assertThat(habit.getBestStreak(zone)).isEqualTo(0)
    }

    // ---------- Weekly streaks (weeks run Monday to Sunday) ----------

    @Test
    fun weekly_streakCountsConsecutiveWeeks_currentWeekNotDoneDoesNotBreak() {
        // today is Wednesday 10 June; previous weeks: 1-7 June, 25-31 May, 18-24 May
        val habit = yesNo(
            at(LocalDate.of(2026, 5, 18)),
            at(LocalDate.of(2026, 5, 31)),   // Sunday, still the week of 25 May
            at(LocalDate.of(2026, 6, 1)),    // Monday, new week
            frequency = HabitFrequency.WEEKLY
        )

        assertThat(habit.getCurrentStreak(now, zone)).isEqualTo(3)
        assertThat(habit.getBestStreak(zone)).isEqualTo(3)
    }

    @Test
    fun weekly_missedWholeWeek_breaksStreak() {
        val habit = yesNo(
            at(LocalDate.of(2026, 5, 20)),   // week of 18 May
            at(LocalDate.of(2026, 5, 27)),   // week of 25 May
            at(LocalDate.of(2026, 6, 10)),   // this week; the week of 1 June was missed
            frequency = HabitFrequency.WEEKLY
        )

        assertThat(habit.getCurrentStreak(now, zone)).isEqualTo(1)
        assertThat(habit.getBestStreak(zone)).isEqualTo(2)
    }

    @Test
    fun weekly_severalCheckInsInSameWeek_countAsOneWeek() {
        val habit = yesNo(daysAgo(0), daysAgo(1), daysAgo(2), frequency = HabitFrequency.WEEKLY)

        assertThat(habit.getCurrentStreak(now, zone)).isEqualTo(1)
        assertThat(habit.getBestStreak(zone)).isEqualTo(1)
    }

    @Test
    fun weekly_quantitative_sumsTheWeekAgainstTheGoal() {
        val habit = quantitative(
            3,
            at(LocalDate.of(2026, 6, 1)), at(LocalDate.of(2026, 6, 3)), at(LocalDate.of(2026, 6, 7)), // 3 in the week: reached
            at(LocalDate.of(2026, 5, 26)), at(LocalDate.of(2026, 5, 28)),                              // 2 in the week: below
            frequency = HabitFrequency.WEEKLY
        )

        assertThat(habit.getCurrentStreak(now, zone)).isEqualTo(1)
        assertThat(habit.getBestStreak(zone)).isEqualTo(1)
        assertThat(calculator.isDoneInCurrentPeriod(habit, now)).isFalse()
    }

    @Test
    fun weekIndex_changesOnMondayAndNotOnSunday() {
        val sunday = LocalDate.of(2026, 6, 7).toEpochDay()
        assertThat(weekIndex(sunday)).isEqualTo(weekIndex(sunday - 6))      // Monday 1 June
        assertThat(weekIndex(sunday + 1)).isEqualTo(weekIndex(sunday) + 1)  // Monday 8 June
        // before 1970 too (floorDiv): Monday 29 Dec 1969 and Sunday 4 Jan 1970 are the same week
        assertThat(weekIndex(-3)).isEqualTo(weekIndex(3))
        assertThat(weekIndex(-4)).isEqualTo(weekIndex(-3) - 1)
    }

    // ---------- Tasks per day ----------

    @Test
    fun tasksPerDay_alwaysReturnsSevenDaysFromOldestToToday() {
        val days = calculator.tasksPerDay(emptyList(), now, days = 7)

        assertThat(days).hasSize(7)
        assertThat(days.map { it.count }).containsExactly(0, 0, 0, 0, 0, 0, 0)
        assertThat(days.last().dayIndex).isEqualTo(todayDate.toEpochDay())
        assertThat(days.first().dayIndex).isEqualTo(todayDate.minusDays(6).toEpochDay())
    }

    @Test
    fun tasksPerDay_midnightBoundary() {
        val tasks = listOf(
            task(at(todayDate.minusDays(1), 23, 59, 59)), // yesterday
            task(at(todayDate, 0, 0, 0)),                  // today
            task(at(todayDate, 0, 0, 1)),                  // today
            task(at(todayDate.minusDays(6), 0, 0, 0)),     // first day of the window
            task(at(todayDate.minusDays(7), 23, 59, 59))   // just outside the window
        )

        val counts = calculator.tasksPerDay(tasks, now, days = 7).map { it.count }

        assertThat(counts).containsExactly(1, 0, 0, 0, 0, 1, 2).inOrder()
    }

    @Test
    fun snapshot_tasksTodayAndLast4Weeks() {
        val tasks = listOf(
            task(daysAgo(0)), task(daysAgo(0)),
            task(daysAgo(10)),
            task(daysAgo(27)),   // last day inside 4 weeks
            task(daysAgo(28))    // outside
        )

        val stats = calculator.snapshot(tasks, emptyList(), now)

        assertThat(stats.tasksCompletedToday).isEqualTo(2)
        assertThat(stats.tasksLast4Weeks).isEqualTo(4)
    }

    @Test
    fun snapshot_emptyLists() {
        val stats = calculator.snapshot(emptyList(), emptyList(), now)

        assertThat(stats.tasksCompletedToday).isEqualTo(0)
        assertThat(stats.habitsDoneToday).isEqualTo(0)
        assertThat(stats.habitsTotal).isEqualTo(0)
        assertThat(stats.tasksLast7Days).hasSize(7)
        assertThat(stats.tasksLast4Weeks).isEqualTo(0)
        assertThat(stats.habitStats).isEmpty()
        assertThat(stats.perfectDaysStreak).isEqualTo(0)
    }

    @Test
    fun snapshot_habitsDoneToday_respectsTypeAndFrequency() {
        val habits = listOf(
            yesNo(daysAgo(0)),                                       // done today
            yesNo(daysAgo(1)),                                       // not yet today
            quantitative(3, *repeated(0, 2)),                        // 2 of 3 today: not done
            quantitative(2, *repeated(0, 2)),                        // done
            yesNo(daysAgo(2), frequency = HabitFrequency.WEEKLY),    // Monday this week: done for the week
            Habit(name = "Novo")                                     // no check-ins
        )

        val stats = calculator.snapshot(emptyList(), habits, now)

        assertThat(stats.habitsDoneToday).isEqualTo(3)
        assertThat(stats.habitsTotal).isEqualTo(6)
        assertThat(stats.habitStats.map { it.habit }).isEqualTo(habits)
    }

    // ---------- Completion rate ----------

    @Test
    fun completionRate_noCheckIns_isNull() {
        assertThat(calculator.completionRate(yesNo(), now)).isNull()
    }

    @Test
    fun completionRate_daily_last30Days() {
        // every other day for the last 60 days, including today
        val habit = yesNo(*LongArray(30) { daysAgo(it * 2L) })

        val rate = calculator.completionRate(habit, now)!!

        // window: today and the 29 days before; days 0, 2, ..., 28 → 15
        assertThat(rate).isEqualTo(CompletionRate(completed = 15, total = 30))
        assertThat(rate.percent).isEqualTo(50)
    }

    @Test
    fun completionRate_todayNotDoneYet_isNotCountedAgainst() {
        // done every day for 40 days until yesterday
        val habit = yesNo(*LongArray(40) { daysAgo(it + 1L) })

        assertThat(calculator.completionRate(habit, now)).isEqualTo(CompletionRate(30, 30))
    }

    @Test
    fun completionRate_newHabit_startsAtFirstCheckIn() {
        // started 4 days ago, missed 2 days ago
        val habit = yesNo(daysAgo(4), daysAgo(3), daysAgo(1), daysAgo(0))

        val rate = calculator.completionRate(habit, now)!!

        assertThat(rate).isEqualTo(CompletionRate(completed = 4, total = 5))
        assertThat(rate.percent).isEqualTo(80)
    }

    @Test
    fun completionRate_quantitativeOnlyTodayAndBelowGoal_hasNoPeriodYet() {
        val habit = quantitative(5, *repeated(0, 2))

        assertThat(calculator.completionRate(habit, now)).isNull()
    }

    @Test
    fun completionRate_weekly_last4Weeks() {
        val habit = yesNo(
            at(LocalDate.of(2026, 4, 1)),    // long ago: sets the start before the window
            at(LocalDate.of(2026, 5, 13)),   // week of 11 May
            at(LocalDate.of(2026, 6, 2)),    // week of 1 June
            frequency = HabitFrequency.WEEKLY
        )

        // current week not done: window = weeks of 11, 18, 25 May and 1 June
        assertThat(calculator.completionRate(habit, now)).isEqualTo(CompletionRate(2, 4))
    }

    // ---------- Perfect days ----------

    @Test
    fun perfectDays_allDailyHabitsDone() {
        val habits = listOf(
            yesNo(daysAgo(3), daysAgo(2), daysAgo(1), daysAgo(0)),
            quantitative(2, *repeated(2, 2), *repeated(1, 2), *repeated(0, 1)), // today below goal
            yesNo(daysAgo(5), frequency = HabitFrequency.WEEKLY)                // weekly habits do not count
        )

        // today is not perfect yet (water 1 of 2), so it counts from yesterday: days 1 and 2.
        // 3 days ago the water habit did not exist yet (first check-in 2 days ago), so day 3 is perfect too.
        assertThat(calculator.perfectDaysStreak(habits, now)).isEqualTo(3)
    }

    @Test
    fun perfectDays_brokenByMissedHabit() {
        val habits = listOf(
            yesNo(daysAgo(2), daysAgo(1), daysAgo(0)),
            yesNo(daysAgo(2), daysAgo(0))  // missed yesterday
        )

        assertThat(calculator.perfectDaysStreak(habits, now)).isEqualTo(1)
    }

    @Test
    fun perfectDays_noDailyHabits_isZero() {
        val habits = listOf(yesNo(daysAgo(0), frequency = HabitFrequency.WEEKLY), Habit(name = "Novo"))

        assertThat(calculator.perfectDaysStreak(habits, now)).isEqualTo(0)
    }
}
