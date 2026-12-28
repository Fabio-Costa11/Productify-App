package com.fjvc.productify

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface CompletedTaskDao {
    @Insert(onConflict = OnConflictStrategy.Companion.REPLACE)
    suspend fun insert(completedTask: CompletedTask)

    @Delete
    suspend fun delete(completedTask: CompletedTask)

    @Query("DELETE FROM completed_tasks")
    suspend fun clearHistory()

    @Query("SELECT * FROM completed_tasks ORDER BY completionDate DESC")
    fun getAllCompletedTasks(): LiveData<List<CompletedTask>>

    /** Tira a tarefa da tabela das tarefas por fazer; usado por [completeTask], dentro da mesma transação. */
    @Delete
    suspend fun deleteTask(task: Task)

    /**
     * Conclui a tarefa numa só transação: entra no histórico (mesmo id e título) e sai da lista.
     * Se um dos passos falhar, nenhum fica gravado (a tarefa não desaparece sem ir para o histórico).
     */
    @Transaction
    suspend fun completeTask(task: Task) {
        insert(CompletedTask(id = task.id, title = task.title))
        deleteTask(task)
    }
}
