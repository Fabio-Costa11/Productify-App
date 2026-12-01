package com.fjvc.productify

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.fjvc.productify.databinding.FragmentHabitsBinding
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class HabitsFragment : Fragment() {

    private var _binding: FragmentHabitsBinding? = null
    private val binding get() = _binding!!

    private val habitViewModel: HabitViewModel by viewModels()
    private lateinit var habitAdapter: HabitAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHabitsBinding.inflate(inflater, container, false)

        setupRecyclerView()
        setupFab()
        observeViewModel()

        return binding.root
    }

    private fun setupRecyclerView() {
        habitAdapter = HabitAdapter(
            onCheckInClick = { habit ->
                habitViewModel.performCheckIn(habit.id)
            },
            onIncrementClick = { habit ->
                habitViewModel.incrementHabitProgress(habit.id)
            },
            onDecrementClick = { habit ->
                habitViewModel.decrementHabitProgress(habit.id)
            },
            onItemClick = { habit ->
                val intent = Intent(requireContext(), HabitDetailActivity::class.java)
                intent.putExtra(HabitDetailActivity.EXTRA_HABIT_ID, habit.id)
                startActivity(intent)
            }
        )
        binding.recyclerViewHabits.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerViewHabits.adapter = habitAdapter
    }

    private fun setupFab() {
        binding.fabAddHabit.setOnClickListener {
            val intent = Intent(requireContext(), AddHabitActivity::class.java)
            startActivity(intent)
        }
    }

    private fun observeViewModel() {
        habitViewModel.habits.observe(viewLifecycleOwner) { habits ->
            val isEmpty = habits.isEmpty()
            binding.emptyStateLayout.root.isVisible = isEmpty
            binding.recyclerViewHabits.isVisible = !isEmpty

            if (isEmpty) {
                binding.emptyStateLayout.emptyStateImage.setImageResource(R.drawable.ic_empty_state_habits)
                binding.emptyStateLayout.emptyStateTitle.text = getString(R.string.habits_empty_title)
                binding.emptyStateLayout.emptyStateMessage.text = getString(R.string.habits_empty_message)
            }

            habitAdapter.submitList(habits)
        }

        habitViewModel.checkInResult.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { success ->
                val message = if (success) getString(R.string.toast_habit_check_in_success) else getString(R.string.toast_habit_check_in_failed)
                Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}