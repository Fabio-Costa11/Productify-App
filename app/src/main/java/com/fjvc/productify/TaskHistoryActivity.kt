package com.fjvc.productify

import android.os.Bundle
import android.util.TypedValue
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import com.fjvc.productify.databinding.ActivityTaskHistoryBinding
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@AndroidEntryPoint
class TaskHistoryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTaskHistoryBinding
    private val historyViewModel: HistoryViewModel by viewModels()
    private lateinit var historyAdapter: HistoryAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTaskHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        setupRecyclerView()
        setupChart()
        observeViewModel()
    }
    
    private fun getThemeTextColor(): Int {
        val typedValue = TypedValue()
        theme.resolveAttribute(android.R.attr.textColorPrimary, typedValue, true)
        return typedValue.data
    }

    private fun setupRecyclerView() {
        historyAdapter = HistoryAdapter { completedTask ->
            historyViewModel.deleteFromHistory(completedTask)
        }
        binding.recyclerViewHistory.apply {
            layoutManager = LinearLayoutManager(this@TaskHistoryActivity)
            adapter = historyAdapter
            isNestedScrollingEnabled = false
        }
    }
    
    private fun setupChart() {
        binding.productivityChart.apply {
            description.isEnabled = false
            legend.isEnabled = false
            setPinchZoom(false)
            setDrawBarShadow(false)
            setDrawGridBackground(false)
            setTouchEnabled(false)

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                setDrawAxisLine(false)
                textColor = getThemeTextColor()
                textSize = 10f
                granularity = 1f
            }

            axisLeft.apply {
                setDrawGridLines(false)
                setDrawAxisLine(false)
                setDrawLabels(false)
                axisMinimum = 0f
            }

            axisRight.apply {
                isEnabled = false
            }

            animateY(1000)
        }
    }

    private fun updateChart(tasksPerDay: Map<String, Int>) {
        val entries = ArrayList<BarEntry>()
        val labels = ArrayList<String>()
        val calendar = Calendar.getInstance()
        val sdf = SimpleDateFormat("EEE", Locale.getDefault())

        for (i in 6 downTo 0) {
            val day = (calendar.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -i) }
            val dayLabel = sdf.format(day.time)
            labels.add(dayLabel.uppercase(Locale.getDefault()))
            entries.add(BarEntry((6 - i).toFloat(), (tasksPerDay[dayLabel] ?: 0).toFloat()))
        }

        val dataSet = BarDataSet(entries, getString(R.string.completed_tasks_header)).apply {
            color = ContextCompat.getColor(this@TaskHistoryActivity, R.color.flowtask_blue_main)
            valueTextColor = getThemeTextColor()
            valueTextSize = 10f
            setDrawValues(true)
        }

        val barData = BarData(dataSet)
        barData.barWidth = 0.5f

        binding.productivityChart.apply {
            xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            data = barData
            setFitBars(true)
            invalidate()
        }
    }

    private fun observeViewModel() {
        historyViewModel.groupedCompletedTasks.observe(this) { historyList ->
            val isEmpty = historyList.isEmpty()
            binding.emptyStateLayout.root.isVisible = isEmpty
            binding.contentScrollView.isVisible = !isEmpty

            if (isEmpty) {
                binding.emptyStateLayout.emptyStateImage.setImageResource(R.drawable.ic_empty_state_history)
                binding.emptyStateLayout.emptyStateTitle.text = getString(R.string.history_empty_title)
                binding.emptyStateLayout.emptyStateMessage.text = getString(R.string.history_empty_message)
            }

            historyAdapter.submitList(historyList)
        }
        
        historyViewModel.tasksPerDay.observe(this) { tasksPerDay ->
            if (tasksPerDay.isNotEmpty()) {
                updateChart(tasksPerDay)
            }
        }
    }
}