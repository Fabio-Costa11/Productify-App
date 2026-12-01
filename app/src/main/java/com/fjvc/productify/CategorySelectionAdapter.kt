package com.fjvc.productify

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.fjvc.productify.databinding.CategoryItemSelectableBinding

class CategorySelectionAdapter(
    private val onCategoryClick: (Category) -> Unit,
    private val onDeleteClick: (Category) -> Unit
) : ListAdapter<Category, CategorySelectionAdapter.CategoryViewHolder>(CategoryDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val binding = CategoryItemSelectableBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return CategoryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        val category = getItem(position)
        holder.bind(category, onCategoryClick, onDeleteClick)
    }

    class CategoryViewHolder(private val binding: CategoryItemSelectableBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(
            category: Category,
            onCategoryClick: (Category) -> Unit,
            onDeleteClick: (Category) -> Unit
        ) {
            binding.categoryName.text = category.name
            // O clique no nome da categoria seleciona-a
            binding.categoryName.setOnClickListener { onCategoryClick(category) }
            // O clique no botão de lixo remove-a
            binding.deleteCategoryButton.setOnClickListener { onDeleteClick(category) }
        }
    }

    class CategoryDiffCallback : DiffUtil.ItemCallback<Category>() {
        override fun areItemsTheSame(oldItem: Category, newItem: Category): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: Category, newItem: Category): Boolean {
            return oldItem == newItem
        }
    }
}