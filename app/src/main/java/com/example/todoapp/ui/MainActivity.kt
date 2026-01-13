package com.example.todoapp.ui

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.inputmethod.EditorInfo
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.example.todoapp.R
import com.example.todoapp.data.Task
import com.example.todoapp.databinding.ActivityMainBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    companion object {
        private const val PREFS = "cleanlist_prefs"
        private const val KEY_THEME = "night_mode" // lưu int MODE_NIGHT_*
    }

    private lateinit var binding: ActivityMainBinding
    private val vm: MainViewModel by viewModels()

    private val adapter = TaskAdapter(
        onToggle = { task -> vm.updateTask(task.copy(isDone = !task.isDone)) },
        onEdit = { task -> TaskEditorBottomSheet.show(supportFragmentManager, task) },
        onDelete = { task -> vm.deleteTask(task) }
    )

    private var lastDeleted: Task? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        applySavedTheme()

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom)
            insets
        }

        setSupportActionBar(binding.topAppBar)

        binding.recyclerView.adapter = adapter

        // Add/edit sheet callbacks
        TaskEditorBottomSheet.onSave = { edited ->
            if (edited.id == 0L) vm.addTask(edited.title, edited.notes, edited.dueAt, edited.priority)
            else vm.updateTask(edited)
        }

        // Quick add
        binding.quickAddInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                quickAdd()
                true
            } else false
        }
        binding.quickAddEndIcon.setOnClickListener { quickAdd() }

        // Filter chips
        binding.filterChipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val id = checkedIds.firstOrNull() ?: R.id.chipAll
            vm.setFilter(
                when (id) {
                    R.id.chipActive -> FilterMode.ACTIVE
                    R.id.chipDone -> FilterMode.DONE
                    else -> FilterMode.ALL
                }
            )
        }

        // Sort chips
        binding.sortChipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val id = checkedIds.firstOrNull() ?: R.id.chipNewest
            vm.setSort(
                when (id) {
                    R.id.chipDue -> SortMode.DUE_SOON
                    R.id.chipPriority -> SortMode.PRIORITY
                    else -> SortMode.NEWEST
                }
            )
        }

        binding.searchInput.addTextChangedListener(SimpleTextWatcher { vm.setQuery(it) })

        binding.fabAdd.setOnClickListener {
            TaskEditorBottomSheet.show(supportFragmentManager, null)
        }

        attachSwipeToDelete(binding.recyclerView)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.uiState.collect { state ->
                    adapter.submitList(state.items)

                    binding.statsTotal.text = state.total.toString()
                    binding.statsActive.text = state.active.toString()
                    binding.statsDone.text = state.done.toString()

                    val isEmpty = state.items.isEmpty()
                    binding.emptyStateGroup.visibility =
                        if (isEmpty) android.view.View.VISIBLE else android.view.View.GONE
                    binding.recyclerView.visibility =
                        if (isEmpty) android.view.View.GONE else android.view.View.VISIBLE
                }
            }
        }
    }

    private fun quickAdd() {
        val text = binding.quickAddInput.text?.toString()?.trim().orEmpty()
        if (text.isBlank()) return
        vm.addTask(title = text, notes = "", dueAt = null, priority = 1)
        binding.quickAddInput.setText("")
    }

    private fun attachSwipeToDelete(rv: RecyclerView) {
        val helper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ) = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val item = adapter.currentList.getOrNull(viewHolder.bindingAdapterPosition)
                if (item != null) {
                    lastDeleted = item
                    vm.deleteTask(item)
                    Snackbar.make(binding.root, getString(R.string.deleted), Snackbar.LENGTH_LONG)
                        .setAction(R.string.undo) {
                            lastDeleted?.let { vm.updateTask(it) }
                            lastDeleted = null
                        }.show()
                }
            }
        })
        helper.attachToRecyclerView(rv)
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        updateThemeIcon(menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        updateThemeIcon(menu)
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_toggle_theme -> {
                toggleTheme()
                true
            }
            R.id.action_clear_done -> {
                lifecycleScope.launch {
                    val doneItems = adapter.currentList.filter { it.isDone }
                    doneItems.forEach { vm.deleteTask(it) }
                }
                true
            }
            R.id.action_export_share -> {
                exportShare()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun exportShare() {
        val json = adapter.exportJson()
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.export_subject))
            putExtra(Intent.EXTRA_TEXT, json)
        }
        startActivity(Intent.createChooser(send, getString(R.string.share_via)))
    }

    // ---------------- THEME (Light/Dark) ----------------

    private fun applySavedTheme() {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val saved = prefs.getInt(KEY_THEME, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppCompatDelegate.setDefaultNightMode(saved)
    }

    private fun toggleTheme() {
        val current = AppCompatDelegate.getDefaultNightMode()
        val next = when (current) {
            AppCompatDelegate.MODE_NIGHT_YES -> AppCompatDelegate.MODE_NIGHT_NO
            AppCompatDelegate.MODE_NIGHT_NO -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_YES // nếu đang follow system -> chuyển sang Dark
        }

        // Lưu lựa chọn
        getSharedPreferences(PREFS, MODE_PRIVATE)
            .edit()
            .putInt(KEY_THEME, next)
            .apply()

        // Áp dụng (Activity sẽ recreate)
        AppCompatDelegate.setDefaultNightMode(next)

        // icon sẽ cập nhật sau recreate, nhưng gọi luôn cũng ok
        invalidateOptionsMenu()
    }

    private fun updateThemeIcon(menu: Menu) {
        val isDark = when (AppCompatDelegate.getDefaultNightMode()) {
            AppCompatDelegate.MODE_NIGHT_YES -> true
            AppCompatDelegate.MODE_NIGHT_NO -> false
            else -> {
                val nightMask = resources.configuration.uiMode and
                        android.content.res.Configuration.UI_MODE_NIGHT_MASK
                nightMask == android.content.res.Configuration.UI_MODE_NIGHT_YES
            }
        }
        menu.findItem(R.id.action_toggle_theme)?.setIcon(
            if (isDark) R.drawable.ic_light else R.drawable.ic_dark
        )
    }
}
