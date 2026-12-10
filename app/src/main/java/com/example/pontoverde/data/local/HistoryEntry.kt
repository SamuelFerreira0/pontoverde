package com.example.pontoverde.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "historico", indices = [Index("userId")])
data class HistoryEntry(
    @PrimaryKey val id: String,
    val userId: String,
    val residuo: String,
    val ecoponto: String,
    val dataMillis: Long,
    val sincronizado: Boolean,
)
