package com.example.todoapp.ui

import android.content.res.ColorStateList
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.todoapp.R
import com.example.todoapp.data.Task
import com.example.todoapp.databinding.RowTaskBinding
import com.google.android.material.chip.Chip
import com.google.gson.Gson
import java.util.Calendar
import java.util.Date

class TaskAdapter(
    private val onToggle: (Task) -> Unit,
    private val onEdit: (Task) -> Unit,
    private val onDelete: (Task) -> Unit
) : ListAdapter<Task, TaskAdapter.VH>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = RowTaskBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding, onToggle, onEdit, onDelete)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    fun exportJson(): String {
        val payload = mapOf("exportedAt" to System.currentTimeMillis(), "tasks" to currentList)
        return Gson().toJson(payload)
    }

    class VH(
        private val b: RowTaskBinding,
        private val onToggle: (Task) -> Unit,
        private val onEdit: (Task) -> Unit,
        private val onDelete: (Task) -> Unit
    ) : RecyclerView.ViewHolder(b.root) {

        fun bind(t: Task) {
            val ctx = b.root.context
            val now = System.currentTimeMillis()

            // Basic
            b.check.isChecked = t.isDone
            b.title.text = t.title
            b.notes.text = t.notes
            b.notes.isVisible = t.notes.isNotBlank()

            // ---------- PRIORITY: chip + card ----------
            when (t.priority) {
                3 -> {
                    b.priorityPill.text = ctx.getString(R.string.priority_high)
                    tintChip(b.priorityPill, R.color.priority_high_bg, R.color.priority_high_stroke, R.color.priority_high_text)
                    tintCard(R.color.card_high_bg, R.color.card_high_stroke)
                }
                2 -> {
                    b.priorityPill.text = ctx.getString(R.string.priority_med)
                    tintChip(b.priorityPill, R.color.priority_med_bg, R.color.priority_med_stroke, R.color.priority_med_text)
                    tintCard(R.color.card_med_bg, R.color.card_med_stroke)
                }
                else -> {
                    b.priorityPill.text = ctx.getString(R.string.priority_low)
                    tintChip(b.priorityPill, R.color.priority_low_bg, R.color.priority_low_stroke, R.color.priority_low_text)
                    tintCard(R.color.card_low_bg, R.color.card_low_stroke)
                }
            }

            // ---------- DUE: text + color ----------
            val due = t.dueAt
            if (due == null) {
                b.dueText.isVisible = false
                resetDueChip()
            } else {
                b.dueText.isVisible = true
                b.dueText.text = formatDue(ctx, due)

                val isOverdue = due < now && !t.isDone
                val isToday = sameDay(now, due)
                val isSoon = !isOverdue && (due - now) <= 48L * 60 * 60 * 1000 // 48h

                when {
                    isOverdue ->
                        tintChip(b.dueText, R.color.due_overdue_bg, R.color.due_overdue_stroke, R.color.due_overdue_text)
                    isToday ->
                        tintChip(b.dueText, R.color.due_today_bg, R.color.due_today_stroke, R.color.due_today_text)
                    isSoon ->
                        tintChip(b.dueText, R.color.due_soon_bg, R.color.due_soon_stroke, R.color.due_soon_text)
                    else -> resetDueChip()
                }
            }

            // Clicks
            b.check.setOnClickListener { onToggle(t) }
            b.root.setOnClickListener { onEdit(t) }
            b.more.setOnClickListener { onEdit(t) }
            b.delete.setOnClickListener { onDelete(t) }

            // Done style
            val alpha = if (t.isDone) 0.55f else 1f
            b.title.alpha = alpha
            b.notes.alpha = if (t.isDone) 0.55f else 0.9f
            b.priorityPill.alpha = alpha
            b.dueText.alpha = alpha
        }

        // ---------------- Helpers ----------------

        private fun tintCard(bg: Int, stroke: Int) {
            val ctx = b.root.context
            // cần row_task.xml có: android:id="@+id/card" ở MaterialCardView ngoài cùng
            b.card.setCardBackgroundColor(ContextCompat.getColor(ctx, bg))
            b.card.strokeColor = ContextCompat.getColor(ctx, stroke)
        }

        private fun tintChip(chip: Chip, bg: Int, stroke: Int, text: Int) {
            val ctx = chip.context
            chip.chipBackgroundColor = ColorStateList.valueOf(ContextCompat.getColor(ctx, bg))
            chip.chipStrokeWidth = 1f
            chip.chipStrokeColor = ColorStateList.valueOf(ContextCompat.getColor(ctx, stroke))
            chip.setTextColor(ContextCompat.getColor(ctx, text))
        }

        private fun resetDueChip() {
            // reset về “mặc định Material3” để không bị nhạt/sai ở Dark mode
            b.dueText.chipBackgroundColor = null
            b.dueText.chipStrokeColor = null
            b.dueText.chipStrokeWidth = 0f
            // dùng màu theo theme
            b.dueText.setTextColor(b.dueText.textColors)
        }

        private fun formatDue(ctx: android.content.Context, millis: Long): String {
            val date = Date(millis)
            val fmt = if (DateFormat.is24HourFormat(ctx)) "HH:mm • dd/MM" else "hh:mm a • dd/MM"
            return DateFormat.format(fmt, date).toString()
        }

        private fun sameDay(aMillis: Long, bMillis: Long): Boolean {
            val a = Calendar.getInstance().apply { timeInMillis = aMillis }
            val b = Calendar.getInstance().apply { timeInMillis = bMillis }
            return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
                    a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Task>() {
            override fun areItemsTheSame(oldItem: Task, newItem: Task) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: Task, newItem: Task) = oldItem == newItem
        }
    }
}
