package com.fjvc.productify

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CompletedTaskDaoTest : DatabaseTest() {

    private lateinit var completedTaskDao: CompletedTaskDao

    private val older = CompletedTask(id = "d1", title = "Pagar renda", completionDate = 1_767_225_600_000L)
    private val newer = CompletedTask(id = "d2", title = "Ligar ao médico", completionDate = 1_767_312_000_000L)
    private val newest = CompletedTask(id = "d3", title = "Enviar relatório", completionDate = 1_767_398_400_000L)

    @Before
    fun setUp() {
        completedTaskDao = db.completedTaskDao()
    }

    @Test
    fun inserir_e_ler_tarefa_concluida_com_todos_os_campos() = runTest {
        completedTaskDao.insert(older)

        assertThat(completedTaskDao.getAllCompletedTasks().getOrAwaitValue()).containsExactly(older)
    }

    @Test
    fun historico_vem_da_mais_recente_para_a_mais_antiga() = runTest {
        completedTaskDao.insert(newer)
        completedTaskDao.insert(older)
        completedTaskDao.insert(newest)

        val ids = completedTaskDao.getAllCompletedTasks().getOrAwaitValue().map { it.id }

        assertThat(ids).containsExactly("d3", "d2", "d1").inOrder()
    }

    @Test
    fun apagar_uma_tarefa_do_historico_remove_so_essa() = runTest {
        listOf(older, newer, newest).forEach { completedTaskDao.insert(it) }

        completedTaskDao.delete(newer)

        assertThat(completedTaskDao.getAllCompletedTasks().getOrAwaitValue()).containsExactly(newest, older).inOrder()
    }

    @Test
    fun limpar_historico_apaga_todas_as_tarefas_concluidas() = runTest {
        listOf(older, newer, newest).forEach { completedTaskDao.insert(it) }

        completedTaskDao.clearHistory()

        assertThat(completedTaskDao.getAllCompletedTasks().getOrAwaitValue()).isEmpty()
    }

    @Test
    fun limpar_historico_nao_mexe_nas_tarefas_por_fazer() = runTest {
        val pending = Task(id = "t1", title = "Por fazer", priority = Priority.MEDIUM)
        db.taskDao().insert(pending)
        completedTaskDao.insert(older)

        completedTaskDao.clearHistory()

        assertThat(db.taskDao().getAllTasks().getOrAwaitValue()).containsExactly(pending)
    }

    @Test
    fun concluir_tarefa_como_no_view_model_passa_a_do_quadro_para_o_historico() = runTest {
        // Mesma sequência de TaskViewModel.completeTask(): grava no histórico e apaga a tarefa
        val task = Task(id = "t1", title = "Enviar fatura", priority = Priority.HIGH)
        db.taskDao().insert(task)

        completedTaskDao.insert(CompletedTask(id = task.id, title = task.title, completionDate = 1_767_398_400_000L))
        db.taskDao().delete(task)

        assertThat(db.taskDao().getAllTasks().getOrAwaitValue()).isEmpty()
        val history = completedTaskDao.getAllCompletedTasks().getOrAwaitValue()
        assertThat(history.map { it.id to it.title }).containsExactly("t1" to "Enviar fatura")
    }
}
