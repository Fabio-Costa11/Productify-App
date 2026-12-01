package com.fjvc.productify

import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * Tests for Habit.getCurrentStreak() and Habit.getBestStreak().
 *
 * The time zone is fixed (Europe/Lisbon) and "today" is passed explicitly,
 * so the tests give the same result on any machine and on any day.
 * Check-ins are made at noon, away from midnight and from daylight saving changes.
 */
class HabitStreakTest {

    private lateinit var originalTimeZone: TimeZone

    @Before
    fun fixTimeZone() {
        originalTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Lisbon"))
    }

    @After
    fun restoreTimeZone() {
        TimeZone.setDefault(originalTimeZone)
    }

    // 10 June 2026 (Wednesday), a day with no month or year rollover
    private val today get() = dayAt(2026, Calendar.JUNE, 10)

    private fun dayAt(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month, day, hour, 0, 0)
        }.timeInMillis

    private fun daysBefore(reference: Long, days: Int): Long =
        Calendar.getInstance().apply {
            timeInMillis = reference
            add(Calendar.DAY_OF_YEAR, -days)
        }.timeInMillis

    private fun yesNoHabit(vararg checkIns: Long) =
        Habit(name = "Ler", checkIns = checkIns.toList(), type = HabitType.YES_NO, goal = 1)

    private fun quantitativeHabit(goal: Int, vararg checkIns: Long) =
        Habit(name = "Beber água", checkIns = checkIns.toList(), type = HabitType.QUANTITATIVE, goal = goal)

    /** One check-in per day, from [startDaysAgo] days ago to [endDaysAgo] days ago (inclusive). */
    private fun dailyCheckIns(startDaysAgo: Int, endDaysAgo: Int, reference: Long = today): LongArray =
        (startDaysAgo downTo endDaysAgo).map { daysBefore(reference, it) }.toLongArray()

    // ---------- Basic cases ----------

    @Test
    fun noCheckIns_currentAndBestStreakAreZero() {
        val habit = yesNoHabit()

        assertThat(habit.getCurrentStreak(today)).isEqualTo(0)
        assertThat(habit.getBestStreak()).isEqualTo(0)
    }

    @Test
    fun checkInOnlyToday_currentAndBestStreakAreOne() {
        val habit = yesNoHabit(today)

        assertThat(habit.getCurrentStreak(today)).isEqualTo(1)
        assertThat(habit.getBestStreak()).isEqualTo(1)
    }

    @Test
    fun currentStreak_countsConsecutiveDaysUntilToday() {
        val habit = yesNoHabit(*dailyCheckIns(startDaysAgo = 4, endDaysAgo = 0))

        assertThat(habit.getCurrentStreak(today)).isEqualTo(5)
        assertThat(habit.getBestStreak()).isEqualTo(5)
    }

    @Test
    fun notDoneTodayButDoneYesterday_currentStreakDoesNotBreak() {
        val habit = yesNoHabit(*dailyCheckIns(startDaysAgo = 3, endDaysAgo = 1))

        assertThat(habit.getCurrentStreak(today)).isEqualTo(3)
    }

    @Test
    fun lastCheckInDayBeforeYesterday_currentStreakIsZero() {
        val habit = yesNoHabit(*dailyCheckIns(startDaysAgo = 4, endDaysAgo = 2))

        assertThat(habit.getCurrentStreak(today)).isEqualTo(0)
        assertThat(habit.getBestStreak()).isEqualTo(3)
    }

    @Test
    fun missedYesterday_breaksCurrentStreakButKeepsBest() {
        // 4 days in a row (5, 4, 3 and 2 days ago), missed yesterday, done again today
        val habit = yesNoHabit(*dailyCheckIns(startDaysAgo = 5, endDaysAgo = 2), today)

        assertThat(habit.getCurrentStreak(today)).isEqualTo(1)
        assertThat(habit.getBestStreak()).isEqualTo(4)
    }

    @Test
    fun bestStreak_picksLongestOfSeveralBlocks() {
        val habit = yesNoHabit(
            *dailyCheckIns(startDaysAgo = 20, endDaysAgo = 19), // block of 2
            *dailyCheckIns(startDaysAgo = 15, endDaysAgo = 10), // block of 6
            *dailyCheckIns(startDaysAgo = 2, endDaysAgo = 0)    // block of 3, current
        )

        assertThat(habit.getCurrentStreak(today)).isEqualTo(3)
        assertThat(habit.getBestStreak()).isEqualTo(6)
    }

    @Test
    fun severalCheckInsSameDay_countAsOneDay() {
        val habit = yesNoHabit(today, today + 1_000, today + 60_000, daysBefore(today, 1))

        assertThat(habit.getCurrentStreak(today)).isEqualTo(2)
        assertThat(habit.getBestStreak()).isEqualTo(2)
    }

    @Test
    fun checkInOrderInList_doesNotChangeResult() {
        val ordered = dailyCheckIns(startDaysAgo = 3, endDaysAgo = 0)
        val habit = yesNoHabit(*ordered.reversedArray())

        assertThat(habit.getCurrentStreak(today)).isEqualTo(4)
        assertThat(habit.getBestStreak()).isEqualTo(4)
    }

    // ---------- Quantitative habits ----------

    @Test
    fun quantitativeHabitWithProgressBelowGoal_doesNotCount() {
        // goal 3: only 2 today, 3 yesterday, 3 the day before yesterday
        val habit = quantitativeHabit(
            goal = 3,
            today, today + 1_000,
            *LongArray(3) { daysBefore(today, 1) + it },
            *LongArray(3) { daysBefore(today, 2) + it }
        )

        // today does not count, but does not break it yet: the streak comes from yesterday
        assertThat(habit.getCurrentStreak(today)).isEqualTo(2)
        assertThat(habit.getBestStreak()).isEqualTo(2)
    }

    @Test
    fun quantitativeHabitWithNoCompleteDay_hasZeroStreaks() {
        val habit = quantitativeHabit(
            goal = 5,
            today, today + 1_000,
            daysBefore(today, 1), daysBefore(today, 1) + 1_000
        )

        assertThat(habit.getCurrentStreak(today)).isEqualTo(0)
        assertThat(habit.getBestStreak()).isEqualTo(0)
    }

    @Test
    fun quantitativeHabit_countsDaysThatReachOrExceedGoal() {
        val habit = quantitativeHabit(
            goal = 2,
            *LongArray(2) { today + it },                 // exactly the goal
            *LongArray(4) { daysBefore(today, 1) + it }   // above the goal
        )

        assertThat(habit.getCurrentStreak(today)).isEqualTo(2)
        assertThat(habit.getBestStreak()).isEqualTo(2)
    }

    @Test
    fun dayBelowGoalInMiddle_splitsBestStreak() {
        val habit = quantitativeHabit(
            goal = 2,
            *LongArray(2) { daysBefore(today, 4) + it },
            *LongArray(2) { daysBefore(today, 3) + it },
            daysBefore(today, 2),                         // only 1 of 2
            *LongArray(2) { daysBefore(today, 1) + it },
            *LongArray(2) { today + it }
        )

        assertThat(habit.getCurrentStreak(today)).isEqualTo(2)
        assertThat(habit.getBestStreak()).isEqualTo(2)
    }

    // ---------- Month and year rollovers ----------

    @Test
    fun streak_continuesAcrossEndOf31DayMonth() {
        val now = dayAt(2026, Calendar.AUGUST, 2)
        val habit = yesNoHabit(
            dayAt(2026, Calendar.JULY, 30),
            dayAt(2026, Calendar.JULY, 31),
            dayAt(2026, Calendar.AUGUST, 1),
            now
        )

        assertThat(habit.getCurrentStreak(now)).isEqualTo(4)
        assertThat(habit.getBestStreak()).isEqualTo(4)
    }

    @Test
    fun streak_continuesAcrossEndOfFebruaryInCommonYear() {
        val now = dayAt(2026, Calendar.MARCH, 1)
        val habit = yesNoHabit(
            dayAt(2026, Calendar.FEBRUARY, 27),
            dayAt(2026, Calendar.FEBRUARY, 28),
            now
        )

        assertThat(habit.getCurrentStreak(now)).isEqualTo(3)
        assertThat(habit.getBestStreak()).isEqualTo(3)
    }

    @Test
    fun streak_continuesAcrossEndOfFebruaryInLeapYear() {
        val now = dayAt(2028, Calendar.MARCH, 1)
        val habit = yesNoHabit(
            dayAt(2028, Calendar.FEBRUARY, 28),
            dayAt(2028, Calendar.FEBRUARY, 29),
            now
        )

        assertThat(habit.getCurrentStreak(now)).isEqualTo(3)
        assertThat(habit.getBestStreak()).isEqualTo(3)
    }

    @Test
    fun firstDayOfMonth_yesterdayCountsForCurrentStreak() {
        val now = dayAt(2026, Calendar.MAY, 1)
        val habit = yesNoHabit(dayAt(2026, Calendar.APRIL, 29), dayAt(2026, Calendar.APRIL, 30))

        assertThat(habit.getCurrentStreak(now)).isEqualTo(2)
    }

    @Test
    fun streak_continuesAcrossEndOfCommonYear() {
        val now = dayAt(2027, Calendar.JANUARY, 2)
        val habit = yesNoHabit(
            dayAt(2026, Calendar.DECEMBER, 30),
            dayAt(2026, Calendar.DECEMBER, 31),
            dayAt(2027, Calendar.JANUARY, 1),
            now
        )

        assertThat(habit.getCurrentStreak(now)).isEqualTo(4)
        assertThat(habit.getBestStreak()).isEqualTo(4)
    }

    @Test
    fun missedDecember31InCommonYear_breaksStreak() {
        val now = dayAt(2027, Calendar.JANUARY, 1)
        val habit = yesNoHabit(
            dayAt(2026, Calendar.DECEMBER, 29),
            dayAt(2026, Calendar.DECEMBER, 30),
            now
        )

        assertThat(habit.getCurrentStreak(now)).isEqualTo(1)
        assertThat(habit.getBestStreak()).isEqualTo(2)
    }

    @Test
    fun streak_continuesAcrossEndOfLeapYear() {
        // 2024 was a leap year: 31 December is day 366 of the year
        val now = dayAt(2025, Calendar.JANUARY, 2)
        val habit = yesNoHabit(
            dayAt(2024, Calendar.DECEMBER, 30),
            dayAt(2024, Calendar.DECEMBER, 31),
            dayAt(2025, Calendar.JANUARY, 1),
            now
        )

        assertThat(habit.getCurrentStreak(now)).isEqualTo(4)
        assertThat(habit.getBestStreak()).isEqualTo(4)
    }

    @Test
    fun missedDecember31InLeapYear_breaksStreak() {
        val now = dayAt(2025, Calendar.JANUARY, 1)
        val habit = yesNoHabit(
            dayAt(2024, Calendar.DECEMBER, 29),
            dayAt(2024, Calendar.DECEMBER, 30),
            now
        )

        assertThat(habit.getCurrentStreak(now)).isEqualTo(1)
        assertThat(habit.getBestStreak()).isEqualTo(2)
    }

    @Test
    fun progressFromDifferentDays_isNotAddedAcrossEndOfLeapYear() {
        // goal 2: one entry on 31/12/2024 and another on 01/01/2025, no complete day
        val now = dayAt(2025, Calendar.JANUARY, 1)
        val habit = quantitativeHabit(goal = 2, dayAt(2024, Calendar.DECEMBER, 31), now)

        assertThat(habit.getCurrentStreak(now)).isEqualTo(0)
        assertThat(habit.getBestStreak()).isEqualTo(0)
    }

    // ---------- dayIndex (also used by the weekly bar in the habit list) ----------

    @Test
    fun dayIndex_advancesByOneEachDayIncludingDecember31OfLeapYear() {
        val days = listOf(
            dayAt(2024, Calendar.DECEMBER, 30),
            dayAt(2024, Calendar.DECEMBER, 31),
            dayAt(2025, Calendar.JANUARY, 1),
            dayAt(2025, Calendar.JANUARY, 2)
        ).map { dayIndex(it) }

        assertThat(days.zipWithNext { a, b -> b - a }).containsExactly(1L, 1L, 1L)
    }

    @Test
    fun startAndEndOfSameDay_haveSameDayIndex() {
        val morning = dayAt(2026, Calendar.MARCH, 29, hour = 0)                     // day of the switch to summer time
        val night = dayAt(2026, Calendar.MARCH, 29, hour = 23) + 59 * 60 * 1000L    // 23:59

        assertThat(dayIndex(morning)).isEqualTo(dayIndex(night))
        assertThat(dayIndex(night + 60 * 1000L)).isEqualTo(dayIndex(morning) + 1)   // 00:00 the next day
    }
}
