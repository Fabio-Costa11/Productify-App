package com.fjvc.productify

import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Relação tarefa -> categoria: a chave estrangeira Task.categoryId (ON DELETE SET NULL)
 * e a lista TaskWithCategory que a app monta a partir das duas tabelas.
 */
@RunWith(AndroidJUnit4::class)
class TaskWithCategoryTest : DatabaseTest() {

    private lateinit var taskDao: TaskDao
    private lateinit var categoryDao: CategoryDao

    private val work = Category(id = "c1", name = "Trabalho")
    private val home = Category(id = "c2", name = "Casa")

    private val report = Task(id = "t1", title = "Relatório", priority = Priority.HIGH, categoryId = work.id, creationDate = 3)
    private val shopping = Task(id = "t2", title = "Compras", priority = Priority.LOW, categoryId = home.id, creationDate = 2)
    private val email = Task(id = "t3", title = "Emails", priority = Priority.MEDIUM, categoryId = null, creationDate = 1)

    @Before
    fun setUp() {
        taskDao = db.taskDao()
        categoryDao = db.categoryDao()
    }

    private suspend fun insertAll() {
        categoryDao.insert(work)
        categoryDao.insert(home)
        listOf(report, shopping, email).forEach { taskDao.insert(it) }
    }

    /** O que a lista de tarefas mostra: TaskWithCategory montado a partir do que está na base de dados. */
    private fun tasksWithCategoryFromDatabase(): List<TaskWithCategory> =
        filterAndSortTasks(
            tasks = taskDao.getAllTasks().getOrAwaitValue(),
            categories = categoryDao.getAllCategories().getOrAwaitValue(),
            filter = null,
            sortOrder = SortOrder.BY_PRIORITY
        )

    @Test
    fun tarefas_lidas_da_base_de_dados_mostram_o_nome_da_categoria() = runTest {
        insertAll()

        val result = tasksWithCategoryFromDatabase().associate { it.task.id to it.categoryName }

        assertThat(result).containsExactly("t1", "Trabalho", "t2", "Casa", "t3", "Sem Categoria")
    }

    @Test
    fun apagar_categoria_deixa_as_tarefas_sem_categoria_mas_nao_as_apaga() = runTest {
        insertAll()

        categoryDao.delete(work)

        val reportNow = taskDao.getTaskById("t1").getOrAwaitValue()
        assertThat(reportNow.categoryId).isNull()                         // ON DELETE SET NULL
        assertThat(taskDao.getAllTasks().getOrAwaitValue()).hasSize(3)     // nenhuma tarefa apagada
        assertThat(taskDao.getTaskById("t2").getOrAwaitValue().categoryId).isEqualTo(home.id)
    }

    @Test
    fun depois_de_apagar_a_categoria_a_tarefa_mostra_sem_categoria() = runTest {
        insertAll()

        categoryDao.delete(work)

        val names = tasksWithCategoryFromDatabase().associate { it.task.id to it.categoryName }
        assertThat(names["t1"]).isEqualTo("Sem Categoria")
        assertThat(names["t2"]).isEqualTo("Casa")
    }

    @Test
    fun inserir_tarefa_com_categoria_inexistente_e_rejeitado() = runTest {
        val orphan = Task(id = "t9", title = "Órfã", priority = Priority.LOW, categoryId = "nao-existe")

        val error = runCatching { taskDao.insert(orphan) }.exceptionOrNull()

        assertThat(error).isInstanceOf(SQLiteConstraintException::class.java)
        assertThat(taskDao.getAllTasks().getOrAwaitValue()).isEmpty()
    }

    @Test
    fun voltar_a_inserir_uma_categoria_existente_nao_tira_a_categoria_as_tarefas() = runTest {
        insertAll()

        // Gravar de novo uma categoria que já existe (mesmo id, por exemplo para a renomear).
        // Se o DAO recusar a gravação, aceita-se; o que não pode acontecer é a tarefa perder a categoria.
        runCatching { categoryDao.insert(work.copy(name = "Emprego")) }

        assertThat(taskDao.getTaskById("t1").getOrAwaitValue().categoryId).isEqualTo(work.id)
        assertThat(taskDao.getAllTasks().getOrAwaitValue()).hasSize(3)
    }

    @Test
    fun editar_o_nome_da_categoria_mantem_as_tarefas_e_mostra_o_nome_novo() = runTest {
        insertAll()

        categoryDao.update(work.copy(name = "Emprego"))

        assertThat(taskDao.getTaskById("t1").getOrAwaitValue().categoryId).isEqualTo(work.id)
        val names = tasksWithCategoryFromDatabase().associate { it.task.id to it.categoryName }
        assertThat(names["t1"]).isEqualTo("Emprego")
    }

    @Test
    fun mudar_a_categoria_de_uma_tarefa_atualiza_o_nome_mostrado() = runTest {
        insertAll()

        taskDao.update(report.copy(categoryId = home.id))

        val names = tasksWithCategoryFromDatabase().associate { it.task.id to it.categoryName }
        assertThat(names["t1"]).isEqualTo("Casa")
    }
}
