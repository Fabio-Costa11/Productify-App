package com.fjvc.productify

import android.app.Activity
import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.fjvc.productify.databinding.ActivityEditTaskBinding
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@AndroidEntryPoint
class EditTaskActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditTaskBinding
    private val taskViewModel: TaskViewModel by viewModels()
    private val categoryViewModel: CategoryViewModel by viewModels()
    private lateinit var notificationScheduler: NotificationScheduler

    private var currentTask: Task? = null
    private var selectedCategoryId: String? = null
    private var selectedCategoryName: String? = null
    private var selectedDueDate: Long? = null

    companion object {
        const val EXTRA_TASK_ID = "extra_task_id"
    }

    private val categorySelectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            selectedCategoryId = result.data?.getStringExtra(CategorySelectionActivity.EXTRA_SELECTED_CATEGORY_ID)
            selectedCategoryName = result.data?.getStringExtra(CategorySelectionActivity.EXTRA_SELECTED_CATEGORY_NAME)
            binding.selectedCategoryText.text = selectedCategoryName ?: getString(R.string.no_category)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditTaskBinding.inflate(layoutInflater)
        setContentView(binding.root)

        notificationScheduler = NotificationScheduler(this)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        setupListeners()

        val taskId = intent.getStringExtra(EXTRA_TASK_ID)
        if (taskId == null) {
            Toast.makeText(this, getString(R.string.toast_error_task_id_not_found), Toast.LENGTH_LONG).show()
            finish()
            return
        }
        
        taskViewModel.getTaskById(taskId).observe(this) { task ->
            if (task != null && currentTask == null) {
                currentTask = task
                selectedCategoryId = task.categoryId
                selectedDueDate = task.dueDate
                populateUi(task)

                categoryViewModel.categories.observe(this) { categories ->
                    selectedCategoryName = categories.find { it.id == task.categoryId }?.name ?: getString(R.string.no_category)
                    binding.selectedCategoryText.text = selectedCategoryName
                }
            }
        }
    }

    private fun setupListeners() {
        binding.categorySelector.setOnClickListener {
            val intent = Intent(this, CategorySelectionActivity::class.java)
            categorySelectionLauncher.launch(intent)
        }

        binding.dueDateSelector.setOnClickListener {
            showDatePickerDialog()
        }
        
        binding.buttonSave.setOnClickListener {
            saveTask()
        }
    }

    private fun populateUi(task: Task) {
        binding.editTextTask.setText(task.title)
        
        when (task.priority) {
            Priority.HIGH -> binding.priorityToggleGroup.check(R.id.priority_high_button)
            Priority.MEDIUM -> binding.priorityToggleGroup.check(R.id.priority_medium_button)
            Priority.LOW -> binding.priorityToggleGroup.check(R.id.priority_low_button)
        }
        updateDueDateText()
    }
    
    private fun showDatePickerDialog() {
        val calendar = Calendar.getInstance()
        selectedDueDate?.let { calendar.timeInMillis = it }
        
        DatePickerDialog(
            this,
            { _, year, month, day ->
                val selectedCalendar = Calendar.getInstance().apply { set(year, month, day) }
                selectedDueDate = selectedCalendar.timeInMillis
                updateDueDateText()
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun updateDueDateText() {
        binding.reminderSwitch.isVisible = selectedDueDate != null
        if (selectedDueDate == null) {
            binding.selectedDueDateText.text = getString(R.string.no_due_date)
        } else {
            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            binding.selectedDueDateText.text = sdf.format(selectedDueDate)
        }
    }

    private fun saveTask() {
        val updatedTitle = binding.editTextTask.text.toString()
        if (updatedTitle.isBlank()) {
            binding.editTextTask.error = getString(R.string.task_empty_error)
            return
        }

        val updatedPriority = when (binding.priorityToggleGroup.checkedButtonId) {
            R.id.priority_high_button -> Priority.HIGH
            R.id.priority_low_button -> Priority.LOW
            else -> Priority.MEDIUM
        }

        val taskToUpdate = currentTask ?: return

        notificationScheduler.cancelNotification(taskToUpdate.id.hashCode())

        if (binding.reminderSwitch.isChecked && selectedDueDate != null) {
            val notificationTime = calculateNotificationTime(selectedDueDate!!)
            notificationScheduler.scheduleNotification(
                taskId = taskToUpdate.id.hashCode(),
                title = getString(R.string.reminder_label),
                content = updatedTitle,
                timeInMillis = notificationTime
            )
        }

        val updatedTask = taskToUpdate.copy(
            title = updatedTitle,
            priority = updatedPriority,
            categoryId = selectedCategoryId,
            dueDate = selectedDueDate
        )
        
        taskViewModel.updateTask(updatedTask)
        finish()
    }

    private fun calculateNotificationTime(dueDate: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = dueDate
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }.timeInMillis
    }
}