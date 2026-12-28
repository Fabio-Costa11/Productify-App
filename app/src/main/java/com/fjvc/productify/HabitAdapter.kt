package com.fjvc.productify

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.fjvc.productify.databinding.HabitItemBinding
import com.google.android.material.color.MaterialColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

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
            val streakDays = context.streakText(habit, streak)
            binding.habitStreak.text = context.getString(R.string.habit_streak_format, streakDays)
            updateWeeklyProgress(habit)
        }
        
        private fun updateCheckInButton(isCheckedIn: Boolean) {
            // Cores do tema (marca ou Material You), para ficar bem nos modos claro e escuro.
            val button = binding.checkInButton
            val primary = MaterialColors.getColor(button, androidx.appcompat.R.attr.colorPrimary)
            if (isCheckedIn) {
                val onPrimary = MaterialColors.getColor(button, com.google.android.material.R.attr.colorOnPrimary)
                button.setIconResource(R.drawable.ic_check)
                button.iconTint = ColorStateList.valueOf(onPrimary)
                button.backgroundTintList = ColorStateList.valueOf(primary)
            } else {
                button.setIconResource(R.drawable.ic_add)
                button.iconTint = ColorStateList.valueOf(primary)
                button.backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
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
            // Inicial do dia na língua do telemóvel: D S T Q Q S S em português, S M T W T F S em inglês
            val dayInitial = SimpleDateFormat("EEEEE", Locale.getDefault())
            val today = Calendar.getInstance()
            val startOfWeek = today.clone() as Calendar
            startOfWeek.firstDayOfWeek = Calendar.SUNDAY
            startOfWeek.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            
            val progressByDay = habit.checkIns.groupBy { dayIndex(it) }.mapValues { it.value.size }

            for (i in 0..6) {
                val day = startOfWeek.clone() as Calendar
                day.add(Calendar.DAY_OF_WEEK, i)
                val dayTextView = LayoutInflater.from(itemView.context).inflate(R.layout.day_of_week, binding.weekProgressView, false) as TextView
                dayTextView.text = dayInitial.format(day.time)
                
                val progress = progressByDay[dayIndex(day.timeInMillis)] ?: 0

                if (progress >= habit.goal) {
                    dayTextView.setBackgroundResource(R.drawable.day_checked_background)
                    dayTextView.setTextColor(MaterialColors.getColor(dayTextView, com.google.android.material.R.attr.colorOnPrimary))
                } else {
                    dayTextView.setBackgroundResource(0)
                    dayTextView.setTextColor(MaterialColors.getColor(dayTextView, android.R.attr.textColorSecondary))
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