package com.fjvc.productify

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import com.fjvc.productify.databinding.BottomSheetFilterBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class FilterTasksBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetFilterBinding? = null
    private val binding get() = _binding!!

    private val taskViewModel: TaskViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetFilterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupInitialState()
        setupChipListener()
    }

    private fun setupInitialState() {
        when (taskViewModel.currentFilter.value) {
            Priority.HIGH -> binding.filterChipGroup.check(R.id.chip_high)
            Priority.MEDIUM -> binding.filterChipGroup.check(R.id.chip_medium)
            Priority.LOW -> binding.filterChipGroup.check(R.id.chip_low)
            null -> binding.filterChipGroup.check(R.id.chip_all)
        }
    }

    private fun setupChipListener() {
        binding.filterChipGroup.setOnCheckedChangeListener { _, checkedId ->
            val selectedPriority = when (checkedId) {
                R.id.chip_high -> Priority.HIGH
                R.id.chip_medium -> Priority.MEDIUM
                R.id.chip_low -> Priority.LOW
                else -> null
            }
            taskViewModel.setFilter(selectedPriority)
            dismiss()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}