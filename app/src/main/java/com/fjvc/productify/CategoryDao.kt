package com.fjvc.productify

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface CategoryDao {
    @Insert(onConflict = OnConflictStrategy.Companion.REPLACE)
    suspend fun insert(category: Category)

    @Delete
    suspend fun delete(category: Category)

    // LOCALIZED: ordem alfabética da língua do telemóvel ("estudos" e "Ócio" antes de "Trabalho")
    @Query("SELECT * FROM categories ORDER BY name COLLATE LOCALIZED ASC")
    fun getAllCategories(): LiveData<List<Category>>
}