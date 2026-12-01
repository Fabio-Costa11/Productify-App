package com.fjvc.productify

import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/**
 * Testes de Habit.getCurrentStreak() e Habit.getBestStreak().
 *
 * O fuso horário fica fixo (Europe/Lisbon) e "hoje" é passado explicitamente,
 * para os testes darem o mesmo resultado em qualquer máquina e em qualquer dia.
 * Os check-ins são feitos ao meio-dia, longe da meia-noite e das mudanças de hora.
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

    // 10 de junho de 2026 (quarta-feira), um dia sem viragens de mês nem de ano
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

    /** Um check-in por dia, de [startDaysAgo] dias atrás até [endDaysAgo] dias atrás (inclusive). */
    private fun dailyCheckIns(startDaysAgo: Int, endDaysAgo: Int, reference: Long = today): LongArray =
        (startDaysAgo downTo endDaysAgo).map { daysBefore(reference, it) }.toLongArray()

    // ---------- Casos básicos ----------

    @Test
    fun `sequencia atual e melhor sequencia sao zero sem check-ins`() {
        val habit = yesNoHabit()

        assertThat(habit.getCurrentStreak(today)).isEqualTo(0)
        assertThat(habit.getBestStreak()).isEqualTo(0)
    }

    @Test
    fun `sequencia atual e melhor sequencia sao 1 com check-in so hoje`() {
        val habit = yesNoHabit(today)

        assertThat(habit.getCurrentStreak(today)).isEqualTo(1)
        assertThat(habit.getBestStreak()).isEqualTo(1)
    }

    @Test
    fun `sequencia atual conta dias seguidos ate hoje`() {
        val habit = yesNoHabit(*dailyCheckIns(startDaysAgo = 4, endDaysAgo = 0))

        assertThat(habit.getCurrentStreak(today)).isEqualTo(5)
        assertThat(habit.getBestStreak()).isEqualTo(5)
    }

    @Test
    fun `sequencia atual nao quebra se hoje ainda nao foi feito mas ontem foi`() {
        val habit = yesNoHabit(*dailyCheckIns(startDaysAgo = 3, endDaysAgo = 1))

        assertThat(habit.getCurrentStreak(today)).isEqualTo(3)
    }

    @Test
    fun `sequencia atual e zero se o ultimo check-in foi anteontem`() {
        val habit = yesNoHabit(*dailyCheckIns(startDaysAgo = 4, endDaysAgo = 2))

        assertThat(habit.getCurrentStreak(today)).isEqualTo(0)
        assertThat(habit.getBestStreak()).isEqualTo(3)
    }

    @Test
    fun `falhar ontem quebra a sequencia atual mas a melhor mantem-se`() {
        // 4 dias seguidos (há 5, 4, 3 e 2 dias), falha ontem, volta a fazer hoje
        val habit = yesNoHabit(*dailyCheckIns(startDaysAgo = 5, endDaysAgo = 2), today)

        assertThat(habit.getCurrentStreak(today)).isEqualTo(1)
        assertThat(habit.getBestStreak()).isEqualTo(4)
    }

    @Test
    fun `melhor sequencia escolhe o maior de varios blocos`() {
        val habit = yesNoHabit(
            *dailyCheckIns(startDaysAgo = 20, endDaysAgo = 19), // bloco de 2
            *dailyCheckIns(startDaysAgo = 15, endDaysAgo = 10), // bloco de 6
            *dailyCheckIns(startDaysAgo = 2, endDaysAgo = 0)    // bloco de 3, atual
        )

        assertThat(habit.getCurrentStreak(today)).isEqualTo(3)
        assertThat(habit.getBestStreak()).isEqualTo(6)
    }

    @Test
    fun `varios check-ins no mesmo dia contam como um so dia`() {
        val habit = yesNoHabit(today, today + 1_000, today + 60_000, daysBefore(today, 1))

        assertThat(habit.getCurrentStreak(today)).isEqualTo(2)
        assertThat(habit.getBestStreak()).isEqualTo(2)
    }

    @Test
    fun `ordem dos check-ins na lista nao altera o resultado`() {
        val ordered = dailyCheckIns(startDaysAgo = 3, endDaysAgo = 0)
        val habit = yesNoHabit(*ordered.reversedArray())

        assertThat(habit.getCurrentStreak(today)).isEqualTo(4)
        assertThat(habit.getBestStreak()).isEqualTo(4)
    }

    // ---------- Hábitos quantitativos ----------

    @Test
    fun `habito quantitativo com progresso abaixo do objetivo nao conta`() {
        // objetivo 3: hoje só 2, ontem 3, anteontem 3
        val habit = quantitativeHabit(
            goal = 3,
            today, today + 1_000,
            *LongArray(3) { daysBefore(today, 1) + it },
            *LongArray(3) { daysBefore(today, 2) + it }
        )

        // hoje não conta, mas ainda não quebra: a sequência vem de ontem
        assertThat(habit.getCurrentStreak(today)).isEqualTo(2)
        assertThat(habit.getBestStreak()).isEqualTo(2)
    }

    @Test
    fun `habito quantitativo sem nenhum dia completo tem sequencias a zero`() {
        val habit = quantitativeHabit(
            goal = 5,
            today, today + 1_000,
            daysBefore(today, 1), daysBefore(today, 1) + 1_000
        )

        assertThat(habit.getCurrentStreak(today)).isEqualTo(0)
        assertThat(habit.getBestStreak()).isEqualTo(0)
    }

    @Test
    fun `habito quantitativo conta dias que atingem ou ultrapassam o objetivo`() {
        val habit = quantitativeHabit(
            goal = 2,
            *LongArray(2) { today + it },                 // exatamente o objetivo
            *LongArray(4) { daysBefore(today, 1) + it }   // acima do objetivo
        )

        assertThat(habit.getCurrentStreak(today)).isEqualTo(2)
        assertThat(habit.getBestStreak()).isEqualTo(2)
    }

    @Test
    fun `dia abaixo do objetivo no meio parte a melhor sequencia`() {
        val habit = quantitativeHabit(
            goal = 2,
            *LongArray(2) { daysBefore(today, 4) + it },
            *LongArray(2) { daysBefore(today, 3) + it },
            daysBefore(today, 2),                         // só 1 de 2
            *LongArray(2) { daysBefore(today, 1) + it },
            *LongArray(2) { today + it }
        )

        assertThat(habit.getCurrentStreak(today)).isEqualTo(2)
        assertThat(habit.getBestStreak()).isEqualTo(2)
    }

    // ---------- Viragens de mês e de ano ----------

    @Test
    fun `sequencia continua na viragem de um mes de 31 dias`() {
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
    fun `sequencia continua na viragem de fevereiro em ano comum`() {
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
    fun `sequencia continua na viragem de fevereiro em ano bissexto`() {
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
    fun `ontem conta para a sequencia atual no primeiro dia do mes`() {
        val now = dayAt(2026, Calendar.MAY, 1)
        val habit = yesNoHabit(dayAt(2026, Calendar.APRIL, 29), dayAt(2026, Calendar.APRIL, 30))

        assertThat(habit.getCurrentStreak(now)).isEqualTo(2)
    }

    @Test
    fun `sequencia continua na viragem de ano comum`() {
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
    fun `falhar 31 de dezembro de ano comum quebra a sequencia`() {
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
    fun `sequencia continua na viragem de um ano bissexto`() {
        // 2024 foi bissexto: 31 de dezembro é o dia 366 do ano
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
    fun `falhar 31 de dezembro de um ano bissexto quebra a sequencia`() {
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
    fun `progresso de dias diferentes nao se soma na viragem de um ano bissexto`() {
        // objetivo 2: um registo a 31/12/2024 e outro a 01/01/2025, nenhum dia completo
        val now = dayAt(2025, Calendar.JANUARY, 1)
        val habit = quantitativeHabit(goal = 2, dayAt(2024, Calendar.DECEMBER, 31), now)

        assertThat(habit.getCurrentStreak(now)).isEqualTo(0)
        assertThat(habit.getBestStreak()).isEqualTo(0)
    }

    // ---------- dayIndex (também usado na barra semanal da lista de hábitos) ----------

    @Test
    fun `numero do dia avanca 1 em cada dia incluindo 31 de dezembro de ano bissexto`() {
        val days = listOf(
            dayAt(2024, Calendar.DECEMBER, 30),
            dayAt(2024, Calendar.DECEMBER, 31),
            dayAt(2025, Calendar.JANUARY, 1),
            dayAt(2025, Calendar.JANUARY, 2)
        ).map { dayIndex(it) }

        assertThat(days.zipWithNext { a, b -> b - a }).containsExactly(1L, 1L, 1L)
    }

    @Test
    fun `inicio e fim do mesmo dia tem o mesmo numero do dia`() {
        val morning = dayAt(2026, Calendar.MARCH, 29, hour = 0)                     // dia da mudança para a hora de verão
        val night = dayAt(2026, Calendar.MARCH, 29, hour = 23) + 59 * 60 * 1000L    // 23:59

        assertThat(dayIndex(morning)).isEqualTo(dayIndex(night))
        assertThat(dayIndex(night + 60 * 1000L)).isEqualTo(dayIndex(morning) + 1)   // 00:00 do dia seguinte
    }
}
