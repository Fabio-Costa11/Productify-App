package com.fjvc.productify

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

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
}