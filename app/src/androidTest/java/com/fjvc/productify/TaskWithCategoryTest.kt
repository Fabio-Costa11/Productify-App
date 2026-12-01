package com.fjvc.productify

import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Task -> category relationship: the foreign key Task.categoryId (ON DELETE SET NULL)
 * and the TaskWithCategory list the app builds from the two tables.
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

    /** What the task list shows: TaskWithCategory built from what is in the database. */
    private fun tasksWithCategoryFromDatabase(): List<TaskWithCategory> =
        filterAndSortTasks(
            tasks = taskDao.getAllTasks().getOrAwaitValue(),
            categories = categoryDao.getAllCategories().getOrAwaitValue(),
            filter = null,
            sortOrder = SortOrder.BY_PRIORITY
        )

    @Test
    fun tasksReadFromDatabase_showCategoryName() = runTest {
        insertAll()

        val result = tasksWithCategoryFromDatabase().associate { it.task.id to it.categoryName }

        assertThat(result).containsExactly("t1", "Trabalho", "t2", "Casa", "t3", "Sem Categoria")
    }

    @Test
    fun deleteCategory_leavesTasksWithoutCategoryButDoesNotDeleteThem() = runTest {
        insertAll()

        categoryDao.delete(work)

        val reportNow = taskDao.getTaskById("t1").getOrAwaitValue()
        assertThat(reportNow.categoryId).isNull()                         // ON DELETE SET NULL
        assertThat(taskDao.getAllTasks().getOrAwaitValue()).hasSize(3)     // no task deleted
        assertThat(taskDao.getTaskById("t2").getOrAwaitValue().categoryId).isEqualTo(home.id)
    }

    @Test
    fun afterCategoryDeleted_taskShowsNoCategoryLabel() = runTest {
        insertAll()

        categoryDao.delete(work)

        val names = tasksWithCategoryFromDatabase().associate { it.task.id to it.categoryName }
        assertThat(names["t1"]).isEqualTo("Sem Categoria")
        assertThat(names["t2"]).isEqualTo("Casa")
    }

    @Test
    fun insertTaskWithNonexistentCategory_isRejected() = runTest {
        val orphan = Task(id = "t9", title = "Órfã", priority = Priority.LOW, categoryId = "nao-existe")

        val error = runCatching { taskDao.insert(orphan) }.exceptionOrNull()

        assertThat(error).isInstanceOf(SQLiteConstraintException::class.java)
        assertThat(taskDao.getAllTasks().getOrAwaitValue()).isEmpty()
    }

    @Test
    fun reinsertExistingCategory_doesNotRemoveCategoryFromTasks() = runTest {
        insertAll()

        // Saving a category that already exists again (same id, for example to rename it).
        // If the DAO rejects the save, that is fine; what must not happen is the task losing its category.
        runCatching { categoryDao.insert(work.copy(name = "Emprego")) }

        assertThat(taskDao.getTaskById("t1").getOrAwaitValue().categoryId).isEqualTo(work.id)
        assertThat(taskDao.getAllTasks().getOrAwaitValue()).hasSize(3)
    }

    @Test
    fun editCategoryName_keepsTasksAndShowsNewName() = runTest {
        insertAll()

        categoryDao.update(work.copy(name = "Emprego"))

        assertThat(taskDao.getTaskById("t1").getOrAwaitValue().categoryId).isEqualTo(work.id)
        val names = tasksWithCategoryFromDatabase().associate { it.task.id to it.categoryName }
        assertThat(names["t1"]).isEqualTo("Emprego")
    }

    @Test
    fun changeTaskCategory_updatesDisplayedName() = runTest {
        insertAll()

        taskDao.update(report.copy(categoryId = home.id))

        val names = tasksWithCategoryFromDatabase().associate { it.task.id to it.categoryName }
        assertThat(names["t1"]).isEqualTo("Casa")
    }
}
