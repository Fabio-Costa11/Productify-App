package com.fjvc.productify

import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Observer
import com.fjvc.productify.databinding.ActivityEditHabitBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class EditHabitActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditHabitBinding
    private val habitViewModel: HabitViewModel by viewModels()
    private var currentHabit: Habit? = null

    companion object {
        const val EXTRA_HABIT_ID = "extra_habit_id"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditHabitBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        
        setupListeners()

        val habitId = intent.getStringExtra(EXTRA_HABIT_ID)
        if (habitId == null) {
            Toast.makeText(this, getString(R.string.toast_error_habit_id_not_found), Toast.LENGTH_LONG).show()
            finish()
            return
        }

        habitViewModel.habits.observe(this, Observer { habits ->
            if (currentHabit == null) {
                habits.find { it.id == habitId }?.let {
                    currentHabit = it
                    populateUi(it)
                }
            }
        })
    }
    
    private fun populateUi(habit: Habit) {
        binding.editTextHabitName.setText(habit.name)
        
        when (habit.frequency) {
            HabitFrequency.DAILY -> binding.frequencyChipGroup.check(R.id.freq_daily_chip)
            HabitFrequency.WEEKLY -> binding.frequencyChipGroup.check(R.id.freq_weekly_chip)
        }

        when (habit.type) {
            HabitType.YES_NO -> binding.habitTypeRadioGroup.check(R.id.type_yes_no_radio)
            HabitType.QUANTITATIVE -> {
                binding.habitTypeRadioGroup.check(R.id.type_quantitative_radio)
                binding.goalInputLayout.isVisible = true
                binding.goalEditText.setText(habit.goal.toString())
            }
        }
    }

    private fun setupListeners() {
        binding.habitTypeRadioGroup.setOnCheckedChangeListener { _, checkedId ->
            binding.goalInputLayout.isVisible = checkedId == R.id.type_quantitative_radio
        }

        binding.buttonSaveHabit.setOnClickListener {
            saveHabit()
        }
    }

    private fun saveHabit() {
        val habitName = binding.editTextHabitName.text.toString()
        if (habitName.isBlank()) {
            Toast.makeText(this, getString(R.string.habit_empty_error), Toast.LENGTH_SHORT).show()
            return
        }

        val frequency = when (binding.frequencyChipGroup.checkedChipId) {
            R.id.freq_weekly_chip -> HabitFrequency.WEEKLY
            else -> HabitFrequency.DAILY
        }

        val type = when (binding.habitTypeRadioGroup.checkedRadioButtonId) {
            R.id.type_quantitative_radio -> HabitType.QUANTITATIVE
            else -> HabitType.YES_NO
        }

        val goal = if (type == HabitType.QUANTITATIVE) {
            binding.goalEditText.text.toString().toIntOrNull() ?: 1
        } else {
            1
        }
        
        val updatedHabit = currentHabit?.copy(
            name = habitName,
            frequency = frequency,
            type = type,
            goal = goal
        )
        
        if (updatedHabit != null) {
            habitViewModel.updateHabit(updatedHabit)
            finish()
        }
    }
}