package com.fjvc.productify

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.fjvc.productify.databinding.FragmentCategoriesBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class CategoriesFragment : Fragment() {

    private var _binding: FragmentCategoriesBinding? = null
    private val binding get() = _binding!!

    private val categoryViewModel: CategoryViewModel by viewModels()
    private lateinit var categoryAdapter: CategoryAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCategoriesBinding.inflate(inflater, container, false)

        setupRecyclerView()
        setupAddButton()
        observeViewModel()

        return binding.root
    }

    private fun setupRecyclerView() {
        categoryAdapter = CategoryAdapter {
            // Handle category click here if needed in the future
        }
        binding.recyclerViewCategories.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerViewCategories.adapter = categoryAdapter
    }

    private fun setupAddButton() {
        binding.addCategoryButton.setOnClickListener {
            val categoryName = binding.editTextCategory.text.toString()
            categoryViewModel.addCategory(categoryName)
            binding.editTextCategory.text.clear()
        }
    }

    private fun observeViewModel() {
        categoryViewModel.categories.observe(viewLifecycleOwner) { categories ->
            categoryAdapter.submitList(categories)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}