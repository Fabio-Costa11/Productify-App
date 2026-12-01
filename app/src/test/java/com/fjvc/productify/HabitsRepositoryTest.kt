package com.fjvc.productify

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.util.Calendar

/**
 * Tests for HabitsRepository with an in-memory fake HabitDao.
 * The repository uses the real clock (System.currentTimeMillis), so "today" and "yesterday"
 * are computed from the machine's current time.
 */
class HabitsRepositoryTest {

    private class FakeHabitDao : HabitDao {
        val stored = linkedMapOf<String, Habit>()

        override suspend fun insert(habit: Habit) {
            stored[habit.id] = habit
        }

        override suspend fun update(habit: Habit) {
            if (habit.id in stored) stored[habit.id] = habit
        }

        override suspend fun delete(habit: Habit) {
            stored.remove(habit.id)
        }

        override fun getAllHabits(): LiveData<List<Habit>> = MutableLiveData()

        override suspend fun getHabitById(habitId: String): Habit? = stored[habitId]
    }

    private lateinit var dao: FakeHabitDao
    private lateinit var repository: HabitsRepository

    @Before
    fun setUp() {
        dao = FakeHabitDao()
        repository = HabitsRepository(dao)
    }

    private fun now() = System.currentTimeMillis()

    private fun daysAgo(days: Int): Long =
        Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -days) }.timeInMillis

    private fun isToday(timestamp: Long): Boolean {
        val today = Calendar.getInstance()
        val other = Calendar.getInstance().apply { timeInMillis = timestamp }
        return today.get(Calendar.YEAR) == other.get(Calendar.YEAR) &&
                today.get(Calendar.DAY_OF_YEAR) == other.get(Calendar.DAY_OF_YEAR)
    }

    private suspend fun store(habit: Habit): Habit {
        dao.insert(habit)
        return habit
    }

    // ---------- Add ----------

    @Test
    fun addHabitWithName_savesIt() = runTest {
        repository.addHabit(Habit(id = "h1", name = "Ler"))

        assertThat(dao.stored.keys).containsExactly("h1")
    }

    @Test
    fun addHabitWithBlankName_savesNothing() = runTest {
        repository.addHabit(Habit(id = "h1", name = "   "))

        assertThat(dao.stored).isEmpty()
    }

    // ---------- Check-in (yes/no) ----------

    @Test
    fun checkInOnYesNoHabit_savesEntryForToday() = runTest {
        store(Habit(id = "h1", name = "Ler", type = HabitType.YES_NO))

        val result = repository.performCheckIn("h1")

        assertThat(result).isTrue()
        val checkIns = dao.stored.getValue("h1").checkIns
        assertThat(checkIns).hasSize(1)
        assertThat(isToday(checkIns.single())).isTrue()
    }

    @Test
    fun secondCheckInSameDay_isRejected() = runTest {
        store(Habit(id = "h1", name = "Ler", type = HabitType.YES_NO, checkIns = listOf(now())))

        val result = repository.performCheckIn("h1")

        assertThat(result).isFalse()
        assertThat(dao.stored.getValue("h1").checkIns).hasSize(1)
    }

    @Test
    fun checkInWhenLastWasYesterday_isAccepted() = runTest {
        store(Habit(id = "h1", name = "Ler", type = HabitType.YES_NO, checkIns = listOf(daysAgo(1))))

        val result = repository.performCheckIn("h1")

        assertThat(result).isTrue()
        assertThat(dao.stored.getValue("h1").checkIns).hasSize(2)
    }

    @Test
    fun checkIn_makesCurrentStreakIncludeToday() = runTest {
        store(Habit(id = "h1", name = "Ler", checkIns = listOf(daysAgo(2), daysAgo(1))))

        repository.performCheckIn("h1")

        assertThat(dao.stored.getValue("h1").getCurrentStreak()).isEqualTo(3)
    }

    @Test
    fun checkInOnQuantitativeHabit_isRejected() = runTest {
        store(Habit(id = "h1", name = "Água", type = HabitType.QUANTITATIVE, goal = 8))

        val result = repository.performCheckIn("h1")

        assertThat(result).isFalse()
        assertThat(dao.stored.getValue("h1").checkIns).isEmpty()
    }

    @Test
    fun checkInOnNonexistentHabit_returnsFalse() = runTest {
        assertThat(repository.performCheckIn("nao-existe")).isFalse()
    }

    // ---------- Progress (quantitative) ----------

    @Test
    fun incrementProgress_addsEntryForToday() = runTest {
        store(Habit(id = "h1", name = "Água", type = HabitType.QUANTITATIVE, goal = 8, checkIns = listOf(now())))

        repository.incrementProgress("h1")

        val checkIns = dao.stored.getValue("h1").checkIns
        assertThat(checkIns).hasSize(2)
        assertThat(checkIns.all { isToday(it) }).isTrue()
    }

    @Test
    fun incrementProgressOnYesNoHabit_leavesItUnchanged() = runTest {
        store(Habit(id = "h1", name = "Ler", type = HabitType.YES_NO))

        repository.incrementProgress("h1")

        assertThat(dao.stored.getValue("h1").checkIns).isEmpty()
    }

    @Test
    fun decrementProgress_removesMostRecentEntryFromToday() = runTest {
        val yesterday = daysAgo(1)
        val earlierToday = now() - 1_000
        val latestToday = now()
        store(
            Habit(
                id = "h1", name = "Água", type = HabitType.QUANTITATIVE, goal = 8,
                checkIns = listOf(yesterday, latestToday, earlierToday)
            )
        )

        repository.decrementProgress("h1")

        assertThat(dao.stored.getValue("h1").checkIns).containsExactly(yesterday, earlierToday).inOrder()
    }

    @Test
    fun decrementProgressWithoutEntriesToday_leavesPreviousDaysUntouched() = runTest {
        val checkIns = listOf(daysAgo(2), daysAgo(1))
        store(Habit(id = "h1", name = "Água", type = HabitType.QUANTITATIVE, goal = 8, checkIns = checkIns))

        repository.decrementProgress("h1")

        assertThat(dao.stored.getValue("h1").checkIns).isEqualTo(checkIns)
    }

    @Test
    fun decrementProgressOnYesNoHabit_leavesItUnchanged() = runTest {
        val checkIns = listOf(now())
        store(Habit(id = "h1", name = "Ler", type = HabitType.YES_NO, checkIns = checkIns))

        repository.decrementProgress("h1")

        assertThat(dao.stored.getValue("h1").checkIns).isEqualTo(checkIns)
    }
}
