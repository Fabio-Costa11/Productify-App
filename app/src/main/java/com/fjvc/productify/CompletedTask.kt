package com.fjvc.productify

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Entity(tableName = "completed_tasks")
data class CompletedTask(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val completionDate: Long = System.currentTimeMillis()
) {
    fun getFormattedDate(): String {
        val date = Date(completionDate)
        val format = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        return format.format(date)
    }
}