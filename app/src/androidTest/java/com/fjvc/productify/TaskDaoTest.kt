package com.fjvc.productify

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaskDaoTest : DatabaseTest() {

    private lateinit var taskDao: TaskDao

    private val report = Task(
        id = "t1", title = "Relatório", priority = Priority.HIGH,
        creationDate = 1_767_225_600_000L, dueDate = 1_767_830_400_000L
    )
    private val shopping = Task(id = "t2", title = "Compras", priority = Priority.LOW, creationDate = 1_767_312_000_000L)

    @Before
    fun setUp() {
        taskDao = db.taskDao()
    }

    @Test
    fun base_de_dados_nova_nao_tem_tarefas() {
        assertThat(taskDao.getAllTasks().getOrAwaitValue()).isEmpty()
    }

    @Test
    fun inserir_e_ler_todas_as_tarefas() = runTest {
        taskDao.insert(report)
        taskDao.insert(shopping)

        assertThat(taskDao.getAllTasks().getOrAwaitValue()).containsExactly(report, shopping)
    }

    @Test
    fun ler_tarefa_por_id_devolve_todos_os_campos() = runTest {
        taskDao.insert(report)
        taskDao.insert(shopping)

        val read = taskDao.getTaskById("t1").getOrAwaitValue()

        // data class: compara id, título, prioridade (via Converters), categoria, criação e prazo
        assertThat(read).isEqualTo(report)
    }

    @Test
    fun tarefa_sem_prazo_e_sem_categoria_guarda_nulos() = runTest {
        taskDao.insert(shopping)

        val read = taskDao.getTaskById("t2").getOrAwaitValue()

        assertThat(read.dueDate).isNull()
        assertThat(read.categoryId).isNull()
    }

    @Test
    fun tarefa_inexistente_por_id_emite_null() {
        // O tipo em Kotlin é LiveData<Task>, mas o Room emite null; o EditTaskActivity já trata esse caso.
        val read: Task? = taskDao.getTaskById("nao-existe").getOrAwaitValue()

        assertThat(read).isNull()
    }

    @Test
    fun atualizar_tarefa_muda_os_campos() = runTest {
        taskDao.insert(report)
        val edited = report.copy(title = "Relatório final", priority = Priority.MEDIUM, dueDate = null)

        taskDao.update(edited)

        assertThat(taskDao.getTaskById("t1").getOrAwaitValue()).isEqualTo(edited)
        assertThat(taskDao.getAllTasks().getOrAwaitValue()).hasSize(1)
    }

    @Test
    fun atualizar_tarefa_inexistente_nao_a_cria() = runTest {
        taskDao.update(report)

        assertThat(taskDao.getAllTasks().getOrAwaitValue()).isEmpty()
    }

    @Test
    fun apagar_tarefa_remove_so_essa() = runTest {
        taskDao.insert(report)
        taskDao.insert(shopping)

        taskDao.delete(report)

        assertThat(taskDao.getAllTasks().getOrAwaitValue()).containsExactly(shopping)
    }

    @Test
    fun inserir_com_o_mesmo_id_substitui_a_tarefa() = runTest {
        taskDao.insert(report)

        taskDao.insert(report.copy(title = "Substituída"))

        val all = taskDao.getAllTasks().getOrAwaitValue()
        assertThat(all).hasSize(1)
        assertThat(all.single().title).isEqualTo("Substituída")
    }

    @Test
    fun lista_de_tarefas_observada_atualiza_depois_de_inserir() = runTest {
        val liveTasks = taskDao.getAllTasks()
        assertThat(liveTasks.getOrAwaitValue()).isEmpty()

        taskDao.insert(report)

        assertThat(liveTasks.awaitValue { it.isNotEmpty() }).containsExactly(report)
    }

    @Test
    fun todas_as_prioridades_fazem_ida_e_volta_na_base_de_dados() = runTest {
        Priority.entries.forEachIndexed { i, priority ->
            taskDao.insert(Task(id = "p$i", title = priority.name, priority = priority))
        }

        val read = taskDao.getAllTasks().getOrAwaitValue().associate { it.title to it.priority }

        assertThat(read).containsExactly("HIGH", Priority.HIGH, "MEDIUM", Priority.MEDIUM, "LOW", Priority.LOW)
    }
}
