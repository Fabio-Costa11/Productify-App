package com.fjvc.productify

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.fjvc.productify.databinding.ActivityHabitDetailBinding
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.prolificinteractive.materialcalendarview.CalendarDay
import com.prolificinteractive.materialcalendarview.DayViewDecorator
import com.prolificinteractive.materialcalendarview.DayViewFacade
import com.prolificinteractive.materialcalendarview.spans.DotSpan
import dagger.hilt.android.AndroidEntryPoint
import java.util.Calendar

@AndroidEntryPoint
class HabitDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHabitDetailBinding
    private val habitViewModel: HabitViewModel by viewModels()
    private var currentHabit: Habit? = null

    companion object {
        const val EXTRA_HABIT_ID = "extra_habit_id"
        private const val TAG = "HabitDetailActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHabitDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        val habitId = intent.getStringExtra(EXTRA_HABIT_ID)
        if (habitId == null) {
            Log.e(TAG, "EXTRA_HABIT_ID is null.")
            finish()
            return
        }

        habitViewModel.habits.observe(this) { habitsList ->
            habitsList.find { it.id == habitId }?.let { habit ->
                currentHabit = habit
                updateUi(habit)
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.habit_detail_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_edit_habit -> {
                val intent = Intent(this, EditHabitActivity::class.java)
                intent.putExtra(EditHabitActivity.EXTRA_HABIT_ID, currentHabit?.id)
                startActivity(intent)
                true
            }
            R.id.action_delete_habit -> {
                showDeleteConfirmationDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showDeleteConfirmationDialog() {
        val habit = currentHabit ?: return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_habit_dialog_title)
            .setMessage(getString(R.string.delete_habit_dialog_message, habit.name))
            .setPositiveButton(R.string.delete) { _, _ ->
                habitViewModel.deleteHabit(habit)
                finish()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun updateUi(habit: Habit) {
        supportActionBar?.title = habit.name
        val currentStreak = habit.getCurrentStreak()
        val bestStreak = habit.getBestStreak()
        binding.currentStreakText.text = streakText(habit, currentStreak)
        binding.bestStreakText.text = streakText(habit, bestStreak)
        highlightCheckInDays(habit)
    }

    private fun highlightCheckInDays(habit: Habit) {
        val dates = habit.checkIns.map { timestamp ->
            val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
            CalendarDay.from(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
        }.toHashSet()

        binding.calendarView.removeDecorators()
        val dotColor = MaterialColors.getColor(binding.calendarView, androidx.appcompat.R.attr.colorPrimary)
        binding.calendarView.addDecorator(EventDecorator(dotColor, dates))
    }
}

class EventDecorator(private val color: Int, private val dates: HashSet<CalendarDay>) : DayViewDecorator {
    override fun shouldDecorate(day: CalendarDay): Boolean {
        return dates.contains(day)
    }

    override fun decorate(view: DayViewFacade) {
        view.addSpan(DotSpan(5F, color))
    }
}