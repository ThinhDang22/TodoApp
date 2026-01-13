package com.example.todoapp.data

import kotlinx.coroutines.flow.Flow

class TaskRepository(private val dao: TaskDao) {

    fun observeAll(): Flow<List<Task>> = dao.observeAll()

    suspend fun upsert(task: Task): Long = dao.upsert(task)

    suspend fun delete(task: Task) = dao.delete(task)

    suspend fun deleteAll() = dao.deleteAll()
}
