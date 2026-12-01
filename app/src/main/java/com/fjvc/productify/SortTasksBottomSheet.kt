package com.fjvc.productify

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import com.fjvc.productify.databinding.BottomSheetSortBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class SortTasksBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetSortBinding? = null
    private val binding get() = _binding!!

    private val taskViewModel: TaskViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetSortBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupInitialState()
        setupChipListener()
    }

    private fun setupInitialState() {
        when (taskViewModel.currentSortOrder.value) {
            SortOrder.BY_DUE_DATE -> binding.sortChipGroup.check(R.id.chip_sort_due_date)
            SortOrder.BY_CREATION_DATE -> binding.sortChipGroup.check(R.id.chip_sort_creation_date)
            else -> binding.sortChipGroup.check(R.id.chip_sort_priority)
        }
    }

    private fun setupChipListener() {
        binding.sortChipGroup.setOnCheckedChangeListener { _, checkedId ->
            val sortOrder = when (checkedId) {
                R.id.chip_sort_due_date -> SortOrder.BY_DUE_DATE
                R.id.chip_sort_creation_date -> SortOrder.BY_CREATION_DATE
                else -> SortOrder.BY_PRIORITY
            }
            taskViewModel.setSortOrder(sortOrder)
            dismiss()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}