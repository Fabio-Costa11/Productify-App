package com.fjvc.productify

import android.app.Activity
import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.fjvc.productify.databinding.ActivityAddTaskBinding
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

@AndroidEntryPoint
class AddTaskActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddTaskBinding
    private val taskViewModel: TaskViewModel by viewModels()
    private lateinit var notificationScheduler: NotificationScheduler

    private var selectedCategoryId: String? = null
    private var selectedCategoryName: String? = null
    private var selectedDueDate: Long? = null

    private val categorySelectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            selectedCategoryId = data?.getStringExtra(CategorySelectionActivity.EXTRA_SELECTED_CATEGORY_ID)
            selectedCategoryName = data?.getStringExtra(CategorySelectionActivity.EXTRA_SELECTED_CATEGORY_NAME)
            binding.selectedCategoryText.text = selectedCategoryName ?: getString(R.string.no_category)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddTaskBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        notificationScheduler = NotificationScheduler(this)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        setupPriorityToggle()
        setupCategorySelector()
        setupDueDateSelector()
        setupSaveButton()

        selectedCategoryName = getString(R.string.no_category)
        binding.selectedCategoryText.text = selectedCategoryName
        updateDueDateText()
    }

    private fun setupPriorityToggle() {
        binding.priorityToggleGroup.check(R.id.priority_medium_button)
    }

    private fun setupCategorySelector() {
        binding.categorySelector.setOnClickListener {
            val intent = Intent(this, CategorySelectionActivity::class.java)
            categorySelectionLauncher.launch(intent)
        }
    }

    private fun setupDueDateSelector() {
        binding.dueDateSelector.setOnClickListener {
            val calendar = Calendar.getInstance()
            selectedDueDate?.let { calendar.timeInMillis = it }
            
            DatePickerDialog(this, { _, year, month, day ->
                val selectedCalendar = Calendar.getInstance()
                selectedCalendar.set(year, month, day)
                selectedDueDate = selectedCalendar.timeInMillis
                updateDueDateText()
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
        }
    }

    private fun updateDueDateText() {
        if (selectedDueDate == null) {
            binding.selectedDueDateText.text = getString(R.string.no_due_date)
            binding.reminderSwitch.isVisible = false
        } else {
            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            binding.selectedDueDateText.text = sdf.format(selectedDueDate)
            binding.reminderSwitch.isVisible = true
        }
    }

    private fun setupSaveButton() {
        binding.buttonSave.setOnClickListener {
            val taskTitle = binding.editTextTask.text.toString()
            if (taskTitle.isBlank()) {
                binding.editTextTask.error = getString(R.string.task_empty_error)
                return@setOnClickListener
            }

            val selectedPriority = when (binding.priorityToggleGroup.checkedButtonId) {
                R.id.priority_high_button -> Priority.HIGH
                R.id.priority_low_button -> Priority.LOW
                else -> Priority.MEDIUM
            }

            val newTaskId = UUID.randomUUID().hashCode()
            
            taskViewModel.addTask(taskTitle, selectedPriority, selectedCategoryId, selectedDueDate)

            if (binding.reminderSwitch.isChecked && selectedDueDate != null) {
                val notificationTime = calculateNotificationTime(selectedDueDate!!)
                notificationScheduler.scheduleNotification(
                    taskId = newTaskId,
                    title = getString(R.string.reminder_label),
                    content = taskTitle,
                    timeInMillis = notificationTime
                )
            }
            
            finish()
        }
    }

    private fun calculateNotificationTime(dueDate: Long): Long {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = dueDate
        // Definir o lembrete para as 9h da manhã do dia do prazo
        calendar.set(Calendar.HOUR_OF_DAY, 9)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        return calendar.timeInMillis
    }
}