package com.fjvc.productify

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CategoryViewModel @Inject constructor(
    private val categoryDao: CategoryDao
) : ViewModel() {

    val categories: LiveData<List<Category>> = categoryDao.getAllCategories()

    fun addCategory(categoryName: String) {
        if (categoryName.isNotBlank()) {
            viewModelScope.launch {
                categoryDao.insert(Category(name = categoryName))
            }
        }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch {
            categoryDao.delete(category)
        }
    }
}