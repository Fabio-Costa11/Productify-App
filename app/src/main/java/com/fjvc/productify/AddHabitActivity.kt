package com.fjvc.productify

import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.fjvc.productify.databinding.ActivityAddHabitBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class AddHabitActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddHabitBinding
    private val habitViewModel: HabitViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddHabitBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        setupListeners()
        setupSaveButton()
    }

    private fun setupListeners() {
        binding.habitTypeRadioGroup.setOnCheckedChangeListener { _, checkedId ->
            binding.goalInputLayout.isVisible = checkedId == R.id.type_quantitative_radio
        }
    }

    private fun setupSaveButton() {
        binding.buttonSaveHabit.setOnClickListener {
            val habitName = binding.editTextHabitName.text.toString()
            if (habitName.isBlank()) {
                Toast.makeText(this, R.string.habit_empty_error, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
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

            val newHabit = Habit(
                name = habitName,
                frequency = frequency,
                type = type,
                goal = goal
            )

            habitViewModel.addHabit(newHabit)
            Toast.makeText(this, getString(R.string.toast_habit_added, habitName), Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}