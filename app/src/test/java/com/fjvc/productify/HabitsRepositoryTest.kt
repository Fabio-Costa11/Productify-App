package com.fjvc.productify

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.util.Calendar

/**
 * Testes de HabitsRepository com um HabitDao falso em memória.
 * O repositório usa a hora real (System.currentTimeMillis), por isso "hoje" e "ontem"
 * são calculados a partir da hora atual da máquina.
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

    // ---------- Adicionar ----------

    @Test
    fun `adicionar habito com nome grava-o`() = runTest {
        repository.addHabit(Habit(id = "h1", name = "Ler"))

        assertThat(dao.stored.keys).containsExactly("h1")
    }

    @Test
    fun `adicionar habito com nome em branco nao grava nada`() = runTest {
        repository.addHabit(Habit(id = "h1", name = "   "))

        assertThat(dao.stored).isEmpty()
    }

    // ---------- Check-in (sim/não) ----------

    @Test
    fun `check-in num habito sim-nao grava um registo de hoje`() = runTest {
        store(Habit(id = "h1", name = "Ler", type = HabitType.YES_NO))

        val result = repository.performCheckIn("h1")

        assertThat(result).isTrue()
        val checkIns = dao.stored.getValue("h1").checkIns
        assertThat(checkIns).hasSize(1)
        assertThat(isToday(checkIns.single())).isTrue()
    }

    @Test
    fun `segundo check-in no mesmo dia e recusado`() = runTest {
        store(Habit(id = "h1", name = "Ler", type = HabitType.YES_NO, checkIns = listOf(now())))

        val result = repository.performCheckIn("h1")

        assertThat(result).isFalse()
        assertThat(dao.stored.getValue("h1").checkIns).hasSize(1)
    }

    @Test
    fun `check-in e aceite quando o ultimo foi ontem`() = runTest {
        store(Habit(id = "h1", name = "Ler", type = HabitType.YES_NO, checkIns = listOf(daysAgo(1))))

        val result = repository.performCheckIn("h1")

        assertThat(result).isTrue()
        assertThat(dao.stored.getValue("h1").checkIns).hasSize(2)
    }

    @Test
    fun `check-in faz a sequencia atual contar com hoje`() = runTest {
        store(Habit(id = "h1", name = "Ler", checkIns = listOf(daysAgo(2), daysAgo(1))))

        repository.performCheckIn("h1")

        assertThat(dao.stored.getValue("h1").getCurrentStreak()).isEqualTo(3)
    }

    @Test
    fun `check-in num habito quantitativo e recusado`() = runTest {
        store(Habit(id = "h1", name = "Água", type = HabitType.QUANTITATIVE, goal = 8))

        val result = repository.performCheckIn("h1")

        assertThat(result).isFalse()
        assertThat(dao.stored.getValue("h1").checkIns).isEmpty()
    }

    @Test
    fun `check-in num habito inexistente devolve false`() = runTest {
        assertThat(repository.performCheckIn("nao-existe")).isFalse()
    }

    // ---------- Progresso (quantitativo) ----------

    @Test
    fun `incrementar progresso acrescenta um registo de hoje`() = runTest {
        store(Habit(id = "h1", name = "Água", type = HabitType.QUANTITATIVE, goal = 8, checkIns = listOf(now())))

        repository.incrementProgress("h1")

        val checkIns = dao.stored.getValue("h1").checkIns
        assertThat(checkIns).hasSize(2)
        assertThat(checkIns.all { isToday(it) }).isTrue()
    }

    @Test
    fun `incrementar progresso nao altera um habito sim-nao`() = runTest {
        store(Habit(id = "h1", name = "Ler", type = HabitType.YES_NO))

        repository.incrementProgress("h1")

        assertThat(dao.stored.getValue("h1").checkIns).isEmpty()
    }

    @Test
    fun `decrementar progresso remove o registo mais recente de hoje`() = runTest {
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
    fun `decrementar progresso sem registos de hoje nao mexe nos dias anteriores`() = runTest {
        val checkIns = listOf(daysAgo(2), daysAgo(1))
        store(Habit(id = "h1", name = "Água", type = HabitType.QUANTITATIVE, goal = 8, checkIns = checkIns))

        repository.decrementProgress("h1")

        assertThat(dao.stored.getValue("h1").checkIns).isEqualTo(checkIns)
    }

    @Test
    fun `decrementar progresso nao altera um habito sim-nao`() = runTest {
        val checkIns = listOf(now())
        store(Habit(id = "h1", name = "Ler", type = HabitType.YES_NO, checkIns = checkIns))

        repository.decrementProgress("h1")

        assertThat(dao.stored.getValue("h1").checkIns).isEqualTo(checkIns)
    }
}
