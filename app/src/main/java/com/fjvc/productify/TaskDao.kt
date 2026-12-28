package com.fjvc.productify

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: Task)

    /** Devolve o número de linhas alteradas: 0 se a tarefa já não existir (ex.: concluída entretanto pelo widget). */
    @Update
    suspend fun update(task: Task): Int

    @Delete
    suspend fun delete(task: Task)

    @Query("SELECT * FROM tasks")
    fun getAllTasks(): LiveData<List<Task>>

    @Query("SELECT * FROM tasks WHERE id = :taskId")
    fun getTaskById(taskId: String): LiveData<Task>

    /** Tarefas com lembrete e prazo; o BootReceiver volta a agendá-las depois de o telemóvel reiniciar. */
    @Query("SELECT * FROM tasks WHERE hasReminder = 1 AND dueDate IS NOT NULL")
    suspend fun getTasksWithReminder(): List<Task>

    /** Tarefas por fazer (as que não estão no histórico de concluídas); o widget "Hoje" lê-as fora da thread principal. */
    @Query("SELECT * FROM tasks WHERE id NOT IN (SELECT id FROM completed_tasks)")
    suspend fun getPendingTasks(): List<Task>

    /** Leitura única de uma tarefa (null se já não existir), para ações fora de um ecrã, como concluir a partir do widget. */
    @Query("SELECT * FROM tasks WHERE id = :taskId")
    suspend fun findTaskById(taskId: String): Task?

    /** Emite a lista sempre que a tabela das tarefas muda (inserir, editar, concluir, apagar); usado para atualizar o widget. */
    @Query("SELECT * FROM tasks")
    fun observeAllTasks(): Flow<List<Task>>
}
