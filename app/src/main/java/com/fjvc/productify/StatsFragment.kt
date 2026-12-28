package com.fjvc.productify

import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.AttrRes
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.fjvc.productify.databinding.FragmentStatsBinding
import com.fjvc.productify.databinding.ItemHabitStatsBinding
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Ecrã de Estatísticas: resumo de hoje, tarefas da última semana e sequências de cada hábito. */
@AndroidEntryPoint
class StatsFragment : Fragment() {

    private var _binding: FragmentStatsBinding? = null
    private val binding get() = _binding!!

    private val statsViewModel: StatsViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentStatsBinding.inflate(inflater, container, false)
        setupChart()
        binding.habitsEmptyState.bind(
            icon = R.drawable.ic_empty_state_habits,
            title = R.string.stats_habits_empty_title,
            message = R.string.stats_habits_empty,
            actionText = R.string.empty_action_add_habit,
            onAction = { startActivity(Intent(requireContext(), AddHabitActivity::class.java)) }
        )
        statsViewModel.stats.observe(viewLifecycleOwner) { showStats(it) }
        return binding.root
    }

    override fun onResume() {
        super.onResume()
        // "Hoje" pode ter mudado desde a última vez (app em segundo plano durante a meia-noite).
        statsViewModel.refresh()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun themeColor(@AttrRes attr: Int): Int {
        val typedValue = TypedValue()
        requireContext().theme.resolveAttribute(attr, typedValue, true)
        return if (typedValue.resourceId != 0) {
            ContextCompat.getColor(requireContext(), typedValue.resourceId)
        } else {
            typedValue.data
        }
    }

    private fun setupChart() {
        val primaryText = themeColor(android.R.attr.textColorPrimary)
        binding.tasksChart.apply {
            description.isEnabled = false
            legend.isEnabled = false
            setPinchZoom(false)
            setScaleEnabled(false)
            setDrawBarShadow(false)
            setDrawGridBackground(false)
            setTouchEnabled(false)
            setNoDataText("")

            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                setDrawAxisLine(false)
                textColor = primaryText
                textSize = 11f
                granularity = 1f
            }
            axisLeft.apply {
                setDrawGridLines(false)
                setDrawAxisLine(false)
                setDrawLabels(false)
                axisMinimum = 0f
            }
            axisRight.isEnabled = false
        }
    }

    private fun showStats(stats: StatsSnapshot) {
        binding.tasksTodayValue.text = stats.tasksCompletedToday.toString()
        binding.habitsTodayValue.text = getString(R.string.stats_habits_done_format, stats.habitsDoneToday, stats.habitsTotal)
        binding.perfectDaysValue.text = stats.perfectDaysStreak.toString()

        updateChart(stats.tasksLast7Days)
        binding.tasks4WeeksText.text = resources.getQuantityString(
            R.plurals.stats_tasks_last_4_weeks, stats.tasksLast4Weeks, stats.tasksLast4Weeks
        )

        showHabits(stats.habitStats)
    }

    /** Em pt-PT o padrão "EEE" dá "terça", "domingo"…; no gráfico ficam só 3 letras ("Ter", "Dom"), como em inglês. */
    private fun shortWeekday(text: String): String =
        text.replace(".", "").take(3).replaceFirstChar { it.titlecase(Locale.getDefault()) }

    private fun updateChart(days: List<DayCount>) {
        val hasTasks = days.any { it.count > 0 }
        binding.tasksChartEmpty.isVisible = !hasTasks
        binding.tasksChart.isVisible = hasTasks
        if (!hasTasks) return

        val weekday = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
        val labels = days.mapIndexed { index, day ->
            if (index == days.lastIndex) getString(R.string.date_today)
            else shortWeekday(LocalDate.ofEpochDay(day.dayIndex).format(weekday))
        }
        val entries = days.mapIndexed { index, day -> BarEntry(index.toFloat(), day.count.toFloat()) }

        val dataSet = BarDataSet(entries, getString(R.string.completed_tasks_header)).apply {
            color = themeColor(androidx.appcompat.R.attr.colorPrimary)
            valueTextColor = themeColor(android.R.attr.textColorPrimary)
            valueTextSize = 12f
            // Números inteiros e nada por cima das barras vazias
            valueFormatter = object : ValueFormatter() {
                override fun getFormattedValue(value: Float): String =
                    if (value <= 0f) "" else value.toInt().toString()
            }
        }

        binding.tasksChart.apply {
            xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            xAxis.labelCount = labels.size
            data = BarData(dataSet).apply { barWidth = 0.55f }
            setFitBars(true)
            animateY(600)
            invalidate()
        }
    }

    private fun showHabits(habitStats: List<HabitStats>) {
        binding.habitsEmptyState.root.setVisibleWithFade(habitStats.isEmpty())
        val container = binding.habitStatsContainer
        container.removeAllViews()

        val context = requireContext()
        habitStats.forEach { item ->
            val row = ItemHabitStatsBinding.inflate(layoutInflater, container, false)
            val habit = item.habit
            row.habitName.text = habit.name
            row.habitFrequency.text = getString(
                if (habit.frequency == HabitFrequency.WEEKLY) R.string.weekly else R.string.daily
            )
            row.currentStreak.text = context.streakText(habit, item.currentStreak)
            row.bestStreak.text = context.streakText(habit, item.bestStreak)

            val rate = item.completionRate
            if (rate == null) {
                row.completionRateText.text = getString(R.string.stats_rate_no_data)
                row.completionRateBar.progress = 0
            } else {
                val format = if (habit.frequency == HabitFrequency.WEEKLY) {
                    R.string.stats_rate_weekly
                } else {
                    R.string.stats_rate_daily
                }
                row.completionRateText.text = getString(format, rate.percent, rate.completed, rate.total)
                row.completionRateBar.progress = rate.percent
            }
            container.addView(row.root)
        }
    }
}
