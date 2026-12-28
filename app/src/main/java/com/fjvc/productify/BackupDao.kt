package com.fjvc.productify

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

/**
 * Leitura e substituição de todos os dados de uma vez, para a cópia de segurança.
 *
 * Fica num DAO à parte para não mexer nos DAOs do resto da app. Não muda o esquema da base de dados.
 */
@Dao
abstract class BackupDao {

    @Query("SELECT * FROM tasks")
    abstract suspend fun getAllTasksOnce(): List<Task>

    @Query("SELECT * FROM categories")
    abstract suspend fun getAllCategoriesOnce(): List<Category>

    @Query("SELECT * FROM habits")
    abstract suspend fun getAllHabitsOnce(): List<Habit>

    @Query("SELECT * FROM completed_tasks")
    abstract suspend fun getAllCompletedTasksOnce(): List<CompletedTask>

    @Query("DELETE FROM tasks")
    abstract suspend fun deleteAllTasks()

    @Query("DELETE FROM categories")
    abstract suspend fun deleteAllCategories()

    @Query("DELETE FROM habits")
    abstract suspend fun deleteAllHabits()

    @Query("DELETE FROM completed_tasks")
    abstract suspend fun deleteAllCompletedTasks()

    // ABORT: ids repetidos ou uma categoria que não existe fazem falhar a transação toda.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun insertTasks(tasks: List<Task>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun insertCategories(categories: List<Category>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun insertHabits(habits: List<Habit>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun insertCompletedTasks(completedTasks: List<CompletedTask>)

    /** Todos os dados, lidos na mesma transação para a cópia ser coerente. */
    @Transaction
    open suspend fun snapshot(): BackupData = BackupData(
        tasks = getAllTasksOnce(),
        categories = getAllCategoriesOnce(),
        habits = getAllHabitsOnce(),
        completedTasks = getAllCompletedTasksOnce()
    )

    /**
     * Apaga tudo e insere [data], numa só transação: se alguma coisa falhar, a base de dados fica como estava.
     * As categorias entram antes das tarefas, por causa da chave estrangeira tasks.categoryId.
     */
    @Transaction
    open suspend fun replaceAll(data: BackupData) {
        deleteAllTasks()
        deleteAllCategories()
        deleteAllHabits()
        deleteAllCompletedTasks()
        insertCategories(data.categories)
        insertTasks(data.tasks)
        insertHabits(data.habits)
        insertCompletedTasks(data.completedTasks)
    }
}
