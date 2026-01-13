package com.example.todoapp.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.FragmentManager
import com.example.todoapp.R
import com.example.todoapp.data.Task
import com.example.todoapp.databinding.SheetTaskEditorBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import java.util.Calendar

class TaskEditorBottomSheet : BottomSheetDialogFragment() {

    private var _b: SheetTaskEditorBinding? = null
    private val b get() = _b!!

    private var task: Task? = null
    private var dueAt: Long? = null
    private var priority: Int = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        task = arguments?.getSerializable(KEY_TASK) as? Task
        dueAt = task?.dueAt
        priority = task?.priority ?: 1
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = SheetTaskEditorBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val t = task
        b.sheetTitle.text = if (t == null) getString(R.string.add_task) else getString(R.string.edit_task)

        b.titleInput.setText(t?.title.orEmpty())
        b.notesInput.setText(t?.notes.orEmpty())
        b.doneCheck.isChecked = t?.isDone ?: false

        b.prioritySlider.value = priority.toFloat()
        b.priorityLabel.text = priorityLabel(priority)

        b.prioritySlider.addOnChangeListener { _, value, _ ->
            priority = value.toInt().coerceIn(1, 3)
            b.priorityLabel.text = priorityLabel(priority)
        }

        renderDue()

        b.dueButton.setOnClickListener { pickDueDateTime() }
        b.clearDueButton.setOnClickListener {
            dueAt = null
            renderDue()
        }

        b.saveButton.setOnClickListener {
            val title = b.titleInput.text?.toString().orEmpty()
            val notes = b.notesInput.text?.toString().orEmpty()
            val edited = Task(
                id = t?.id ?: 0L,
                title = title,
                notes = notes,
                createdAt = t?.createdAt ?: System.currentTimeMillis(),
                dueAt = dueAt,
                priority = priority,
                isDone = b.doneCheck.isChecked
            )
            onSave?.invoke(edited)
            dismissAllowingStateLoss()
        }

        b.cancelButton.setOnClickListener { dismissAllowingStateLoss() }
    }

    private fun priorityLabel(p: Int): String = when (p) {
        3 -> getString(R.string.priority_high)
        2 -> getString(R.string.priority_med)
        else -> getString(R.string.priority_low)
    }

    private fun renderDue() {
        val txt = dueAt?.let { getString(R.string.due_set) } ?: getString(R.string.due_none)
        b.dueValue.text = txt
        b.clearDueButton.visibility = if (dueAt == null) View.GONE else View.VISIBLE
    }

    private fun pickDueDateTime() {
        val cal = Calendar.getInstance()
        val base = dueAt ?: System.currentTimeMillis()
        cal.timeInMillis = base

        val ctx = requireContext()
        DatePickerDialog(ctx, { _, y, m, d ->
            val cal2 = Calendar.getInstance()
            cal2.set(Calendar.YEAR, y)
            cal2.set(Calendar.MONTH, m)
            cal2.set(Calendar.DAY_OF_MONTH, d)

            TimePickerDialog(ctx, { _, hh, mm ->
                cal2.set(Calendar.HOUR_OF_DAY, hh)
                cal2.set(Calendar.MINUTE, mm)
                cal2.set(Calendar.SECOND, 0)
                dueAt = cal2.timeInMillis
                renderDue()
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()

        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    override fun onDestroyView() {
        _b = null
        super.onDestroyView()
    }

    companion object {
        private const val KEY_TASK = "task"

        var onSave: ((Task) -> Unit)? = null

        fun show(fm: FragmentManager, task: Task?) {
            val sheet = TaskEditorBottomSheet().apply {
                arguments = bundleOf(KEY_TASK to task)
            }
            sheet.show(fm, "TaskEditorBottomSheet")
        }
    }
}
