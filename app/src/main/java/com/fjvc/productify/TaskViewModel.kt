package com.fjvc.productify

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class TaskViewModel @Inject constructor(
    private val taskDao: TaskDao,
    private val categoryDao: CategoryDao,
    private val completedTaskDao: CompletedTaskDao,
    // Vem do Hilt (alarmes reais); nos testes unitários recebe um TaskReminders com alarmes falsos.
    private val reminders: TaskReminders
) : ViewModel() {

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

    fun addTask(title: String, priority: Priority, categoryId: String?, dueDate: Long?, hasReminder: Boolean) {
        val task = Task(title = title, priority = priority, categoryId = categoryId, dueDate = dueDate, hasReminder = hasReminder)
        // Os alarmes são tratados já, e não dentro do launch: o ecrã fecha logo a seguir e isso cancela o viewModelScope.
        reminders.schedule(task)
        viewModelScope.launch {
            taskDao.insert(task)
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            // O ecrã de edição fecha logo a seguir e isso cancela o viewModelScope: NonCancellable deixa
            // acabar a gravação e o lembrete. Só se reagenda se a tarefa ainda existia (alguma linha alterada);
            // se foi concluída ou apagada entretanto, o lembrete já foi cancelado e não volta a aparecer.
            withContext(NonCancellable) {
                if (taskDao.update(task) > 0) {
                    reminders.reschedule(task)
                }
            }
        }
    }

    fun completeTask(task: Task) {
        reminders.cancel(task)
        viewModelScope.launch {
            recordTaskCompletion(task, completedTaskDao)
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
 * Filtra por prioridade (null = todas), junta o nome da categoria (null se não tiver) e ordena.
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
        TaskWithCategory(task, categories.find { it.id == task.categoryId }?.name)
    }

    return when (sortOrder) {
        SortOrder.BY_PRIORITY -> tasksWithCategory.sortedWith(compareBy({ it.task.priority }, { -it.task.creationDate }))
        SortOrder.BY_DUE_DATE -> tasksWithCategory.sortedWith(compareBy(nullsLast()) { it.task.dueDate })
        SortOrder.BY_CREATION_DATE -> tasksWithCategory.sortedByDescending { it.task.creationDate }
    }
}
