package com.fjvc.productify

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HabitDaoTest : DatabaseTest() {

    private lateinit var habitDao: HabitDao

    private val reading = Habit(
        id = "h1", name = "Ler",
        checkIns = listOf(1_767_225_600_000L, 1_767_312_000_000L),
        type = HabitType.YES_NO, frequency = HabitFrequency.DAILY, goal = 1
    )
    private val water = Habit(
        id = "h2", name = "Beber água",
        checkIns = List(8) { 1_767_312_000_000L + it * 60_000L },
        type = HabitType.QUANTITATIVE, frequency = HabitFrequency.WEEKLY, goal = 8
    )

    @Before
    fun setUp() {
        habitDao = db.habitDao()
    }

    @Test
    fun inserir_e_ler_habito_por_id_com_todos_os_campos() = runTest {
        habitDao.insert(reading)
        habitDao.insert(water)

        // check-ins (List<Long> via Converters), tipo, frequência e objetivo
        assertThat(habitDao.getHabitById("h1")).isEqualTo(reading)
        assertThat(habitDao.getHabitById("h2")).isEqualTo(water)
    }

    @Test
    fun habito_inexistente_por_id_devolve_null() = runTest {
        habitDao.insert(reading)

        assertThat(habitDao.getHabitById("nao-existe")).isNull()
    }

    @Test
    fun habito_sem_check_ins_guarda_lista_vazia() = runTest {
        habitDao.insert(Habit(id = "h3", name = "Meditar"))

        assertThat(habitDao.getHabitById("h3")!!.checkIns).isEmpty()
    }

    @Test
    fun habito_com_um_ano_de_check_ins_faz_ida_e_volta() = runTest {
        val manyCheckIns = List(365) { 1_735_689_600_000L + it * 86_400_000L }
        habitDao.insert(reading.copy(checkIns = manyCheckIns))

        assertThat(habitDao.getHabitById("h1")!!.checkIns).containsExactlyElementsIn(manyCheckIns).inOrder()
    }

    @Test
    fun atualizar_habito_guarda_novos_check_ins_e_objetivo() = runTest {
        habitDao.insert(water)
        val updated = water.copy(checkIns = water.checkIns + 1_767_398_400_000L, goal = 10)

        habitDao.update(updated)

        assertThat(habitDao.getHabitById("h2")).isEqualTo(updated)
    }

    @Test
    fun apagar_habito_remove_so_esse() = runTest {
        habitDao.insert(reading)
        habitDao.insert(water)

        habitDao.delete(reading)

        assertThat(habitDao.getHabitById("h1")).isNull()
        assertThat(habitDao.getAllHabits().getOrAwaitValue()).containsExactly(water)
    }

    @Test
    fun inserir_com_o_mesmo_id_substitui_o_habito() = runTest {
        habitDao.insert(reading)

        habitDao.insert(reading.copy(name = "Ler 20 páginas"))

        val all = habitDao.getAllHabits().getOrAwaitValue()
        assertThat(all).hasSize(1)
        assertThat(all.single().name).isEqualTo("Ler 20 páginas")
    }

    @Test
    fun lista_de_habitos_vem_ordenada_por_nome() = runTest {
        listOf("Correr", "Alongar", "Ler", "Beber").forEachIndexed { i, name ->
            habitDao.insert(Habit(id = "h$i", name = name))
        }

        val names = habitDao.getAllHabits().getOrAwaitValue().map { it.name }

        assertThat(names).containsExactly("Alongar", "Beber", "Correr", "Ler").inOrder()
    }

    @Test
    fun lista_de_habitos_ordena_minusculas_e_acentos_como_em_portugues() = runTest {
        // Nomes reais numa app em português: com acento inicial e escritos em minúsculas
        listOf("Correr", "Água", "ler", "Beber chá").forEachIndexed { i, name ->
            habitDao.insert(Habit(id = "h$i", name = name))
        }

        val names = habitDao.getAllHabits().getOrAwaitValue().map { it.name }

        assertThat(names).containsExactly("Água", "Beber chá", "Correr", "ler").inOrder()
    }

    @Test
    fun lista_de_habitos_observada_atualiza_depois_de_um_check_in() = runTest {
        habitDao.insert(reading)
        val liveHabits = habitDao.getAllHabits()
        assertThat(liveHabits.getOrAwaitValue().single().checkIns).hasSize(2)

        habitDao.update(reading.copy(checkIns = reading.checkIns + 1_767_398_400_000L))

        val updated = liveHabits.awaitValue { it.single().checkIns.size == 3 }
        assertThat(updated.single().checkIns.last()).isEqualTo(1_767_398_400_000L)
    }
}
