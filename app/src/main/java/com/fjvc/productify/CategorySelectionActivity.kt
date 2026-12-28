package com.fjvc.productify

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.fjvc.productify.databinding.ActivityCategorySelectionBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class CategorySelectionActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCategorySelectionBinding
    private val categoryViewModel: CategoryViewModel by viewModels()
    private lateinit var categoryAdapter: CategorySelectionAdapter

    companion object {
        const val EXTRA_SELECTED_CATEGORY_ID = "extra_selected_category_id"
        const val EXTRA_SELECTED_CATEGORY_NAME = "extra_selected_category_name"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCategorySelectionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        setupRecyclerView()
        setupListeners()
        observeViewModel()
    }

    private fun setupRecyclerView() {
        categoryAdapter = CategorySelectionAdapter(
            onCategoryClick = { category ->
                val resultIntent = Intent()
                resultIntent.putExtra(EXTRA_SELECTED_CATEGORY_ID, category.id)
                resultIntent.putExtra(EXTRA_SELECTED_CATEGORY_NAME, category.name)
                setResult(Activity.RESULT_OK, resultIntent)
                finish()
            },
            onDeleteClick = { category ->
                showDeleteConfirmationDialog(category)
            }
        )
        binding.recyclerViewCategories.layoutManager = LinearLayoutManager(this)
        binding.recyclerViewCategories.adapter = categoryAdapter
    }

    private fun setupListeners() {
        binding.buttonAddCategory.setOnClickListener {
            val categoryName = binding.editTextAddCategory.text.toString()
            if (categoryName.isNotBlank()) {
                categoryViewModel.addCategory(categoryName)
                binding.editTextAddCategory.text?.clear()
            }
        }
    }
    
    private fun showDeleteConfirmationDialog(category: Category) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_category_dialog_title)
            .setMessage(getString(R.string.delete_category_dialog_message, category.name))
            .setPositiveButton(R.string.delete) { _, _ ->
                categoryViewModel.deleteCategory(category)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun observeViewModel() {
        categoryViewModel.categories.observe(this) { categories ->
            categoryAdapter.submitList(categories)
        }
    }
}