package com.fjvc.productify

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.fjvc.productify.databinding.TaskItemBinding
import com.google.android.material.color.MaterialColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class TaskAdapter(
    private val onTaskClick: (Task) -> Unit,
    private val onCompleteClick: (Task) -> Unit,
    private val onFocusClick: (Task) -> Unit
) : ListAdapter<TaskWithCategory, TaskAdapter.TaskViewHolder>(TaskWithCategoryDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val binding = TaskItemBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TaskViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        val taskWithCategory = getItem(position)
        holder.bind(taskWithCategory, onTaskClick, onCompleteClick, onFocusClick)
    }

    class TaskViewHolder(private val binding: TaskItemBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(
            taskWithCategory: TaskWithCategory,
            onTaskClick: (Task) -> Unit,
            onCompleteClick: (Task) -> Unit,
            onFocusClick: (Task) -> Unit
        ) {
            val task = taskWithCategory.task
            binding.taskTitle.text = task.title
            binding.taskCompleted.isChecked = false

            // Listeners
            binding.taskCompleted.setOnClickListener { onCompleteClick(task) }
            binding.focusButton.setOnClickListener { onFocusClick(task) }
            itemView.setOnClickListener { onTaskClick(task) }

            // Priority indicator color
            val priorityColorRes = when (task.priority) {
                Priority.HIGH -> R.color.flowtask_red_urgent
                Priority.MEDIUM -> R.color.flowtask_orange_alert
                Priority.LOW -> R.color.flowtask_green_success
            }
            binding.priorityIndicator.setBackgroundColor(ContextCompat.getColor(binding.root.context, priorityColorRes))

            // Category chip
            binding.taskCategoryChip.isVisible = task.categoryId != null
            binding.taskCategoryChip.text = taskWithCategory.categoryName
                ?: itemView.context.getString(R.string.no_category)

            // Due date
            if (task.dueDate != null) {
                binding.dueDateText.isVisible = true
                val (dateText, colorRes) = formatDueDate(itemView.context, task.dueDate)
                binding.dueDateText.text = dateText
                // Datas sem urgência usam a cor secundária do tema (legível nos modos claro e escuro).
                val color = colorRes?.let { ContextCompat.getColor(itemView.context, it) }
                    ?: MaterialColors.getColor(binding.dueDateText, android.R.attr.textColorSecondary)
                binding.dueDateText.setTextColor(color)
            } else {
                binding.dueDateText.isVisible = false
            }
        }

        private fun formatDueDate(context: Context, dueDate: Long): Pair<String, Int?> {
            val today = Calendar.getInstance()
            val dueDateCal = Calendar.getInstance().apply { timeInMillis = dueDate }

            // Resetar horas para comparar apenas os dias
            today.set(Calendar.HOUR_OF_DAY, 0)
            today.set(Calendar.MINUTE, 0)
            today.set(Calendar.SECOND, 0)
            today.set(Calendar.MILLISECOND, 0)

            dueDateCal.set(Calendar.HOUR_OF_DAY, 0)
            dueDateCal.set(Calendar.MINUTE, 0)
            dueDateCal.set(Calendar.SECOND, 0)
            dueDateCal.set(Calendar.MILLISECOND, 0)

            val diff = dueDateCal.timeInMillis - today.timeInMillis
            val daysDiff = (diff / (1000 * 60 * 60 * 24)).toInt()

            return when {
                daysDiff < 0 -> Pair(context.getString(R.string.date_overdue), R.color.flowtask_red_urgent)
                daysDiff == 0 -> Pair(context.getString(R.string.date_today), R.color.flowtask_orange_alert)
                daysDiff == 1 -> Pair(context.getString(R.string.date_tomorrow), R.color.flowtask_blue_main)
                else -> {
                    val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                    Pair(sdf.format(dueDate), null)
                }
            }
        }
    }

    class TaskWithCategoryDiffCallback : DiffUtil.ItemCallback<TaskWithCategory>() {
        override fun areItemsTheSame(oldItem: TaskWithCategory, newItem: TaskWithCategory): Boolean {
            return oldItem.task.id == newItem.task.id
        }

        override fun areContentsTheSame(oldItem: TaskWithCategory, newItem: TaskWithCategory): Boolean {
            return oldItem == newItem
        }
    }
}