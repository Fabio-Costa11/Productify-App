package com.fjvc.productify

import android.app.Application
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TaskViewModel @Inject constructor(
    private val app: Application,
    private val taskDao: TaskDao,
    private val categoryDao: CategoryDao,
    private val completedTaskDao: CompletedTaskDao
) : ViewModel() {

    private val notificationScheduler = NotificationScheduler(app)
    private val _allTasks = taskDao.getAllTasks()
    private val _allCategories = categoryDao.getAllCategories()
    
    private val _currentFilter = MutableLiveData<Priority?>(null)
    val currentFilter: LiveData<Priority?> get() = _currentFilter

    private val _currentSortOrder = MutableLiveData(SortOrder.BY_PRIORITY)
    val currentSortOrder: LiveData<SortOrder> get() = _currentSortOrder

    private val _filteredTasksWithCategory = MediatorLiveData<List<TaskWithCategory>>()
    val filteredTasksWithCategory: LiveData<List<TaskWithCategory>> get() = _filteredTasksWithCategory

    init {
        _filteredTasksWithCategory.addSource(_allTasks) { updateCombinedData() }
        _filteredTasksWithCategory.addSource(_allCategories) { updateCombinedData() }
        _filteredTasksWithCategory.addSource(_currentFilter) { updateCombinedData() }
        _filteredTasksWithCategory.addSource(_currentSortOrder) { updateCombinedData() }
    }

    private fun updateCombinedData() {
        val tasks = _allTasks.value ?: return
        val categories = _allCategories.value ?: return
        val filter = _currentFilter.value
        val sortOrder = _currentSortOrder.value ?: SortOrder.BY_PRIORITY

        _filteredTasksWithCategory.value = filterAndSortTasks(tasks, categories, filter, sortOrder)
    }

    fun getTaskById(taskId: String): LiveData<Task> = taskDao.getTaskById(taskId)

    fun addTask(title: String, priority: Priority, categoryId: String?, dueDate: Long?) {
        viewModelScope.launch {
            taskDao.insert(Task(title = title, priority = priority, categoryId = categoryId, dueDate = dueDate))
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            taskDao.update(task)
        }
    }

    fun completeTask(task: Task) {
        viewModelScope.launch {
            notificationScheduler.cancelNotification(task.id.hashCode())
            completedTaskDao.insert(CompletedTask(id = task.id, title = task.title))
            taskDao.delete(task)
        }
    }

    fun setFilter(priority: Priority?) {
        _currentFilter.value = priority
    }

    fun setSortOrder(sortOrder: SortOrder) {
        _currentSortOrder.value = sortOrder
    }
}

/**
 * Filtra por prioridade (null = todas), junta o nome da categoria e ordena.
 * Função pura, separada do TaskViewModel para poder ser testada sem Android.
 */
internal fun filterAndSortTasks(
    tasks: List<Task>,
    categories: List<Category>,
    filter: Priority?,
    sortOrder: SortOrder
): List<TaskWithCategory> {
    val filteredTasks = if (filter == null) tasks else tasks.filter { it.priority == filter }

    val tasksWithCategory = filteredTasks.map { task ->
        val categoryName = categories.find { it.id == task.categoryId }?.name ?: "Sem Categoria"
        TaskWithCategory(task, categoryName)
    }

    return when (sortOrder) {
        SortOrder.BY_PRIORITY -> tasksWithCategory.sortedWith(compareBy({ it.task.priority }, { -it.task.creationDate }))
        SortOrder.BY_DUE_DATE -> tasksWithCategory.sortedWith(compareBy(nullsLast()) { it.task.dueDate })
        SortOrder.BY_CREATION_DATE -> tasksWithCategory.sortedByDescending { it.task.creationDate }
    }
}
