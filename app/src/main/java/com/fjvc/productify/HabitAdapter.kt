package com.fjvc.productify

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.fjvc.productify.databinding.HabitItemBinding
import java.util.Calendar

class HabitAdapter(
    private val onCheckInClick: (Habit) -> Unit,
    private val onIncrementClick: (Habit) -> Unit,
    private val onDecrementClick: (Habit) -> Unit,
    private val onItemClick: (Habit) -> Unit
) : ListAdapter<Habit, HabitAdapter.HabitViewHolder>(HabitDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HabitViewHolder {
        val binding = HabitItemBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return HabitViewHolder(binding)
    }

    override fun onBindViewHolder(holder: HabitViewHolder, position: Int) {
        val habit = getItem(position)
        holder.bind(habit, onCheckInClick, onIncrementClick, onDecrementClick, onItemClick)
    }

    class HabitViewHolder(private val binding: HabitItemBinding) : RecyclerView.ViewHolder(binding.root) {

        fun bind(
            habit: Habit,
            onCheckInClick: (Habit) -> Unit,
            onIncrementClick: (Habit) -> Unit,
            onDecrementClick: (Habit) -> Unit,
            onItemClick: (Habit) -> Unit
        ) {
            val context = itemView.context
            binding.habitName.text = habit.name
            binding.habitFrequency.text = when (habit.frequency) {
                HabitFrequency.DAILY -> context.getString(R.string.daily)
                HabitFrequency.WEEKLY -> context.getString(R.string.weekly)
            }
            
            itemView.setOnClickListener { onItemClick(habit) }
            
            val todayProgress = countCheckInsToday(habit.checkIns)

            if (habit.type == HabitType.YES_NO) {
                binding.checkInButton.visibility = View.VISIBLE
                binding.quantitativeControls.visibility = View.GONE
                
                val isCheckedIn = todayProgress > 0
                updateCheckInButton(isCheckedIn)
                binding.checkInButton.setOnClickListener {
                    if (!isCheckedIn) onCheckInClick(habit)
                }

            } else { // QUANTITATIVE
                binding.checkInButton.visibility = View.GONE
                binding.quantitativeControls.visibility = View.VISIBLE

                binding.progressText.text = context.getString(R.string.habit_progress_format, todayProgress, habit.goal)
                binding.incrementButton.setOnClickListener { onIncrementClick(habit) }
                binding.decrementButton.setOnClickListener { onDecrementClick(habit) }
            }
            
            val streak = habit.getCurrentStreak()
            val streakDays = context.resources.getQuantityString(R.plurals.habit_streak_days, streak, streak)
            binding.habitStreak.text = context.getString(R.string.habit_streak_format, streakDays)
            updateWeeklyProgress(habit)
        }
        
        private fun updateCheckInButton(isCheckedIn: Boolean) {
            val context = itemView.context
            if (isCheckedIn) {
                binding.checkInButton.setIconResource(R.drawable.ic_check)
                binding.checkInButton.iconTint = ContextCompat.getColorStateList(context, R.color.white)
                binding.checkInButton.backgroundTintList = ContextCompat.getColorStateList(context, R.color.flowtask_blue_main)
            } else {
                binding.checkInButton.setIconResource(R.drawable.ic_add)
                binding.checkInButton.iconTint = ContextCompat.getColorStateList(context, R.color.flowtask_blue_main)
                binding.checkInButton.backgroundTintList = ContextCompat.getColorStateList(context, R.color.light_background)
            }
        }

        private fun countCheckInsToday(checkIns: List<Long>): Int {
            val today = Calendar.getInstance()
            return checkIns.count {
                val checkInCal = Calendar.getInstance().apply { timeInMillis = it }
                today.get(Calendar.YEAR) == checkInCal.get(Calendar.YEAR) &&
                today.get(Calendar.DAY_OF_YEAR) == checkInCal.get(Calendar.DAY_OF_YEAR)
            }
        }
        
        private fun updateWeeklyProgress(habit: Habit) {
            binding.weekProgressView.removeAllViews()
            val daysOfWeek = listOf("D", "S", "T", "Q", "Q", "S", "S")
            val today = Calendar.getInstance()
            val startOfWeek = today.clone() as Calendar
            startOfWeek.firstDayOfWeek = Calendar.SUNDAY
            startOfWeek.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            
            val progressByDay = habit.checkIns.groupBy {
                val cal = Calendar.getInstance().apply { timeInMillis = it }
                cal.get(Calendar.YEAR) * 365 + cal.get(Calendar.DAY_OF_YEAR)
            }.mapValues { it.value.size }

            for (i in 0..6) {
                val day = startOfWeek.clone() as Calendar
                day.add(Calendar.DAY_OF_WEEK, i)
                val dayTextView = LayoutInflater.from(itemView.context).inflate(R.layout.day_of_week, binding.weekProgressView, false) as TextView
                dayTextView.text = daysOfWeek[day.get(Calendar.DAY_OF_WEEK) - 1]
                
                val dayOfYear = day.get(Calendar.YEAR) * 365 + day.get(Calendar.DAY_OF_YEAR)
                val progress = progressByDay[dayOfYear] ?: 0

                if (progress >= habit.goal) {
                    dayTextView.setBackgroundResource(R.drawable.day_checked_background)
                    dayTextView.setTextColor(ContextCompat.getColor(itemView.context, android.R.color.white))
                } else {
                     dayTextView.setBackgroundResource(0)
                    dayTextView.setTextColor(ContextCompat.getColor(itemView.context, android.R.color.darker_gray))
                }
                binding.weekProgressView.addView(dayTextView)
            }
        }
    }

    class HabitDiffCallback : DiffUtil.ItemCallback<Habit>() {
        override fun areItemsTheSame(oldItem: Habit, newItem: Habit): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Habit, newItem: Habit): Boolean {
            return oldItem == newItem
        }
    }
}