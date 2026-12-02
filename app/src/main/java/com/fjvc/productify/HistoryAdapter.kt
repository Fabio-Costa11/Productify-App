package com.fjvc.productify

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.fjvc.productify.databinding.HistoryDateHeaderBinding
import com.fjvc.productify.databinding.HistoryItemBinding
import java.lang.IllegalArgumentException

private const val ITEM_VIEW_TYPE_HEADER = 0
private const val ITEM_VIEW_TYPE_ITEM = 1

class HistoryAdapter(
    private val onDeleteClick: (CompletedTask) -> Unit
) : ListAdapter<HistoryListItem, RecyclerView.ViewHolder>(HistoryDiffCallback()) {

    override fun getItemViewType(position: Int): Int {
        return when (getItem(position)) {
            is HistoryListItem.DateItem -> ITEM_VIEW_TYPE_HEADER
            is HistoryListItem.TaskItem -> ITEM_VIEW_TYPE_ITEM
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            ITEM_VIEW_TYPE_HEADER -> DateViewHolder.from(parent)
            ITEM_VIEW_TYPE_ITEM -> HistoryViewHolder.from(parent)
            else -> throw IllegalArgumentException("Unknown viewType $viewType")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is HistoryViewHolder -> {
                val taskItem = getItem(position) as HistoryListItem.TaskItem
                holder.bind(taskItem.completedTask, onDeleteClick)
            }
            is DateViewHolder -> {
                val dateItem = getItem(position) as HistoryListItem.DateItem
                holder.bind(dateItem)
            }
        }
    }

    class HistoryViewHolder private constructor(private val binding: HistoryItemBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(task: CompletedTask, onDeleteClick: (CompletedTask) -> Unit) {
            binding.taskTitle.text = task.title
            binding.deleteButton.setOnClickListener { onDeleteClick(task) }
        }

        companion object {
            fun from(parent: ViewGroup): HistoryViewHolder {
                val layoutInflater = LayoutInflater.from(parent.context)
                val binding = HistoryItemBinding.inflate(layoutInflater, parent, false)
                return HistoryViewHolder(binding)
            }
        }
    }

    class DateViewHolder private constructor(private val binding: HistoryDateHeaderBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(item: HistoryListItem.DateItem) {
            val context = binding.root.context
            binding.dateHeaderText.text = when (val header = item.header) {
                DayHeader.Today -> context.getString(R.string.date_today)
                DayHeader.Yesterday -> context.getString(R.string.date_yesterday)
                is DayHeader.Date -> header.text
            }
        }

        companion object {
            fun from(parent: ViewGroup): DateViewHolder {
                val layoutInflater = LayoutInflater.from(parent.context)
                val binding = HistoryDateHeaderBinding.inflate(layoutInflater, parent, false)
                return DateViewHolder(binding)
            }
        }
    }
}

class HistoryDiffCallback : DiffUtil.ItemCallback<HistoryListItem>() {
    override fun areItemsTheSame(oldItem: HistoryListItem, newItem: HistoryListItem): Boolean {
        return oldItem is HistoryListItem.DateItem && newItem is HistoryListItem.DateItem && oldItem.header == newItem.header ||
                oldItem is HistoryListItem.TaskItem && newItem is HistoryListItem.TaskItem && oldItem.completedTask.id == newItem.completedTask.id
    }

    override fun areContentsTheSame(oldItem: HistoryListItem, newItem: HistoryListItem): Boolean {
        return oldItem == newItem
    }
}
