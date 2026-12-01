package com.fjvc.productify

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class Converters {
    // For List<Long>
    @TypeConverter
    fun fromTimestampList(value: String?): List<Long>? {
        if (value == null) return null
        val listType = object : TypeToken<List<Long>>() {}.type
        return Gson().fromJson(value, listType)
    }

    @TypeConverter
    fun toTimestampList(list: List<Long>?): String? {
        if (list == null) return null
        return Gson().toJson(list)
    }

    // For Priority Enum
    @TypeConverter
    fun fromPriority(priority: Priority?): String? {
        return priority?.name
    }

    @TypeConverter
    fun toPriority(priority: String?): Priority? {
        return priority?.let { Priority.valueOf(it) }
    }
}