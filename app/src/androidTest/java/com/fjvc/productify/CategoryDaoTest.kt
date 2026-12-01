package com.fjvc.productify

import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoryDaoTest : DatabaseTest() {

    private lateinit var categoryDao: CategoryDao

    private val work = Category(id = "c1", name = "Trabalho")
    private val home = Category(id = "c2", name = "Casa")

    @Before
    fun setUp() {
        categoryDao = db.categoryDao()
    }

    @Test
    fun inserir_e_ler_categorias() = runTest {
        categoryDao.insert(work)
        categoryDao.insert(home)

        assertThat(categoryDao.getAllCategories().getOrAwaitValue()).containsExactly(work, home)
    }

    @Test
    fun apagar_categoria_remove_so_essa() = runTest {
        categoryDao.insert(work)
        categoryDao.insert(home)

        categoryDao.delete(work)

        assertThat(categoryDao.getAllCategories().getOrAwaitValue()).containsExactly(home)
    }

    @Test
    fun inserir_com_um_id_que_ja_existe_e_rejeitado_e_mantem_a_categoria() = runTest {
        categoryDao.insert(work)

        val error = runCatching { categoryDao.insert(work.copy(name = "Emprego")) }.exceptionOrNull()

        assertThat(error).isInstanceOf(SQLiteConstraintException::class.java)
        assertThat(categoryDao.getAllCategories().getOrAwaitValue()).containsExactly(work)
    }

    @Test
    fun atualizar_categoria_muda_o_nome() = runTest {
        categoryDao.insert(work)
        categoryDao.insert(home)

        categoryDao.update(work.copy(name = "Emprego"))

        assertThat(categoryDao.getAllCategories().getOrAwaitValue())
            .containsExactly(Category("c1", "Emprego"), home)
    }

    @Test
    fun atualizar_categoria_inexistente_nao_a_cria() = runTest {
        categoryDao.update(work)

        assertThat(categoryDao.getAllCategories().getOrAwaitValue()).isEmpty()
    }

    @Test
    fun lista_de_categorias_vem_ordenada_por_nome() = runTest {
        listOf("Trabalho", "Estudos", "Casa", "Pessoal").forEachIndexed { i, name ->
            categoryDao.insert(Category(id = "c$i", name = name))
        }

        val names = categoryDao.getAllCategories().getOrAwaitValue().map { it.name }

        assertThat(names).containsExactly("Casa", "Estudos", "Pessoal", "Trabalho").inOrder()
    }

    @Test
    fun lista_de_categorias_ordena_minusculas_e_acentos_como_em_portugues() = runTest {
        listOf("Trabalho", "Ócio", "estudos", "Casa").forEachIndexed { i, name ->
            categoryDao.insert(Category(id = "c$i", name = name))
        }

        val names = categoryDao.getAllCategories().getOrAwaitValue().map { it.name }

        assertThat(names).containsExactly("Casa", "estudos", "Ócio", "Trabalho").inOrder()
    }

    @Test
    fun lista_de_categorias_observada_atualiza_depois_de_apagar() = runTest {
        categoryDao.insert(work)
        categoryDao.insert(home)
        val liveCategories = categoryDao.getAllCategories()
        assertThat(liveCategories.getOrAwaitValue()).hasSize(2)

        categoryDao.delete(home)

        assertThat(liveCategories.awaitValue { it.size == 1 }).containsExactly(work)
    }
}
