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
    fun insertedCategories_areReadBack() = runTest {
        categoryDao.insert(work)
        categoryDao.insert(home)

        assertThat(categoryDao.getAllCategories().getOrAwaitValue()).containsExactly(work, home)
    }

    @Test
    fun deleteCategory_removesOnlyThatOne() = runTest {
        categoryDao.insert(work)
        categoryDao.insert(home)

        categoryDao.delete(work)

        assertThat(categoryDao.getAllCategories().getOrAwaitValue()).containsExactly(home)
    }

    @Test
    fun insertWithExistingId_isRejectedAndKeepsCategory() = runTest {
        categoryDao.insert(work)

        val error = runCatching { categoryDao.insert(work.copy(name = "Emprego")) }.exceptionOrNull()

        assertThat(error).isInstanceOf(SQLiteConstraintException::class.java)
        assertThat(categoryDao.getAllCategories().getOrAwaitValue()).containsExactly(work)
    }

    @Test
    fun updateCategory_changesName() = runTest {
        categoryDao.insert(work)
        categoryDao.insert(home)

        categoryDao.update(work.copy(name = "Emprego"))

        assertThat(categoryDao.getAllCategories().getOrAwaitValue())
            .containsExactly(Category("c1", "Emprego"), home)
    }

    @Test
    fun updateNonexistentCategory_doesNotCreateIt() = runTest {
        categoryDao.update(work)

        assertThat(categoryDao.getAllCategories().getOrAwaitValue()).isEmpty()
    }

    @Test
    fun categoryList_isSortedByName() = runTest {
        listOf("Trabalho", "Estudos", "Casa", "Pessoal").forEachIndexed { i, name ->
            categoryDao.insert(Category(id = "c$i", name = name))
        }

        val names = categoryDao.getAllCategories().getOrAwaitValue().map { it.name }

        assertThat(names).containsExactly("Casa", "Estudos", "Pessoal", "Trabalho").inOrder()
    }

    @Test
    fun categoryList_sortsLowercaseAndAccentsAsInPortuguese() = runTest {
        listOf("Trabalho", "Ócio", "estudos", "Casa").forEachIndexed { i, name ->
            categoryDao.insert(Category(id = "c$i", name = name))
        }

        val names = categoryDao.getAllCategories().getOrAwaitValue().map { it.name }

        assertThat(names).containsExactly("Casa", "estudos", "Ócio", "Trabalho").inOrder()
    }

    @Test
    fun observedCategoryList_updatesAfterDelete() = runTest {
        categoryDao.insert(work)
        categoryDao.insert(home)
        val liveCategories = categoryDao.getAllCategories()
        assertThat(liveCategories.getOrAwaitValue()).hasSize(2)

        categoryDao.delete(home)

        assertThat(liveCategories.awaitValue { it.size == 1 }).containsExactly(work)
    }
}
