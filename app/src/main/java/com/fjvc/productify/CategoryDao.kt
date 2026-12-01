package com.fjvc.productify

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface CategoryDao {
    // ABORT e não REPLACE: o REPLACE apaga a linha antiga e volta a inseri-la, e o ON DELETE SET NULL
    // da chave estrangeira em Task tirava a categoria às tarefas. Uma categoria nova tem sempre um id novo.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: Category)

    // Para editar uma categoria que já existe (por exemplo, mudar o nome) sem mexer nas tarefas.
    @Update
    suspend fun update(category: Category)

    @Delete
    suspend fun delete(category: Category)

    // LOCALIZED: ordem alfabética da língua do telemóvel ("estudos" e "Ócio" antes de "Trabalho")
    @Query("SELECT * FROM categories ORDER BY name COLLATE LOCALIZED ASC")
    fun getAllCategories(): LiveData<List<Category>>
}