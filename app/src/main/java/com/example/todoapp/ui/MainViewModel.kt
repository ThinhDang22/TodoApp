package com.example.todoapp.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.todoapp.data.AppDatabase
import com.example.todoapp.data.Task
import com.example.todoapp.data.TaskRepository
import com.example.todoapp.settings.SettingsStore
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Locale

data class UiState(
    val items: List<Task> = emptyList(),
    val query: String = "",
    val filter: FilterMode = FilterMode.ALL,
    val sort: SortMode = SortMode.NEWEST,
    val total: Int = 0,
    val done: Int = 0,
    val active: Int = 0,
    val darkMode: Boolean = false
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = TaskRepository(AppDatabase.get(app).taskDao())
    private val settings = SettingsStore(app)

    private val queryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(FilterMode.ALL)
    private val sortFlow = MutableStateFlow(SortMode.NEWEST)

    val darkMode: StateFlow<Boolean> =
        settings.darkMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val uiState: StateFlow<UiState> = combine(
        repo.observeAll(),
        queryFlow,
        filterFlow,
        sortFlow,
        darkMode
    ) { all, q, f, s, dark ->
        val normalized = q.trim().lowercase(Locale.getDefault())

        val filtered = all
            .asSequence()
            .filter { task ->
                if (normalized.isBlank()) true
                else (task.title + " " + task.notes).lowercase(Locale.getDefault()).contains(normalized)
            }
            .filter { task ->
                when (f) {
                    FilterMode.ALL -> true
                    FilterMode.ACTIVE -> !task.isDone
                    FilterMode.DONE -> task.isDone
                }
            }
            .toList()

        val sorted = when (s) {
            SortMode.NEWEST -> filtered.sortedByDescending { it.createdAt }
            SortMode.DUE_SOON -> filtered.sortedWith(compareBy<Task> { it.dueAt ?: Long.MAX_VALUE }.thenByDescending { it.createdAt })
            SortMode.PRIORITY -> filtered.sortedWith(compareByDescending<Task> { it.priority }.thenByDescending { it.createdAt })
        }

        val doneCount = all.count { it.isDone }
        val activeCount = all.size - doneCount

        UiState(
            items = sorted,
            query = q,
            filter = f,
            sort = s,
            total = all.size,
            done = doneCount,
            active = activeCount,
            darkMode = dark
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    fun setQuery(q: String) { queryFlow.value = q }
    fun setFilter(m: FilterMode) { filterFlow.value = m }
    fun setSort(m: SortMode) { sortFlow.value = m }

    fun toggleDarkMode() = viewModelScope.launch {
        settings.setDarkMode(!darkMode.value)
    }

    fun addTask(title: String, notes: String, dueAt: Long?, priority: Int) = viewModelScope.launch {
        if (title.trim().isBlank()) return@launch
        repo.upsert(Task(title = title.trim(), notes = notes.trim(), dueAt = dueAt, priority = priority))
    }

    fun updateTask(task: Task) = viewModelScope.launch { repo.upsert(task) }

    fun deleteTask(task: Task) = viewModelScope.launch { repo.delete(task) }

    fun deleteAll() = viewModelScope.launch { repo.deleteAll() }
}
