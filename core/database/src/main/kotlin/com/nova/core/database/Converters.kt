package com.nova.core.database

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromStringList(value: List<String>?): String? = value?.joinToString("\u001F")

    @TypeConverter
    fun toStringList(value: String?): List<String>? = value?.split("\u001F")?.filter { it.isNotEmpty() }
}
