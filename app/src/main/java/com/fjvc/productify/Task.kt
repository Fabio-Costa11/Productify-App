package com.fjvc.productify

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class Priority {
    HIGH, MEDIUM, LOW
}

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["categoryId"])]
)
@TypeConverters(Converters::class)
data class Task(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val priority: Priority,
    val categoryId: String? = null,
    val creationDate: Long = System.currentTimeMillis(),
    val dueDate: Long? = null, // Novo campo para o prazo
    /** Lembrete às 09:00 do dia do prazo; fica guardado para ser reagendado depois de reiniciar o telemóvel. */
    @ColumnInfo(defaultValue = "0")
    val hasReminder: Boolean = false
) {
    fun getFormattedDate(): String {
        val date = Date(creationDate)
        val format = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        return format.format(date)
    }
}