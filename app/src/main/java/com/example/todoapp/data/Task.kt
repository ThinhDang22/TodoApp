package com.example.todoapp.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val dueAt: Long? = null,
    val priority: Int = 1, // 1..3
    val isDone: Boolean = false
) : Serializable
